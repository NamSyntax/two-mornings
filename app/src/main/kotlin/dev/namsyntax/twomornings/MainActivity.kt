package dev.namsyntax.twomornings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.namsyntax.twomornings.designsystem.TwoMorningsTheme
import dev.namsyntax.twomornings.ui.TwoMorningsApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TwoMorningsTheme { TwoMorningsApp() }
        }
    }
}
