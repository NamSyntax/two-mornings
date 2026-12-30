package dev.namsyntax.twomornings.booking

import android.content.Context
import androidx.core.content.edit
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import dev.namsyntax.twomornings.BuildConfig
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class Mode { PRACTICE, LAB, CLOUD }

internal val profiles = linkedMapOf(
    "demo-guest" to "Traveler",
    "demo-guest-2" to "Second traveler",
    "demo-host" to "Pine & Market host",
    "demo-host-2" to "Fern Cottage host",
)

internal val cloudConfigured = BuildConfig.TM_API_URL.startsWith("https://") &&
    listOf(BuildConfig.TM_FIREBASE_API_KEY, BuildConfig.TM_FIREBASE_PROJECT_ID, BuildConfig.TM_FIREBASE_APP_ID)
        .all { it.isNotBlank() }

internal class Accounts(private val context: Context, private val cache: TripCache) {
    private val preferences = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val auth: FirebaseAuth by lazy {
        val name = "guest"
        val app = FirebaseApp.getApps(context).firstOrNull { it.name == name }
            ?: FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder().setApplicationId(BuildConfig.TM_FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.TM_FIREBASE_API_KEY).setProjectId(BuildConfig.TM_FIREBASE_PROJECT_ID)
                    .build(),
                name,
            )
        FirebaseAuth.getInstance(app)
    }

    val modes = buildList {
        add(Mode.PRACTICE)
        if (BuildConfig.DEBUG) add(Mode.LAB)
        if (cloudConfigured) add(Mode.CLOUD)
    }
    var mode: Mode = modes.find { it.name == preferences.getString("mode", null) }
        ?: if (cloudConfigured) Mode.CLOUD else Mode.PRACTICE
        private set

    private val profile get() = preferences.getString("profile", null)?.takeIf { it in profiles }
    val id get() = if (mode == Mode.CLOUD) auth.currentUser?.uid else profile
    val scope get() = "snapshot/$mode/${if (mode == Mode.CLOUD) BuildConfig.TM_FIREBASE_PROJECT_ID else ""}/${id ?: ""}"

    fun gateway(): BookingGateway {
        val uid = id
        return when (mode) {
            Mode.PRACTICE -> PracticeGateway(cache, uid?.let {
                Account(it, when (it) {
                    "demo-host" -> listOf("market", "pine")
                    "demo-host-2" -> listOf("garden")
                    else -> emptyList()
                })
            })
            Mode.LAB -> RemoteGateway("http://127.0.0.1:8080") { uid }
            Mode.CLOUD -> RemoteGateway(BuildConfig.TM_API_URL.trimEnd('/')) {
                auth.currentUser?.takeIf { it.uid == uid }?.getIdToken(false)?.await()?.token
            }
        }
    }

    fun select(next: Mode, role: String? = null) {
        require(next in modes && (role == null || (next != Mode.CLOUD && role in profiles)))
        cache.entries().remove(scope)
        if (mode == Mode.CLOUD) auth.signOut()
        mode = next
        preferences.edit {
            putString("mode", mode.name)
            putString("profile", role)
        }
    }

    suspend fun authenticate(email: String, password: String, create: Boolean) {
        check(mode == Mode.CLOUD)
        if (create) auth.createUserWithEmailAndPassword(email.trim(), password).await()
        else auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    suspend fun recover(email: String) {
        check(mode == Mode.CLOUD)
        auth.sendPasswordResetEmail(email.trim()).await()
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        when {
            task.isCanceled -> continuation.cancel()
            task.isSuccessful -> continuation.resume(task.result)
            else -> continuation.resumeWithException(requireNotNull(task.exception))
        }
    }
}
