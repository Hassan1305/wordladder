@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package app.wordladder.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import app.wordladder.ai.Hybrid
import app.wordladder.data.Candidate
import app.wordladder.data.LadderData
import app.wordladder.data.Moment
import app.wordladder.data.MomentSource
import app.wordladder.data.Source
import app.wordladder.data.Store
import app.wordladder.library.Library
import kotlinx.coroutines.launch

private val ROOMS = listOf("kitchen" to "🍳", "bathroom" to "🛁", "bedroom" to "🛏️", "living room" to "🛋️", "outside" to "🌳")
private val KINDS = listOf("food" to "🍎", "tool" to "🔧", "clothing" to "👕", "person" to "🧑", "place" to "📍")
private val KIND_ICON = KINDS.toMap()

private sealed interface DescPhase {
    data object Room : DescPhase
    data class Kind(val room: String) : DescPhase
    data object Thinking : DescPhase
    data class Choose(val cands: List<Candidate>, val source: Source, val kind: String) : DescPhase
    data class Ladder(val ladder: LadderData, val source: Source, val kind: String) : DescPhase
    data class Saved(val word: String, val found: Boolean) : DescPhase
    data object Error : DescPhase
}

/** Text only, so it works offline on the phone: tap tiles, get candidate words, then the hints. */
@Composable
fun DescribeScreen() {
    val app = LocalApp.current
    val profile = app.profile ?: return
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf<DescPhase>(DescPhase.Room) }

    fun suggest(room: String, kind: String) = scope.launch {
        phase = DescPhase.Thinking
        phase = try {
            val (d, s) = Hybrid.describeCandidates(room, kind)
            DescPhase.Choose(d.candidates, s, kind)
        } catch (e: Exception) { android.util.Log.w("Describe", "suggest", e); DescPhase.Error }
    }

    fun pick(word: String, kind: String) = scope.launch {
        phase = DescPhase.Thinking
        val (l, s) = Hybrid.buildLadder(word)
        phase = DescPhase.Ladder(l, s, kind)
    }

    val p = phase
    val ladderState = (p as? DescPhase.Ladder)?.let { rememberLadder(it.ladder, profile.prefs.cueOrder) }

    ScreenFrame(
        onBack = { app.screen = Screen.HOME },
        trailing = {
            when (p) {
                is DescPhase.Ladder -> SourceBadge(p.source, profile.prefs.showSourceBadge)
                is DescPhase.Choose -> SourceBadge(p.source, profile.prefs.showSourceBadge)
                else -> {}
            }
        },
        actions = {
            when (p) {
                is DescPhase.Kind -> BigButton("Back", { phase = DescPhase.Room }, Kind.QUIET, emoji = "⬅️")
                is DescPhase.Choose -> BigButton("None of these", { phase = DescPhase.Room }, Kind.QUIET, emoji = "↩️")
                is DescPhase.Ladder -> LadderActions(ladderState!!, onDone = { level, found ->
                    scope.launch {
                        Store.logMoment(profile.circleId, Moment(
                            word = p.ladder.word, category = p.kind, cueLevelReached = level, found = found,
                            source = MomentSource.DESCRIBE, inferenceSource = p.source.key,
                        ))
                    }
                    phase = DescPhase.Saved(p.ladder.word, found)
                })
                is DescPhase.Saved -> {
                    BigButton("Another word", { phase = DescPhase.Room }, Kind.PRIMARY, emoji = "🧩")
                    BigButton("Home", { app.screen = Screen.HOME }, emoji = "🏠")
                }
                DescPhase.Error -> BigButton("Try again", { phase = DescPhase.Room }, Kind.PRIMARY, emoji = "↩️")
                else -> {}
            }
        },
    ) {
        when (p) {
            DescPhase.Room -> {
                Prompt("Where is it?")
                Tiles(ROOMS) { phase = DescPhase.Kind(it) }
            }
            is DescPhase.Kind -> {
                Prompt("What kind of thing?")
                Tiles(KINDS) { suggest(p.room, it) }
            }
            DescPhase.Thinking -> Thinking()
            is DescPhase.Choose -> {
                Prompt("Is it one of these?")
                p.cands.forEach { c ->
                    Card(Modifier.fillMaxWidth(), onClick = { pick(c.word, p.kind) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WordPic(c.word, fallbackEmoji = KIND_ICON[p.kind] ?: "🔹")
                            Spacer(Modifier.width(16.dp))
                            Text(c.word.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
            is DescPhase.Ladder -> LadderView(ladderState!!, profile.prefs.speakHints)
            is DescPhase.Saved -> Saved(p.word, p.found)
            DescPhase.Error -> Prompt("That didn’t work this time.")
        }
    }
}

@Composable
private fun Tiles(items: List<Pair<String, String>>, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (label, emoji) ->
                    Surface(
                        onClick = { onPick(label) }, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.weight(1f),
                    ) {
                        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            AssetImage(Library.tilePath(label), Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)), 480) {
                                Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                                    Text(emoji, style = MaterialTheme.typography.displayMedium)
                                }
                            }
                            Text(label.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
