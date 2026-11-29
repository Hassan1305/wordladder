package app.wordladder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import kotlinx.coroutines.delay
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wordladder.audio.Speech
import app.wordladder.data.CueKind
import app.wordladder.data.LadderData

private val CUE_ICON = mapOf(CueKind.USE to Icons.Rounded.FrontHand, CueKind.CATEGORY to Icons.Rounded.Category,
    CueKind.FIRST_SOUND to Icons.Rounded.TextFields)
private val CUE_LABEL = mapOf(CueKind.USE to "What it’s for", CueKind.CATEGORY to "What kind of thing",
    CueKind.FIRST_SOUND to "First sound")

/** Ladder progress shared with the screen, so its buttons can sit in the thumb zone. */
class LadderState(
    val ladder: LadderData, order: List<CueKind>,
    /** Opens already revealed (recorded as shown, not found), for the "skip hints" setting. */
    val skipped: Boolean = false,
    /** Called with a cue's text when it is displayed (used to rotate a family item's hints). */
    val onCueShown: ((String) -> Unit)? = null,
) {
    val cues = order.filter { ladder.cues[it].isNotBlank() }
    var step by mutableIntStateOf(0)
    var result by mutableStateOf<Pair<Int, Boolean>?>(if (skipped) 4 to false else null) // level, found
    val revealed get() = result != null
    val canHint get() = step < cues.size

    /** level: 0..3 = found after that many hints, 4 = word revealed. */
    fun finish(found: Boolean) { result = (if (found) step else 4) to found }
}

/** Rungs: one per hint, then the word. Filled as you climb. */
@Composable
fun Rungs(total: Int, filled: Int, done: Boolean, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total + 1) { i ->
            val on = i < filled || (done && i == total)
            val c by animateColorAsState(
                when { done && i == total -> cs.secondary; on -> cs.primary; else -> cs.surfaceContainerHigh }, label = "r",
            )
            Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(c))
        }
    }
}

/**
 * One hint per tap, least help first. The word is shown last.
 * No timers, no scores, no red error states.
 */
@Composable
fun LadderView(s: LadderState, speakHints: Boolean, pic: String? = null) {
    LaunchedEffect(s.step) {
        if (s.step > 0 && !s.revealed) s.onCueShown?.invoke(s.ladder.cues[s.cues[s.step - 1]])
        if (speakHints && s.step > 0 && !s.revealed) Speech.speak(s.ladder.cues[s.cues[s.step - 1]])
    }
    LaunchedEffect(s.revealed) {
        if (speakHints && s.revealed) Speech.sayWord(s.ladder.word, s.ladder.sentence)
    }
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Rungs(s.cues.size, s.step, s.revealed)
        Eyebrow(
            when {
                s.revealed -> "The word"
                s.step == 0 -> "${s.cues.size} hints ready"
                else -> "Hint ${s.step} of ${s.cues.size}"
            },
        )
        if (s.revealed) {
            AnimatedVisibility(true, enter = fadeIn() + scaleIn(initialScale = 0.9f)) {
                Card(Modifier.fillMaxWidth(), color = cs.secondaryContainer, padding = 20.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (pic != null) AssetImage(pic, Modifier.size(88.dp).clip(RoundedCornerShape(21.dp)), 264)
                        else WordPic(s.ladder.word, 88)
                        Spacer(Modifier.weight(1f))
                        RoundIcon(Icons.AutoMirrored.Rounded.VolumeUp, "Say the word", { Speech.sayWord(s.ladder.word) },
                            size = 60.dp, container = cs.secondary, content = cs.onSecondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    BasicText(
                        s.ladder.word.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.displayMedium.copy(color = cs.onSecondaryContainer),
                        maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 52.sp),
                    )
                }
            }
            listOf(s.ladder.sentence, s.ladder.sentenceAlt).filter { it.isNotBlank() }.forEach { line ->
                Surface(shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerLow, border = paperEdge(),
                    onClick = { Speech.speak(line) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Say it", tint = cs.primary)
                        Spacer(Modifier.width(14.dp))
                        Text(line, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Muted("Try saying it out loud with the sentence.", center = true, modifier = Modifier.fillMaxWidth())
        }
        if (s.step == 0 && !s.revealed) {
            Card(Modifier.fillMaxWidth(), padding = 20.dp) {
                Text("Take your time.", style = MaterialTheme.typography.headlineMedium)
                Muted("Say it if you can. Tap Hint when you’d like a little help.")
            }
        }
        // Bring each new hint into view: on a phone it would otherwise land under the buttons.
        val newest = remember { BringIntoViewRequester() }
        LaunchedEffect(s.step, s.revealed) { if (s.step > 0) { delay(350); newest.bringIntoView() } }
        s.cues.take(s.step).forEachIndexed { i, k ->
            val latest = i == s.step - 1 && !s.revealed
            AnimatedVisibility(true, enter = fadeIn() + expandVertically()) {
                // Newest hint: a white card outlined in ink. Earlier hints step back to flat grey.
                Surface(
                    shape = RoundedCornerShape(22.dp), color = if (latest) cs.surfaceContainerLow else cs.surfaceContainer,
                    border = if (latest) BorderStroke(2.dp, cs.primary) else null,
                    onClick = { Speech.speak(s.ladder.cues[k]) },
                    modifier = Modifier.fillMaxWidth()
                        .then(if (i == s.step - 1) Modifier.bringIntoViewRequester(newest) else Modifier)
                        .semantics { contentDescription = "Hear: ${s.ladder.cues[k]}" },
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(CUE_ICON[k]!!, null, Modifier.size(30.dp), tint = cs.primary)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Eyebrow(when {
                                k == CueKind.USE && s.ladder.useLabel.isNotBlank() -> s.ladder.useLabel
                                k == CueKind.CATEGORY && s.ladder.categoryLabel.isNotBlank() -> s.ladder.categoryLabel
                                else -> CUE_LABEL[k] ?: ""
                            })
                            Text(s.ladder.cues[k], style = MaterialTheme.typography.titleLarge)
                        }
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = cs.primary)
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
    // "Got it" sits on the thumb side (left by default: a stroke often weakens the right hand).
    val left = LocalApp.current.profile?.prefs?.leftHanded ?: true
    if (r == null) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val got: @Composable () -> Unit = {
                BigButton("Got it", { s.finish(true) }, Kind.PRIMARY, icon = Icons.Rounded.Check, modifier = Modifier.weight(1f))
            }
            if (left) got()
            if (s.canHint) BigButton(if (s.step == 0) "Hint" else "Next hint", { s.step++ }, icon = Icons.Rounded.Lightbulb,
                modifier = Modifier.weight(1f))
            else BigButton("Show word", { s.finish(false) }, icon = Icons.Rounded.Visibility, modifier = Modifier.weight(1f))
            if (!left) got()
        }
        // One tap, no penalty. When "Show word" is already the main button, don't offer it twice.
        if (s.canHint) BigButton("Show me the word", { s.finish(false) }, Kind.QUIET, icon = Icons.Rounded.Visibility)
        if (onNotIt != null) BigButton("That’s not it", onNotIt, Kind.QUIET, icon = Icons.AutoMirrored.Rounded.Undo)
    } else {
        BigButton("Done", { Speech.stop(); onDone(r.first, r.second) }, Kind.PRIMARY, icon = Icons.Rounded.Check)
        // With "skip hints" the word is already up; they can still say it was the wrong guess.
        if (s.skipped && onNotIt != null) BigButton("That’s not it", onNotIt, Kind.QUIET, icon = Icons.AutoMirrored.Rounded.Undo)
    }
}

@Composable
fun rememberLadder(ladder: LadderData, order: List<CueKind>, skip: Boolean = false, onCueShown: ((String) -> Unit)? = null) =
    remember(ladder) { LadderState(ladder, order, skip, onCueShown) }

/** End of a word: a pop, the word, and what happens next. */
@Composable
fun Saved(word: String, found: Boolean) {
    Celebrate(if (found) Icons.Rounded.Check else Icons.Rounded.Lightbulb,
        if (found) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary)
    Text(word.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.displayMedium,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Text(if (found) "You found it." else "Saved for tonight’s practice.", style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}
