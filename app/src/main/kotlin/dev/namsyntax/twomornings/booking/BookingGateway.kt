package dev.namsyntax.twomornings.booking

/** Remote changes require a round trip. Only the explicitly selected practice desk simulates writes. */
internal interface BookingGateway {
    suspend fun snapshot(): Snapshot
    suspend fun quote(input: QuoteInput): Quote
    suspend fun request(input: RequestInput): Trip
    suspend fun action(id: String, action: String): Trip
    suspend fun review(id: String, input: ReviewInput): Trip
    suspend fun edit(input: NightEdit): Night
}

internal class BookingError(override val message: String) : RuntimeException(message)

internal fun ensure(allowed: Boolean, message: String) {
    if (!allowed) throw BookingError(message)
}
