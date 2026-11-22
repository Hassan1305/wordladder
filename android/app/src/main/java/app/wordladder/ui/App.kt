package app.wordladder.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.wordladder.audio.Speech

@Composable
fun WordLadderRoot() {
    val app: AppState = viewModel()
    WordLadderTheme {
        CompositionLocalProvider(LocalApp provides app) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                when (val b = app.boot) {
                    Boot.Loading -> Splash()
                    is Boot.Failed -> Failed()
                    is Boot.Onboard -> OnboardScreen(b.uid)
                    Boot.Ready -> Screens(app)
                }
            }
        }
    }
}

@Composable
private fun Screens(app: AppState) {
    BackHandler(enabled = app.screen != Screen.HOME) { Speech.stop(); app.screen = Screen.HOME }
    AnimatedContent(app.screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen") { s ->
        when (s) {
            Screen.HOME -> HomeScreen()
            Screen.STUCK -> StuckScreen()
            Screen.DESCRIBE -> DescribeScreen()
            Screen.PRACTICE -> PracticeScreen()
            Screen.WALL -> WallScreen()
            Screen.SETTINGS -> SettingsScreen()
        }
    }
}

@Composable
private fun Splash() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        AssetImage("brand/icon.jpg", Modifier.size(112.dp).clip(RoundedCornerShape(28.dp)))
        Thinking("Loading…")
    }
}

@Composable
private fun Failed() {
    val app = LocalApp.current
    val online = LocalContext.current.isOnline()
    ScreenFrame(actions = { BigButton("Try again", { app.start() }, Kind.PRIMARY, emoji = "↻") }) {
        Prompt("That didn’t load this time.")
        Muted(if (online) "Please try again in a moment." else "You seem to be offline. Connect once to set up WordLadder.")
    }
}
