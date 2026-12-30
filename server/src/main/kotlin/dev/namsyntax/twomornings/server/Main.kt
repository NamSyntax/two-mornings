package dev.namsyntax.twomornings.server

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import dev.namsyntax.twomornings.booking.properties
import dev.namsyntax.twomornings.booking.today
import io.ktor.server.application.*
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import java.sql.SQLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private fun required(key: String) =
    requireNotNull(System.getenv(key)?.takeIf { it.isNotBlank() }) { "Set the $key environment variable." }

internal fun interface IdentityVerifier {
    fun verify(token: String): String?
}

internal val demoIdentities = IdentityVerifier {
    when (it) {
        "demo-guest", "demo-guest-2", "demo-host", "demo-host-2" -> it
        else -> null
    }
}

private fun firebaseVerifier(project: String): IdentityVerifier {
    check(System.getenv("FIREBASE_AUTH_EMULATOR_HOST").isNullOrBlank()) {
        "Firebase emulation is disabled in secure mode."
    }
    val app = FirebaseApp.initializeApp(
        FirebaseOptions.builder()
            .setCredentials(GoogleCredentials.getApplicationDefault())
            .setProjectId(project)
            .build(),
    )
    val auth = FirebaseAuth.getInstance(app)
    return IdentityVerifier { token ->
        try {
            auth.verifyIdToken(token, true).uid
        } catch (_: FirebaseAuthException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

fun main() {
    val demo = System.getenv("TM_DEMO") == "true"
    val provider = if (demo) "demo" else required("TM_FIREBASE_PROJECT")
    val owners = if (demo) demoOwners else properties.associate {
        it.id to required("TM_${it.id.uppercase()}_OWNER")
    }
    val verifier = if (demo) demoIdentities else firebaseVerifier(provider)
    val config = HikariConfig().apply {
        jdbcUrl = required("TM_DB_URL")
        username = required("TM_DB_USER")
        password = required("TM_DB_PASSWORD")
        maximumPoolSize = 10
        connectionTimeout = 5_000
        connectionInitSql = "SET statement_timeout = '10s'"
    }
    HikariDataSource(config).use { db ->
        db.initialize(if (demo) "demo" else "firebase:$provider", owners, today())
        val store = BookingStore(db)
        store.maintain()
        embeddedServer(CIO, host = "127.0.0.1", port = 8080) {
            if (demo) log.warn("Local demo identities enabled. Use simulated data only.")
            bookingApi(store, verifier)
            launch(Dispatchers.IO) {
                while (isActive) {
                    delay(15_000)
                    try {
                        store.maintain()
                    } catch (failure: SQLException) {
                        log.error("Background reservation maintenance failed. SQL state {}", failure.sqlState)
                    }
                }
            }
        }.start(wait = true)
    }
}
