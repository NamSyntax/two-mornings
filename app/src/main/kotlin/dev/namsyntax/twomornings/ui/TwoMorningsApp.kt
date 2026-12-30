package dev.namsyntax.twomornings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.*
import dev.namsyntax.twomornings.explore.ExploreViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private enum class Destination(val title: String, val icon: Int) {
    EXPLORE("Explore", R.drawable.nav_explore),
    TRIPS("Trips", R.drawable.nav_trips),
    HOST("Host", R.drawable.nav_host),
    ACCOUNT("Account", R.drawable.nav_account),
}

private enum class Overlay { SIGN_IN, CHECKOUT, RECEIPT }

@Composable
internal fun TwoMorningsApp(model: ExploreViewModel = viewModel(), desk: JourneyViewModel = viewModel()) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val session by desk.state.collectAsStateWithLifecycle()
    val saved by desk.saved.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val exploreGrid = rememberLazyGridState()
    val savedGrid = rememberLazyGridState()
    val focus = LocalFocusManager.current
    val snack = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(Destination.EXPLORE) }
    var overlay by rememberSaveable { mutableStateOf<Overlay?>(null) }
    var receiptId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(tab, overlay) { snack.currentSnackbarData?.dismiss() }
    LaunchedEffect(saved) { saved?.let(model::restoreFavorites) }
    LaunchedEffect(session.calendar, session.offline, session.sandbox, session.busy) {
        model.inventory(session.calendar, session.sandbox, session.offline, session.busy && session.calendar.isEmpty())
    }
    LaunchedEffect(lifecycle, desk) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(15_000)
                desk.poll()
            }
        }
    }
    LaunchedEffect(desk) {
        desk.events.collect { event ->
            when (event) {
                is JourneyEvent.Sent -> {
                    model.selectStay(null)
                    model.setSavedTab(false)
                    tab = Destination.TRIPS
                    receiptId = event.id
                    overlay = Overlay.RECEIPT
                }
                is JourneyEvent.Message -> launch {
                    snack.currentSnackbarData?.dismiss()
                    snack.showSnackbar(event.text)
                }
                JourneyEvent.SignedIn -> if (overlay == Overlay.SIGN_IN) overlay = Overlay.CHECKOUT
            }
        }
    }

    val onSave: (String) -> Unit = {
        model.toggleSaved(it)
        desk.save(model.uiState.value.savedIds)
    }
    val onAccount: () -> Unit = { tab = Destination.ACCOUNT }
    val onOpen: (Trip) -> Unit = {
        receiptId = it.id
        overlay = Overlay.RECEIPT
    }
    val goBack: () -> Unit = {
        when {
            overlay != null -> overlay = null
            tab != Destination.EXPLORE -> tab = Destination.EXPLORE
            state.selectedStay != null -> model.selectStay(null)
            else -> model.setSavedTab(false)
        }
    }
    val request = state.selectedStay?.let { QuoteInput(it.id, state.plan, state.arrivalHour) }
    val refreshQuote = { if (request != null) desk.quote(request) }
    LaunchedEffect(overlay, request) {
        if (overlay == Overlay.CHECKOUT) {
            val ready = desk.state.first { !it.busy }
            val current = ready.quote
            when {
                request == null -> overlay = null
                ready.account == null -> overlay = Overlay.SIGN_IN
                current == null || current.offer.stayId != request.stayId ||
                    current.offer.plan != request.plan || current.arrivalHour != request.arrivalHour -> refreshQuote()
            }
        }
    }
    val root = overlay == null && state.selectedStay == null && !state.savedTab
    BackHandler(!root || tab != Destination.EXPLORE, onBack = goBack)
    Surface(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.safeDrawingPadding(),
            contentWindowInsets = WindowInsets(0),
            snackbarHost = { SnackbarHost(snack) },
            bottomBar = {
                if (root) NavigationBar(windowInsets = WindowInsets(0), containerColor = MaterialTheme.colorScheme.surface) {
                    Destination.entries.forEach { page ->
                        NavigationBarItem(
                            selected = tab == page,
                            onClick = {
                                focus.clearFocus()
                                tab = page
                                if (page != Destination.ACCOUNT && session.mode != Mode.PRACTICE) desk.poll()
                            },
                            icon = { Icon(painterResource(page.icon), null) },
                            label = { Text(page.title) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                val host = tab == Destination.HOST
                when (overlay) {
                    Overlay.SIGN_IN -> AccountScreen(session, desk, goBack)
                    Overlay.CHECKOUT -> CheckoutScreen(session, goBack, refreshQuote, desk::submit)
                    Overlay.RECEIPT -> {
                        val trip = (if (host) session.inbox else session.trips).find { it.id == receiptId }
                        if (trip == null) {
                            if (session.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            else JourneyEmpty("Trip unavailable", "Return to the list to check the latest status.", "Go back", goBack)
                        } else ReceiptScreen(session, trip, host, goBack, desk::refresh,
                            { desk.act(trip.id, it) }, { desk.review(trip.id, it) })
                    }
                    null -> when (tab) {
                        Destination.ACCOUNT -> AccountScreen(session, desk, null)
                        Destination.TRIPS -> TripsScreen(session, desk::refresh, onAccount, onOpen)
                        Destination.HOST -> HostScreen(session, desk::refresh, onAccount, onOpen, desk::edit)
                        Destination.EXPLORE -> AnimatedContent(
                            targetState = state,
                            contentKey = { it.selectedStay?.id ?: if (it.savedTab) "saved" else "explore" },
                            transitionSpec = {
                                val forward = targetState.selectedStay != null ||
                                    (initialState.selectedStay == null && targetState.savedTab)
                                val direction = if (forward) 1 else -1
                                (fadeIn() + slideInHorizontally { direction * it / 7 }) togetherWith
                                    (fadeOut() + slideOutHorizontally { -direction * it / 8 })
                            },
                            modifier = Modifier.widthIn(max = 1100.dp).fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                            label = "Guest navigation",
                        ) { screen ->
                            val stay = screen.selectedStay
                            if (stay != null) {
                                StayDetail(
                                    stay, stay.id in screen.savedIds, screen.arrivalHour, model::setArrivalHour,
                                    { onSave(stay.id) }, goBack, screen,
                                    { overlay = if (session.account == null) Overlay.SIGN_IN else Overlay.CHECKOUT },
                                    model::setPlan,
                                )
                            } else {
                                Explore(
                                    screen, if (screen.savedTab) savedGrid else exploreGrid,
                                    model::setQuery, model::setCategory,
                                    { focus.clearFocus(); model.selectStay(it) }, onSave,
                                    { focus.clearFocus(); model.setSavedTab(it) },
                                    model::setPlan, desk::refresh, model::setArrivalHour,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
