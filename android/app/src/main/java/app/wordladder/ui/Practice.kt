@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package app.wordladder.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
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
import app.wordladder.data.HintHistory
import app.wordladder.data.Moment
import app.wordladder.data.MyItem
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
    var playOld by remember { mutableStateOf(false) }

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

    // "My words" cards pick their hints again each time, so repeating practice varies.
    var pass by remember { mutableIntStateOf(0) }
    var myItems by remember { mutableStateOf<List<MyItem>>(emptyList()) }
    LaunchedEffect(profile.circleId) { myItems = Store.loadItems(profile.circleId) }
    fun restart() { i = 0; found = 0; finished = false; pass++ }

    fun build() = scope.launch {
        error = null
        try {
            // "My words" first: the family's own photo and hints, no AI.
            val mine = Store.loadItems(profile.circleId).associateBy { it.name.trim().lowercase() }
            val out = todayWords.mapIndexed { n, w ->
                busy = "Making a card for word ${n + 1} of ${todayWords.size}…"
                val own = mine[w.word.trim().lowercase()]
                if (own != null) DeckCard(own.name, own.ladder(profile.circleId), "item:${own.id}")
                else {
                    val (ladder, _) = Hybrid.buildLadder(w.word, InferenceMode.PREFER_IN_CLOUD)
                    DeckCard(w.word, ladder, Library.imagePath(w.word)?.let { "/$it" }, Library.voicePath(w.word)?.let { "/$it" })
                }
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
    val canBuild = todayWords.isNotEmpty() && deckDate != Store.todayKey()
    // Today's new words come first; an older deck plays only if they ask for it.
    val card = if (canBuild && !playOld) null else list?.getOrNull(i)
    val buildLabel = "Make practice cards"
    val itemId = card?.imageUrl?.takeIf { it.startsWith("item:") }?.removePrefix("item:")
    val ladder = remember(card, i, pass, myItems) {
        itemId?.let { id -> myItems.firstOrNull { it.id == id }?.ladder(profile.circleId) } ?: card?.ladder
    }
    // Practice is about finding the word, so it ignores the "skip hints" setting.
    val ladderState = if (card != null && ladder != null && !finished) rememberLadder(ladder, profile.prefs.cueOrder, false,
        itemId?.let { id -> { text: String -> HintHistory.markShown(profile.circleId, id, text) } }) else null

    ScreenFrame(
        onBack = { Speech.stop(); app.screen = Screen.HOME },
        progress = if (list != null && card != null && !finished && busy == null) (i + 1f) / list.size else null,
        title = if (card == null || finished) "Practice" else null,
        // Library words and "My words" use built-in hints; anything else was written in the cloud.
        trailing = {
            val builtIn = card != null && (card.imageUrl?.startsWith("item:") == true || Library.ladder(card.word) != null)
            SourceBadge(if (builtIn) Source.TEMPLATE else Source.IN_CLOUD, profile.prefs.showSourceBadge && card != null && !finished)
        },
        actions = {
            if (busy == null) when {
                card != null && finished -> {
                    if (canBuild) BigButton(buildLabel, { build() }, Kind.PRIMARY, icon = Icons.Rounded.AutoAwesome)
                    BigButton("Go again", { restart() }, if (canBuild) Kind.NORMAL else Kind.PRIMARY, icon = Icons.Rounded.Replay)
                    BigButton("Home", { app.screen = Screen.HOME }, Kind.QUIET, icon = Icons.Rounded.Home)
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
                canBuild -> {
                    BigButton(buildLabel, { build() }, Kind.PRIMARY, icon = Icons.Rounded.AutoAwesome,
                        note = "Made from the words. Camera photos are never sent.")
                    if (!list.isNullOrEmpty()) BigButton("Practise the last cards instead", { playOld = true; restart() },
                        Kind.QUIET, icon = Icons.Rounded.Replay)
                }
            }
        },
    ) {
        val b = busy
        val cs = MaterialTheme.colorScheme
        when {
            b != null -> Thinking(b)
            list == null -> Thinking("Loading practice…")
            card != null && finished -> {
                Celebrate(Icons.Rounded.EmojiEvents, cs.secondary)
                Text("That’s the deck", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth())
                Text("You found $found of ${list.size} words.", style = MaterialTheme.typography.titleLarge,
                    color = cs.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Card(Modifier.fillMaxWidth(), padding = 14.dp) {
                    list.forEach { c ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            WordPic(c.word, 44)
                            Spacer(Modifier.width(14.dp))
                            Text(c.word.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            card != null && ladderState != null -> {
                Eyebrow(
                    "Card ${i + 1} of ${list.size}" +
                        (if (deckDate != null && deckDate != Store.todayKey()) " · from ${niceDate(deckDate!!)}" else ""),
                )
                // Library picture, else the person's own photo of it (kept on this phone).
                val own = remember(card) { if (card.imageUrl == null) Library.ownPhotoPath(card.word) else null }
                // produceState keeps its value when the key changes, so reset it per card or the last card's picture lingers.
                val img by produceState(own, card) {
                    value = own
                    if (card.imageUrl != null) value = resolve(profile.circleId, card.imageUrl)
                }
                val hasPic = card.imageUrl != null || own != null
                // No picture to look at: start with the first hint so there is always something to go on.
                LaunchedEffect(card) { if (!hasPic && ladderState.step == 0 && ladderState.canHint) ladderState.step = 1 }
                // The flashcard: picture and question on one sheet of paper. Once hints start
                // it folds into a small header, so the hints stay on screen above the buttons.
                val compact = ladderState.step > 0 || ladderState.revealed
                // Tap the picture to see it full size.
                var zoom by remember(card) { mutableStateOf(false) }
                if (zoom) androidx.compose.ui.window.Dialog(onDismissRequest = { zoom = false }) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White)
                        .clickable(onClickLabel = "Close") { zoom = false }) {
                        AssetImage(img, Modifier.fillMaxWidth().heightIn(min = 280.dp, max = 560.dp), 1600, crop = false)
                    }
                }
                Card(Modifier.fillMaxWidth().animateContentSize(), padding = 0.dp) {
                    if (hasPic && compact) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AssetImage(img, Modifier.size(128.dp).clip(RoundedCornerShape(18.dp)).background(Color.White)
                                .clickable(onClickLabel = "Enlarge picture") { zoom = true }, 384)
                            Spacer(Modifier.width(16.dp))
                            Text("What is this?", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            if (card.audioUrl != null) RoundIcon(Icons.AutoMirrored.Rounded.VolumeUp, "Listen", {
                                scope.launch { resolve(profile.circleId, card.audioUrl)?.let { Speech.play(it) } }
                            }, size = 52.dp, container = cs.primary, content = cs.onPrimary)
                        }
                    } else if (hasPic) {
                        Box {
                            AssetImage(img, Modifier.fillMaxWidth().aspectRatio(1.15f).background(Color.White)
                                .clickable(onClickLabel = "Enlarge picture") { zoom = true })
                            if (card.audioUrl != null) {
                                RoundIcon(Icons.AutoMirrored.Rounded.VolumeUp, "Listen", {
                                    scope.launch { resolve(profile.circleId, card.audioUrl)?.let { Speech.play(it) } }
                                }, Modifier.align(Alignment.BottomEnd).padding(14.dp), size = 60.dp,
                                    container = cs.primary, content = cs.onPrimary)
                            }
                        }
                    }
                    if (!(hasPic && compact)) Text(if (hasPic) "What is this?" else "What’s the word?", style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp))
                }
                LadderView(ladderState, profile.prefs.speakHints, img?.takeIf { card.imageUrl?.startsWith("item:") == true })
            }
            !canBuild && error == null -> {
                EmptyState("lamp", "Nothing to practise yet", "Words you get stuck on today become tonight’s practice cards.")
            }
            canBuild -> {
                // No list of the words here: seeing them first would spoil the practice.
                EmptyState("pillow", "${todayWords.size} word${if (todayWords.size == 1) "" else "s"} from today",
                    "The words you got stuck on today, each with its hints.")
            }
        }
        error?.let { if (busy == null) Muted(it) }
    }
}

/** Deck files: bundled ("/library/x.jpg") or saved by the web app in Firestore ("asset:<id>"). */
private suspend fun resolve(circleId: String, url: String?): String? = when {
    url == null -> null
    url.startsWith("asset:") -> runCatching { Store.deckAssetDataUrl(circleId, url) }.getOrNull()
    url.startsWith("item:") -> Store.itemPhoto(circleId, url.removePrefix("item:"))
    else -> url.removePrefix("/")
}
