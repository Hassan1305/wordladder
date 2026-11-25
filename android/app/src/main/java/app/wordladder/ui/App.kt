package app.wordladder.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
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
            Screen.MY_WORDS -> MyWordsScreen()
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
    ScreenFrame(actions = { BigButton("Try again", { app.start() }, Kind.PRIMARY, icon = androidx.compose.material.icons.Icons.Rounded.Refresh) }) {
        androidx.compose.foundation.layout.Spacer(Modifier.size(48.dp))
        Centered {
            IconTile(
                if (online) androidx.compose.material.icons.Icons.Rounded.CloudOff else androidx.compose.material.icons.Icons.Rounded.WifiOff,
                MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, 112.dp,
            )
        }
        androidx.compose.material3.Text("That didn’t load this time", style = MaterialTheme.typography.headlineMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Muted(if (online) "Please try again in a moment." else "You seem to be offline. Connect once to set up WordLadder.",
            center = true, modifier = Modifier.fillMaxWidth())
    }
}
