package app.wordladder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.wordladder.data.Role
import app.wordladder.data.Store
import app.wordladder.library.Library
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun greeting(): String = when (LocalDateTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
fun HomeScreen() {
    val app = LocalApp.current
    val p = app.profile ?: return
    var today by remember { mutableStateOf<Int?>(null) }
    var wins by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(p.circleId) { today = runCatching { Store.todaysWords(p.circleId, 50).size }.getOrNull() }
    DisposableEffect(p.circleId) {
        val reg = Store.subscribeWins(p.circleId) { wins = it.size }
        onDispose { reg.remove() }
    }
    val survivor = p.actsAsSurvivor
    val cs = MaterialTheme.colorScheme

    ScreenFrame {
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow(LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)))
                Text(if (survivor) "${greeting()}." else "Hello, ${p.displayName}.", style = MaterialTheme.typography.headlineLarge)
            }
            RoundIcon(Icons.Rounded.Settings, "Settings", { app.screen = Screen.SETTINGS }, size = 56.dp)
        }
        if (p.role == Role.DEMO) {
            Surface(shape = RoundedCornerShape(18.dp), color = cs.secondaryContainer, contentColor = cs.onSecondaryContainer) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Visibility, null)
                    Spacer(Modifier.width(12.dp))
                    Text("Demo account. “Dad” is made up, and this copy is yours alone.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (survivor) {
            HeroCard(Icons.Rounded.PhotoCamera, "Stuck on a word?", "Point the camera at the thing") { app.screen = Screen.STUCK }
            Card(Modifier.fillMaxWidth(), onClick = { app.screen = Screen.DESCRIBE }, padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AssetImage(Library.tilePath("kitchen"), Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)), 300)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Describe it", style = MaterialTheme.typography.titleLarge)
                        Muted("Tap where it is and what kind of thing")
                    }
                    Arrow()
                }
            }
        }

        if (!survivor) {
            HeroCard(Icons.Rounded.Favorite, "Cheer them on", "See the words they found again and send a heart") {
                app.screen = Screen.WALL
            }
        }
        Card(Modifier.fillMaxWidth(), onClick = { app.screen = Screen.MY_WORDS }, padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssetImage(Library.imagePath("kettle"), Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)), 300)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("My words", style = MaterialTheme.typography.titleLarge)
                    Muted(if (survivor) "Photos of your own people and things" else "Add photos of their people and things")
                }
                Arrow()
            }
        }
        // Only while this phone could run the model but hasn't got it; gone once dismissed or ready.
        ModelBanner()
        Eyebrow(if (survivor) "Your progress" else "Their progress", Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(
                Icons.Rounded.AutoAwesome, cs.secondaryContainer, cs.primary, today,
                if (today == 1) "word to practise" else "words to practise", "Practice", Modifier.weight(1f),
            ) { app.screen = Screen.PRACTICE }
            Stat(
                Icons.Rounded.Favorite, cs.tertiaryContainer, cs.tertiary, wins, "found again", "See them", Modifier.weight(1f),
            ) { app.screen = Screen.WALL }
        }
    }
}

/** The main thing to do, big and obvious. */
@Composable
private fun HeroCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(onClick = onClick, shape = RoundedCornerShape(32.dp), color = cs.primary, contentColor = cs.onPrimary,
        modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp)) {
        Column(Modifier.padding(22.dp)) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(cs.onPrimary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(36.dp))
            }
            Spacer(Modifier.height(28.dp))
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(sub, style = MaterialTheme.typography.bodyLarge,
                    color = cs.onPrimary.copy(alpha = 0.85f), modifier = Modifier.weight(1f))
                Box(Modifier.size(52.dp).clip(CircleShape).background(cs.onPrimary), contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(28.dp), tint = cs.primary)
                }
            }
        }
    }
}

@Composable
private fun Arrow() = Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(28.dp),
    tint = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Stat(
    icon: androidx.compose.ui.graphics.vector.ImageVector, bg: Color, fg: Color, n: Int?, label: String, cta: String,
    modifier: Modifier, onClick: () -> Unit,
) {
    Card(modifier, onClick = onClick, padding = 18.dp) {
        Icon(icon, null, Modifier.size(28.dp), tint = fg)
        Spacer(Modifier.height(10.dp))
        Text(n?.toString() ?: "–", style = MaterialTheme.typography.displayMedium)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(cta, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}
