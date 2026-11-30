package app.wordladder.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.wordladder.ai.Hybrid
import app.wordladder.ai.ModelState

/** The shared on-device model state, as Compose state. */
@Composable
fun rememberModelState(): State<ModelState> = Hybrid.model.collectAsState()

/** Remembers on this phone that the Home download card was put away. Any failure means "not dismissed". */
object ModelBannerPrefs {
    private const val FILE = "on_device"
    private const val KEY = "home_banner_dismissed"
    private var ctx: Context? = null

    fun init(context: Context) { ctx = context.applicationContext }

    fun dismissed(): Boolean = try {
        ctx?.getSharedPreferences(FILE, Context.MODE_PRIVATE)?.getBoolean(KEY, false) ?: false
    } catch (_: Exception) { false }

    fun dismiss() {
        try { ctx?.getSharedPreferences(FILE, Context.MODE_PRIVATE)?.edit()?.putBoolean(KEY, true)?.apply() }
        catch (_: Exception) { }
    }
}

/** A compact progress bar and one line of text. Indeterminate when the size isn't known yet. */
@Composable
fun ModelProgress(s: ModelState.Downloading, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val f = ModelState.fraction(s)
        if (f != null) LinearProgressIndicator(progress = { f }, Modifier.fillMaxWidth().height(6.dp),
            color = cs.primary, trackColor = cs.surfaceContainerHigh, strokeCap = StrokeCap.Round)
        else LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp),
            color = cs.primary, trackColor = cs.surfaceContainerHigh, strokeCap = StrokeCap.Round)
        Muted(ModelState.progressText(s), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

/**
 * Small card on Home while this phone could run the model but doesn't have it yet.
 * Shows nothing when the model is ready, can't run, or the card was dismissed.
 */
@Composable
fun ModelBanner() {
    val state by rememberModelState()
    var dismissed by remember { mutableStateOf(ModelBannerPrefs.dismissed()) }
    if (!ModelState.showHomeBanner(state, dismissed)) return
    val cs = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth(), padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.PhoneAndroid, null, Modifier.size(28.dp), tint = cs.primary)
            Spacer(Modifier.width(14.dp))
            Text("Make WordLadder private and offline: download the on-device model",
                style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            RoundIcon(Icons.Rounded.Close, "Dismiss, don’t show this again", {
                ModelBannerPrefs.dismiss(); dismissed = true
            }, size = 48.dp, content = cs.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        when (val s = state) {
            is ModelState.Downloading -> ModelProgress(s)
            is ModelState.Failed -> {
                Muted(s.message)
                Spacer(Modifier.height(8.dp))
                BigButton("Try again", Hybrid::startDownload, icon = Icons.Rounded.Refresh)
            }
            else -> BigButton("Download", Hybrid::startDownload, icon = Icons.Rounded.Download,
                note = "One time, best on Wi-Fi")
        }
    }
}
