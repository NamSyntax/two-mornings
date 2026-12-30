package dev.namsyntax.twomornings.server

import dev.namsyntax.twomornings.booking.*
import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import kotlin.test.*
import kotlinx.serialization.json.Json

internal class ApiIntegrationTest : PostgresFixture() {
    @Test
    fun publicCalendarAndPrivateAccountsUseDifferentAccessRules() = testApplication {
        application { bookingApi(store, demoIdentities) }
        assertEquals(HttpStatusCode.OK, client.get("/health").status)
        val nights = client.get("/v1/calendar?from=$monday&days=180").read<List<Night>>()
        assertEquals(540, nights.size)
        client.get("/v1/calendar?from=$monday&days=181").expect(HttpStatusCode.BadRequest)
        client.get("/v1/calendar?from=invalid&days=5").expect(HttpStatusCode.BadRequest)
        client.get("/v1/me").expect(HttpStatusCode.Unauthorized)
        client.get("/v1/trips") { bearerAuth("demo-admin") }.expect(HttpStatusCode.Unauthorized)
        val account = client.get("/v1/me") { bearerAuth(hostUid) }.read<Account>()
        assertEquals(setOf("market", "pine"), account.properties.toSet())
        client.post("/v1/quotes").expect(HttpStatusCode.Unauthorized)
        client.post("/v1/quotes") {
            bearerAuth(guest)
            contentType(ContentType.Application.Json)
            setBody("""{"total":1}""")
        }.expect(HttpStatusCode.BadRequest)
    }

    @Test
    fun onlyTheOwnerCanChangeRatesAndBlockAStay() = testApplication {
        application { bookingApi(store, demoIdentities) }
        val edit = NightEdit("pine", plan.checkIn, 950_000L, true, 5, 13)
        client.send("/calendar", guest, edit, HttpMethod.Put).expect(HttpStatusCode.Forbidden)
        client.send("/calendar", otherHost, edit, HttpMethod.Put).expect(HttpStatusCode.Forbidden)
        client.send("/calendar", hostUid, edit.copy(rate = 1L), HttpMethod.Put).expect(HttpStatusCode.BadRequest)
        val edited = client.send("/calendar", hostUid, edit, HttpMethod.Put).read<Night>()
        assertEquals(edit.rate, edited.rate)
        assertEquals(edit.luggageFrom, edited.luggageFrom)
        assertTrue(edited.blocked)
        client.send("/quotes", guest, QuoteInput("pine", plan, 6)).expect(HttpStatusCode.Conflict)
    }

    @Test
    fun guestAndHostSeeOneTripAndOtherAccountsCannotReadOrModifyIt() = testApplication {
        application { bookingApi(store, demoIdentities) }
        val quote = client.send("/quotes", guest, QuoteInput("pine", plan, 6)).read<Quote>()
        val input = RequestInput(quote.id, "client-retry")
        client.send("/trips", otherGuest, input).expect(HttpStatusCode.NotFound)
        val pending = client.send("/trips", guest, input).read<Trip>()
        assertEquals(Status.PENDING, pending.status)
        assertEquals(pending, client.send("/trips", guest, input).read<Trip>())
        assertEquals(listOf(pending), client.get("/v1/host") { bearerAuth(hostUid) }.read<List<Trip>>())
        assertTrue(client.get("/v1/host") { bearerAuth(otherHost) }.read<List<Trip>>().isEmpty())
        assertTrue(client.get("/v1/trips") { bearerAuth(otherGuest) }.read<List<Trip>>().isEmpty())
        val path = "/v1/trips/${pending.id}"
        client.post("$path/withdraw") { bearerAuth(otherGuest) }.expect(HttpStatusCode.Forbidden)
        client.post("$path/approve") { bearerAuth(otherHost) }.expect(HttpStatusCode.Forbidden)
        client.post("$path/approve") { bearerAuth(guest) }.expect(HttpStatusCode.Forbidden)
        val confirmed = client.post("$path/approve") { bearerAuth(hostUid) }.read<Trip>()
        assertEquals(pending.copy(status = Status.CONFIRMED), confirmed)
        assertEquals(confirmed, client.get("/v1/trips") { bearerAuth(guest) }.read<List<Trip>>().single())
        client.post("$path/withdraw") { bearerAuth(guest) }.expect(HttpStatusCode.Conflict)
        client.post("$path/cancel") { bearerAuth(hostUid) }.expect(HttpStatusCode.Forbidden)
        val cancelled = client.post("$path/cancel") { bearerAuth(guest) }.read<Trip>()
        assertEquals(Status.CANCELLED, cancelled.status)
        assertEquals(listOf(1, 1), rooms())
    }

    @Test
    fun inboxPrioritizesEarlierDeadlinesAndTerminalStatesCannotBeApproved() = testApplication {
        application { bookingApi(store, demoIdentities) }
        val later = pending()
        val earlier = pending(otherGuest, SearchPlan(monday.toString(), monday.plusDays(1).toString()))
        val inbox = client.get("/v1/host") { bearerAuth(hostUid) }.read<List<Trip>>()
        assertEquals(listOf(earlier.id, later.id), inbox.map { it.id })
        val rejected = client.post("/v1/trips/${earlier.id}/reject") { bearerAuth(hostUid) }.read<Trip>()
        assertEquals(Status.REJECTED, rejected.status)
        val withdrawn = client.post("/v1/trips/${later.id}/withdraw") { bearerAuth(guest) }.read<Trip>()
        assertEquals(Status.WITHDRAWN, withdrawn.status)
        client.post("/v1/trips/${earlier.id}/approve") { bearerAuth(hostUid) }.expect(HttpStatusCode.Conflict)
        client.post("/v1/trips/${later.id}/approve") { bearerAuth(hostUid) }.expect(HttpStatusCode.Conflict)
    }

    @Test
    fun aCompletedTripAcceptsOneLuggageReview() = testApplication {
        val trip = pending()
        store.transition(hostUid, trip.id, Action.APPROVE)
        val checkout = at(cutoff(plan.checkOut, 12))
        application { bookingApi(checkout, demoIdentities) }
        val path = "/trips/${trip.id}/review"
        val input = ReviewInput(4, false, "The host arrived an hour later than planned.")
        client.send(path, otherGuest, input).expect(HttpStatusCode.Forbidden)
        val reviewed = client.send(path, guest, input).read<Trip>()
        assertEquals(Status.COMPLETED, reviewed.status)
        assertEquals(input, reviewed.review)
        client.send(path, guest, input).expect(HttpStatusCode.Conflict)
        val inbox = client.get("/v1/host") { bearerAuth(hostUid) }.read<List<Trip>>()
        assertEquals(reviewed, inbox.single())
        assertTrue(client.get("/v1/host") { bearerAuth(otherHost) }.read<List<Trip>>().isEmpty())
    }

    @Test
    fun expiredQuoteDoesNotCreateATripOrReduceInventory() = testApplication {
        val quote = quote()
        application { bookingApi(at(quote.expiresAt), demoIdentities) }
        client.send("/trips", guest, RequestInput(quote.id, "expired")).expect(HttpStatusCode.Conflict)
        assertTrue(client.get("/v1/trips") { bearerAuth(guest) }.read<List<Trip>>().isEmpty())
        assertEquals(listOf(1, 1), rooms())
    }

    @Test
    fun aConfiguredIdentityProviderNeverFallsBackToDemoAccounts() = testApplication {
        val verifier = IdentityVerifier { token -> if (token == "verified-token") "guest-uid" else null }
        application { bookingApi(store, verifier) }
        client.get("/v1/me") { bearerAuth(hostUid) }.expect(HttpStatusCode.Unauthorized)
        val account = client.get("/v1/me") { bearerAuth("verified-token") }.read<Account>()
        assertEquals(Account("guest-uid"), account)
    }

    private suspend inline fun <reified T> HttpClient.send(
        path: String, uid: String, input: T, method: HttpMethod = HttpMethod.Post,
    ): HttpResponse = request("/v1$path") {
        this.method = method
        bearerAuth(uid)
        contentType(ContentType.Application.Json)
        setBody(Json.encodeToString(input))
    }

    private suspend inline fun <reified T> HttpResponse.read(): T {
        assertEquals(HttpStatusCode.OK, status)
        return Json.decodeFromString(bodyAsText())
    }

    private suspend fun HttpResponse.expect(expected: HttpStatusCode) {
        assertEquals(expected, status)
        assertTrue(Json.decodeFromString<ErrorBody>(bodyAsText()).message.isNotBlank())
    }
}
