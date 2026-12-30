package dev.namsyntax.twomornings.booking

internal class PracticeGateway(private val cache: TripCache, private val account: Account?) : BookingGateway {
    private val user get() = account ?: throw BookingError("Choose a traveler or host in Account.")

    private fun <T> transaction(block: PracticeBook.(Long) -> T): T = cache.atomic {
        val ledger = readAs<PracticeBook>("practice") ?: PracticeBook.withExample()
        val now = System.currentTimeMillis()
        ledger.advance(now)
        val result = ledger.block(now)
        save("practice", ledger)
        result
    }

    override suspend fun snapshot() = transaction { snapshot(account, it) }
    override suspend fun quote(input: QuoteInput) = transaction { quote(user, input, it) }
    override suspend fun request(input: RequestInput) = transaction { request(user, input, it) }
    override suspend fun review(id: String, input: ReviewInput) = transaction { review(user, id, input) }
    override suspend fun action(id: String, action: String) = transaction { action(user, id, action, it) }
    override suspend fun edit(input: NightEdit) = transaction { edit(user, input, it) }
}
