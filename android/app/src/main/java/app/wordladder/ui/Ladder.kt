package app.wordladder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.wordladder.audio.Speech
import app.wordladder.data.CueKind
import app.wordladder.data.LadderData

private val CUE_ICON = mapOf(CueKind.USE to "✋", CueKind.CATEGORY to "🗂️", CueKind.FIRST_SOUND to "🔤")

/** Ladder progress shared with the screen, so its buttons can sit in the thumb zone. */
class LadderState(val ladder: LadderData, order: List<CueKind>) {
    val cues = order.filter { ladder.cues[it].isNotBlank() }
    var step by mutableIntStateOf(0)
    var result by mutableStateOf<Pair<Int, Boolean>?>(null) // level, found
    val revealed get() = result != null
    val canHint get() = step < cues.size

    /** level: 0..3 = found after that many hints, 4 = word revealed. */
    fun finish(found: Boolean) { result = (if (found) step else 4) to found }
}

/**
 * One hint per tap, least help first. The word is shown last.
 * No timers, no scores, no red error states.
 */
@Composable
fun LadderView(s: LadderState, speakHints: Boolean) {
    LaunchedEffect(s.step) {
        if (speakHints && s.step > 0 && !s.revealed) Speech.speak(s.ladder.cues[s.cues[s.step - 1]])
    }
    LaunchedEffect(s.revealed) {
        if (speakHints && s.revealed) Speech.sayWord(s.ladder.word, s.ladder.sentence)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (s.step == 0 && !s.revealed) Prompt("Take your time. Ready for a hint?", muted = true)
        s.cues.take(s.step).forEach { k ->
            AnimatedVisibility(true, enter = fadeIn() + expandVertically()) {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp,
                    onClick = { Speech.speak(s.ladder.cues[k]) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(CUE_ICON[k] ?: "", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(14.dp))
                        Text(s.ladder.cues[k], style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }
        if (s.revealed) {
            Text(
                s.ladder.word, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            listOf(s.ladder.sentence, s.ladder.sentenceAlt).filter { it.isNotBlank() }.forEach { line ->
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer,
                    onClick = { Speech.speak(line) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Say it")
                        Spacer(Modifier.width(14.dp))
                        Text(line, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

/** The ladder's buttons, for the screen's pinned action area. */
@Composable
fun LadderActions(s: LadderState, onDone: (level: Int, found: Boolean) -> Unit, onNotIt: (() -> Unit)? = null) {
    val r = s.result
    if (r == null) {
        BigButton("I got it", { s.finish(true) }, Kind.PRIMARY, emoji = "✅")
        if (s.canHint) BigButton(if (s.step == 0) "Hint" else "Next hint", { s.step++ }, emoji = "💡")
        else BigButton("Show the word", { s.finish(false) }, emoji = "👀")
        if (onNotIt != null) BigButton("That's not it", onNotIt, Kind.QUIET, emoji = "↩️")
    } else {
        BigButton("Done", { Speech.stop(); onDone(r.first, r.second) }, Kind.PRIMARY, emoji = "👍")
    }
}

@Composable
fun rememberLadder(ladder: LadderData, order: List<CueKind>) = remember(ladder) { LadderState(ladder, order) }
