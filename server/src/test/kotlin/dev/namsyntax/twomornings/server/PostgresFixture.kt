package dev.namsyntax.twomornings.server

import dev.namsyntax.twomornings.booking.*
import io.ktor.http.HttpStatusCode
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.AfterClass
import org.junit.BeforeClass

internal abstract class PostgresFixture {
    companion object {
        private lateinit var postgres: EmbeddedPostgres

        @JvmStatic
        @BeforeClass
        fun start() {
            postgres = EmbeddedPostgres.start()
        }

        @JvmStatic
        @AfterClass
        fun stop() = postgres.close()
    }

    protected val db = postgres.postgresDatabase
    protected val monday: LocalDate = LocalDate.of(2030, 1, 7)
    protected val friday: LocalDate = monday.plusDays(4)
    protected val plan = SearchPlan(friday.toString(), friday.plusDays(2).toString())
    protected val guest = "demo-guest"
    protected val hostUid = "demo-host"
    protected val otherGuest = "demo-guest-2"
    protected val otherHost = "demo-host-2"
    protected val store = at(cutoff(monday.toString(), 9))

    protected fun at(millis: Long) = BookingStore(db, Clock.fixed(Instant.ofEpochMilli(millis), destinationZone))

    @BeforeTest
    fun seedCalendar() {
        db.initialize("demo", demoOwners, monday)
    }

    @AfterTest
    fun clearTemporaryDatabase() {
        db.transaction { execute("TRUNCATE service_config, properties CASCADE") }
    }

    protected fun quote(
        uid: String = guest,
        stay: String = "pine",
        dates: SearchPlan = plan,
    ): Quote = store.quote(uid, QuoteInput(stay, dates, 6))

    protected fun pending(uid: String = guest, dates: SearchPlan = plan): Trip =
        store.request(uid, RequestInput(quote(uid, dates = dates).id, UUID.randomUUID().toString()))

    protected fun rooms(stay: String = "pine"): List<Int> =
        store.calendar(plan.checkIn, 2).filter { it.stayId == stay }.map { it.remaining }

    protected fun fails(status: HttpStatusCode, block: () -> Unit) {
        assertEquals(status, assertFailsWith<ApiFailure> { block() }.status)
    }
}
