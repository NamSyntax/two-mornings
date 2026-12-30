package dev.namsyntax.twomornings.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.ui.unit.dp
import dev.namsyntax.twomornings.R
import dev.namsyntax.twomornings.booking.*

private val Mode.label get() = when (this) {
    Mode.PRACTICE -> "Practice"
    Mode.LAB -> "Local API"
    Mode.CLOUD -> "Connected"
}

@Composable
internal fun AccountScreen(state: JourneyState, model: JourneyViewModel, onBack: (() -> Unit)?) {
    val account = state.account
    val cloud = state.mode == Mode.CLOUD
    val colors = MaterialTheme.colorScheme
    JourneyList(if (onBack == null) "Account" else "Sign in to request", state.busy, null, onBack) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    JourneyHeading(if (onBack != null) "Your dates are saved" else "Your travel profile")
                    Spacer(Modifier.height(4.dp))
                    JourneyBody(when (state.mode) {
                        Mode.PRACTICE -> "Try both sides of a stay on this device. No real reservations are made."
                        Mode.LAB -> "Use two devices with a shared test server. Demo profiles only."
                        Mode.CLOUD -> "Use your email to manage requests and trips."
                    })
                }
                Image(painterResource(R.drawable.sunrise), null, Modifier.width(98.dp).padding(start = 12.dp))
            }
        }
        if (state.error != null) item {
            JourneyMessage(state.error, warning = true)
            if (state.offline) TextButton(onClick = model::refresh, enabled = !state.busy) { Text("Reconnect") }
        }
        if (account != null && onBack == null) item {
            JourneyPanel {
                Text("SIGNED IN", style = MaterialTheme.typography.labelSmall, color = colors.secondary)
                JourneyHeading(if (cloud) "Your account" else profiles.getValue(account.id))
                JourneyBody(if (account.properties.isEmpty()) "Your trips are available in Trips."
                    else "Hosting " + account.properties.joinToString(" and ") { journeyStays.getValue(it).name })
                TextButton(onClick = { model.switch(state.mode) }, enabled = !state.busy) { Text("Sign out") }
            }
        }
        if (cloud && account == null) item { Credentials(state.busy, model) }
        if (!cloud) item {
            JourneyPanel {
                JourneyHeading(if (account == null) "Choose a profile" else "Switch profile")
                for ((id, label) in profiles) {
                    if (onBack != null && id.startsWith("demo-host")) continue
                    if (account?.id == id) continue
                    OutlinedButton(
                        onClick = { model.switch(state.mode, id) }, enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium,
                    ) { Text(label) }
                }
            }
        }
        item {
            JourneyPanel {
                JourneyHeading("Connection")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (mode in model.modes) {
                        FilterChip(
                            selected = mode == state.mode, onClick = { if (mode != state.mode) model.switch(mode) },
                            enabled = !state.busy, label = { Text(mode.label) },
                        )
                    }
                }
                JourneyBody("Switching connections signs you out. Saved stays stay on this device.")
                if (state.mode == Mode.LAB) {
                    Text("127.0.0.1 · port 8080", style = MaterialTheme.typography.labelMedium)
                    JourneyBody("Start the local server and forward port 8080 over USB before connecting.")
                }
            }
        }
    }
}

@Composable
private fun Credentials(busy: Boolean, model: JourneyViewModel) {
    var create by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    val password = remember { TextFieldState() }
    JourneyPanel {
        JourneyHeading(if (create) "Create an account" else "Welcome back")
        OutlinedTextField(
            email, { email = it }, label = { Text("Email") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedSecureTextField(
            state = password, label = { Text("Password") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
        )
        JourneyButton(if (create) "Create account" else "Sign in", !busy && email.isNotBlank() && password.text.isNotEmpty()) {
            model.signIn(email, password.text.toString(), create)
            password.clearText()
        }
        TextButton({ create = !create }, enabled = !busy) {
            Text(if (create) "Use an existing account" else "Create a new account")
        }
        if (!create) TextButton({ model.recover(email) }, enabled = !busy && email.isNotBlank()) {
            Text("Reset password")
        }
    }
}
