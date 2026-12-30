package dev.namsyntax.twomornings.server

import dev.namsyntax.twomornings.booking.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.bodylimit.RequestBodyLimit
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.sql.SQLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

internal fun Application.bookingApi(store: BookingStore, verifier: IdentityVerifier) {
    install(RequestBodyLimit) { bodyLimit { 16_384L } }
    install(ContentNegotiation) { json(Json { encodeDefaults = true }) }
    install(StatusPages) {
        exception<ApiFailure> { call, failure -> call.respond(failure.status, ErrorBody(failure.message)) }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorBody("Check the request fields."))
        }
        exception<PayloadTooLargeException> { call, _ ->
            call.respond(HttpStatusCode.PayloadTooLarge, ErrorBody("Request exceeds 16 KiB."))
        }
        exception<ContentTransformationException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorBody("Send a valid JSON request."))
        }
        exception<SQLException> { call, failure ->
            call.application.log.error("Database operation failed. SQL state {}", failure.sqlState)
            call.respond(HttpStatusCode.ServiceUnavailable, ErrorBody("Database temporarily unavailable."))
        }
        exception<Exception> { call, failure ->
            if (failure is CancellationException) throw failure
            call.application.log.error("Request failed. Type {}", failure.javaClass.simpleName)
            call.respond(HttpStatusCode.InternalServerError, ErrorBody("Unable to finish this request."))
        }
        status(HttpStatusCode.NotFound) { call, status -> call.respond(status, ErrorBody("Record not found.")) }
    }

    suspend fun ApplicationCall.uid(): String {
        val header = request.headers[HttpHeaders.Authorization].orEmpty()
        val token = if (header.startsWith("Bearer ", ignoreCase = true)) header.substring(7) else ""
        val user = if (token.isBlank()) null else withContext(Dispatchers.IO) { verifier.verify(token) }
        if (user == null) {
            response.header(HttpHeaders.WWWAuthenticate, "Bearer")
            throw ApiFailure(HttpStatusCode.Unauthorized, "Sign in to continue.")
        }
        response.header(HttpHeaders.CacheControl, "no-store")
        return user
    }

    routing {
        get("/health") {
            call.result {
                if (!store.db.connection.use { it.isValid(2) }) throw SQLException()
                mapOf("status" to "ok")
            }
        }
        route("/v1") {
            get("/calendar") {
                val from = call.request.queryParameters["from"] ?: invalid("Provide a start date.")
                val days = call.request.queryParameters["days"]?.toIntOrNull() ?: invalid("Provide the number of days.")
                call.result { store.calendar(from, days) }
            }
            get("/me") {
                val uid = call.uid()
                call.result { store.account(uid) }
            }
            put("/calendar") {
                val uid = call.uid()
                val input = call.receive<NightEdit>()
                call.result { store.edit(uid, input) }
            }
            post("/quotes") {
                val uid = call.uid()
                val input = call.receive<QuoteInput>()
                call.result { store.quote(uid, input) }
            }
            post("/trips") {
                val uid = call.uid()
                val input = call.receive<RequestInput>()
                call.result { store.request(uid, input) }
            }
            get("/trips") {
                val uid = call.uid()
                call.result { store.trips(uid) }
            }
            get("/host") {
                val uid = call.uid()
                call.result { store.trips(uid, host = true) }
            }
            post("/trips/{id}/review") {
                val uid = call.uid()
                val id = call.parameters["id"] ?: missing()
                val input = call.receive<ReviewInput>()
                call.result { store.review(uid, id, input) }
            }
            for (action in Action.entries) {
                post("/trips/{id}/${action.name.lowercase()}") {
                    val uid = call.uid()
                    val id = call.parameters["id"] ?: missing()
                    call.result { store.transition(uid, id, action) }
                }
            }
        }
    }
}

// JDBC and Firebase Admin calls block. Keep them off Ktor's request dispatcher.
private suspend inline fun <reified T : Any> ApplicationCall.result(crossinline run: () -> T) {
    respond(withContext(Dispatchers.IO) { run() })
}
