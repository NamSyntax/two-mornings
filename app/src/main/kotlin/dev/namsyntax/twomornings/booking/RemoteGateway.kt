package dev.namsyntax.twomornings.booking

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.serialization.json.Json

/** Called from the repository IO dispatcher. Never redirect a bearer token. */
internal class RemoteGateway(
    private val base: String,
    private val token: suspend () -> String?,
) : BookingGateway {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun snapshot(): Snapshot {
        val calendar = call<List<Night>>("calendar?from=${today()}&days=180", public = true)
        val account = if (token() != null) call<Account>("me") else null
        val trips = if (account != null) call<List<Trip>>("trips") else emptyList()
        val inbox = if (!account?.properties.isNullOrEmpty()) call<List<Trip>>("host") else emptyList()
        return Snapshot(account, calendar, trips, inbox, System.currentTimeMillis())
    }

    override suspend fun quote(input: QuoteInput) = call<Quote>("quotes", "POST", json.encodeToString(input))
    override suspend fun request(input: RequestInput) = call<Trip>("trips", "POST", json.encodeToString(input))
    override suspend fun action(id: String, action: String) = call<Trip>("trips/$id/$action", "POST")
    override suspend fun review(id: String, input: ReviewInput) =
        call<Trip>("trips/$id/review", "POST", json.encodeToString(input))
    override suspend fun edit(input: NightEdit) = call<Night>("calendar", "PUT", json.encodeToString(input))

    private suspend inline fun <reified T> call(
        path: String,
        method: String = "GET",
        body: String? = null,
        public: Boolean = false,
    ): T {
        val connection = URL("$base/v1/$path").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5_000
            connection.readTimeout = 10_000
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/json")
            if (!public) {
                val credential = token() ?: throw BookingError("Please sign in again.")
                connection.setRequestProperty("Authorization", "Bearer $credential")
            }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val status = connection.responseCode
            if (status >= 500) throw IOException("The service is temporarily unavailable.")
            if (status !in 200..299) {
                val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
                val reason = runCatching { json.decodeFromString<ErrorBody>(error.orEmpty()).message }.getOrNull()
                throw BookingError(reason ?: "Unable to finish this request.")
            }
            return json.decodeFromString<T>(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}
