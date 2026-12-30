package dev.namsyntax.twomornings.booking

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal sealed interface JourneyEvent {
    data class Sent(val id: String) : JourneyEvent
    data class Message(val text: String) : JourneyEvent
    data object SignedIn : JourneyEvent
}

internal class JourneyViewModel(application: Application) : AndroidViewModel(application) {
    private val cache = TripCache.get(application)
    private val accounts = Accounts(application, cache)
    private val eventsChannel = Channel<JourneyEvent>(Channel.BUFFERED)
    private val io = Mutex()
    private val mutable = MutableStateFlow(initial())
    private val favorites = MutableStateFlow<Set<String>?>(null)
    val saved = favorites.asStateFlow()
    val state = mutable.asStateFlow()
    val events = eventsChannel.receiveAsFlow()
    val modes = accounts.modes

    private fun initial() = JourneyState(
        mode = accounts.mode,
        sandbox = accounts.mode != Mode.CLOUD,
        calendar = if (accounts.mode == Mode.PRACTICE) sampleCalendar() else emptyList(),
        busy = true,
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val ids = cache.entries().readAs<Set<String>>("favorites").orEmpty()
            favorites.compareAndSet(null, ids)
        }
        load()
    }

    private val favoriteWrites = Mutex()
    fun save(ids: Set<String>) {
        favorites.value = ids
        viewModelScope.launch {
            favoriteWrites.withLock {
                withContext(Dispatchers.IO) { cache.entries().save("favorites", ids) }
            }
        }
    }

    fun refresh() = load()
    fun poll() {
        if (!mutable.value.busy && !io.isLocked) load(silent = true)
    }

    fun switch(next: Mode, profile: String? = null) {
        load(changing = true) {
            accounts.select(next, profile)
            if (profile != null) JourneyEvent.SignedIn else null
        }
    }

    fun signIn(email: String, password: String, create: Boolean) {
        load(changing = true) {
            accounts.authenticate(email, password, create)
            JourneyEvent.SignedIn
        }
    }

    fun recover(email: String) = load {
        accounts.recover(email)
        JourneyEvent.Message("If the account exists, check your email for recovery instructions.")
    }

    fun quote(input: QuoteInput) {
        mutable.update { it.copy(quote = null) }
        load {
            val offer = accounts.gateway().quote(input)
            mutable.update { it.copy(quote = offer) }
            null
        }
    }

    fun submit() {
        val current = mutable.value.quote ?: return
        load {
            // Retrying a lost response must reuse the original key.
            val trip = accounts.gateway().request(RequestInput(current.id, current.id))
            rememberTrip(trip, clearQuote = true)
            JourneyEvent.Sent(trip.id)
        }
    }

    fun act(id: String, action: String) = load {
        rememberTrip(accounts.gateway().action(id, action))
        JourneyEvent.Message("Reservation updated.")
    }

    fun review(id: String, input: ReviewInput) = load {
        rememberTrip(accounts.gateway().review(id, input))
        JourneyEvent.Message("Thank you for sharing your experience.")
    }

    // A successful write can be followed by a failed refresh. Keep the server's reply.
    private fun rememberTrip(trip: Trip, clearQuote: Boolean = false) {
        mutable.update { state ->
            val own = state.account?.id == trip.guestId
            state.copy(
                quote = if (clearQuote) null else state.quote,
                trips = if (own) listOf(trip) + state.trips.filterNot { it.id == trip.id } else state.trips,
                inbox = state.inbox.map { if (it.id == trip.id) trip else it },
            )
        }
        persistReply()
    }

    private fun persistReply() {
        if (accounts.mode == Mode.PRACTICE) return
        val state = mutable.value
        val lastSync = state.syncedAt ?: return
        cache.entries().save(accounts.scope, Snapshot(state.account, state.calendar, state.trips, state.inbox, lastSync))
    }

    fun edit(input: NightEdit) = load {
        val updated = accounts.gateway().edit(input)
        mutable.update { state ->
            state.copy(calendar = state.calendar.map {
                if (it.date == updated.date && it.stayId == updated.stayId) updated else it
            })
        }
        persistReply()
        JourneyEvent.Message("Calendar updated for ${input.date}.")
    }

    /** Keep cached reads and mutations serialized across account changes. Never queue offline writes. */
    private fun load(
        silent: Boolean = false,
        changing: Boolean = false,
        operation: (suspend () -> JourneyEvent?)? = null,
    ) {
        if (operation != null && mutable.value.busy) return
        if (!silent) mutable.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            io.withLock {
                var result: JourneyEvent? = null
                try {
                    withContext(Dispatchers.IO) {
                        result = operation?.invoke()
                        if (changing) mutable.value = initial()
                        val gateway = accounts.gateway()
                        val snapshot = gateway.snapshot()
                        if (accounts.mode != Mode.PRACTICE) cache.entries().save(accounts.scope, snapshot)
                        display(snapshot, false)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (failure: Exception) {
                    val offline = failure is IOException || failure is FirebaseNetworkException
                    if (offline && accounts.mode != Mode.PRACTICE) {
                        val snapshot = withContext(Dispatchers.IO) { cache.entries().readAs<Snapshot>(accounts.scope) }
                        if (snapshot != null) display(snapshot, true)
                    }
                    val message = when {
                        offline && accounts.mode == Mode.LAB -> "Cannot reach the local server. Check the API and USB connection."
                        offline -> "Connection lost. Reconnect to update your trips."
                        failure is BookingError -> failure.message
                        failure is FirebaseAuthException -> "Sign-in failed. Check your details and try again."
                        else -> "Unable to finish this request. Please try again."
                    }
                    mutable.update {
                        it.copy(
                            error = message,
                            offline = offline || it.offline,
                            account = it.account ?: accounts.id?.let { uid -> Account(uid) },
                            quote = if (failure is BookingError) null else it.quote,
                        )
                    }
                    if (!silent && result == null) eventsChannel.send(JourneyEvent.Message(message))
                } finally {
                    if (!silent) mutable.update { it.copy(busy = false) }
                }
                result?.let { eventsChannel.send(it) }
            }
        }
    }

    private fun display(snapshot: Snapshot, stale: Boolean) {
        mutable.update {
            it.copy(
                account = snapshot.account, calendar = snapshot.calendar,
                trips = snapshot.trips, inbox = snapshot.inbox, syncedAt = snapshot.syncedAt,
                offline = stale, error = if (stale) it.error else null,
            )
        }
    }
}
