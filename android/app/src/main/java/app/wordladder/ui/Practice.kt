@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package app.wordladder.ui

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.wordladder.Fb
import app.wordladder.ai.Hybrid
import app.wordladder.audio.Speech
import app.wordladder.data.DeckCard
import app.wordladder.data.Moment
import app.wordladder.data.MomentSource
import app.wordladder.data.Source
import app.wordladder.data.StuckWord
import app.wordladder.data.Store
import app.wordladder.library.Library
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun niceDate(key: String): String {
    if (key == Store.yesterdayKey()) return "last night"
    return runCatching { LocalDate.parse(key).format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)) }.getOrDefault(key)
}

/**
 * Evening practice deck from the day's stuck words. Hints are written in the cloud
 * (richer, not time-critical); pictures and voices come from the bundled library.
 */
@Composable
fun PracticeScreen() {
    val app = LocalApp.current
    val profile = app.profile ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cards by remember { mutableStateOf<List<DeckCard>?>(null) }
    var deckDate by remember { mutableStateOf<String?>(null) }
    var todayWords by remember { mutableStateOf<List<StuckWord>>(emptyList()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var i by remember { mutableIntStateOf(0) }
    var found by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(profile.circleId) {
        try {
            todayWords = Store.todaysWords(profile.circleId, Fb.rc.num("max_deck_size").toInt())
            val deck = Store.loadLatestDeck(profile.circleId)
            deckDate = deck?.date
            cards = deck?.cards.orEmpty()
        } catch (e: Exception) {
            android.util.Log.w("Practice", "load", e)
            error = "Practice didn’t load. Please check the connection and try again."
            cards = emptyList()
        }
    }

    fun restart() { i = 0; found = 0; finished = false }

    fun build() = scope.launch {
        error = null
        try {
            val out = todayWords.mapIndexed { n, w ->
                busy = "Making a card for word ${n + 1} of ${todayWords.size}…"
                val (ladder, _) = Hybrid.buildLadder(w.word, InferenceMode.PREFER_IN_CLOUD)
                DeckCard(w.word, ladder, Library.imagePath(w.word)?.let { "/$it" }, Library.voicePath(w.word)?.let { "/$it" })
            }
            Store.saveDeck(profile.circleId, out)
            cards = out
            deckDate = Store.todayKey()
            restart()
        } catch (e: Exception) {
            error = if (ctx.isOnline()) "Today’s practice couldn’t be made just now. Please try again later."
            else "Making practice needs a connection. Your words are saved, so try again when you’re online."
        } finally {
            busy = null
        }
    }

    val list = cards
    val card = list?.getOrNull(i)
    val canBuild = todayWords.isNotEmpty() && deckDate != Store.todayKey()
    val buildLabel = "Make today’s practice (${todayWords.size} word${if (todayWords.size == 1) "" else "s"})"
    val ladderState = if (card != null && !finished) rememberLadder(card.ladder, profile.prefs.cueOrder) else null

    ScreenFrame(
        onBack = { Speech.stop(); app.screen = Screen.HOME },
        trailing = { SourceBadge(Source.IN_CLOUD, profile.prefs.showSourceBadge && card != null) },
        actions = {
            if (busy == null) when {
                card != null && finished -> {
                    if (canBuild) BigButton(buildLabel, { build() }, Kind.PRIMARY, emoji = "✨")
                    BigButton("Go again", { restart() }, if (canBuild) Kind.NORMAL else Kind.PRIMARY, emoji = "🔁")
                    BigButton("Home", { app.screen = Screen.HOME }, Kind.QUIET, emoji = "🏠")
                }
                ladderState != null -> LadderActions(ladderState, onDone = { level, ok ->
                    scope.launch {
                        Store.logMoment(profile.circleId, Moment(
                            word = card!!.word, cueLevelReached = level, found = ok,
                            source = MomentSource.PRACTICE, inferenceSource = "practice",
                        ))
                    }
                    if (ok) found++
                    if (i + 1 >= list!!.size) finished = true else i++
                })
                canBuild -> BigButton(buildLabel, { build() }, Kind.PRIMARY, emoji = "✨",
                    note = "Hints are written in the cloud from the words, never from your photos.")
            }
        },
    ) {
        val b = busy
        when {
            b != null -> Thinking(b)
            list == null -> Thinking("Loading practice…")
            card != null && finished -> {
                Text("🎉", style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 32.dp))
                Prompt("That’s the deck. You found $found of ${list.size}.")
            }
            card != null && ladderState != null -> {
                Muted(
                    (if (deckDate != null && deckDate != Store.todayKey()) "Practice from ${niceDate(deckDate!!)} · " else "") +
                        "Card ${i + 1} of ${list.size}",
                )
                val img by produceState<String?>(null, card) { value = resolve(profile.circleId, card.imageUrl) }
                if (card.imageUrl != null) {
                    AssetImage(img, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp)), crop = false)
                }
                if (card.audioUrl != null) {
                    BigButton("Listen", {
                        scope.launch { resolve(profile.circleId, card.audioUrl)?.let { Speech.play(it) } }
                    }, Kind.QUIET, emoji = "🔊")
                }
                LadderView(ladderState, profile.prefs.speakHints)
            }
            !canBuild && error == null -> Prompt("Words you get stuck on today will become tonight’s practice.", muted = true)
        }
        error?.let { if (busy == null) Muted(it) }
    }
}

/** Deck files: bundled ("/library/x.jpg") or saved by the web app in Firestore ("asset:<id>"). */
private suspend fun resolve(circleId: String, url: String?): String? = when {
    url == null -> null
    url.startsWith("asset:") -> runCatching { Store.deckAssetDataUrl(circleId, url) }.getOrNull()
    else -> url.removePrefix("/")
}
