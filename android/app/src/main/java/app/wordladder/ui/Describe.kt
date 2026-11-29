package app.wordladder.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.wordladder.ai.Validate
import app.wordladder.data.HintHistory
import app.wordladder.data.LadderData
import app.wordladder.data.Moment
import app.wordladder.data.MyItem
import app.wordladder.data.MyWords
import app.wordladder.data.MomentSource
import app.wordladder.data.Source
import app.wordladder.data.Store
import app.wordladder.library.Library
import kotlinx.coroutines.launch

private val ROOMS = listOf("kitchen", "bathroom", "bedroom", "living room", "outside")
private val KINDS = listOf("food", "tool", "clothing", "thing", "person", "place")
private val KIND_LABEL = mapOf("food" to "Food or drink", "clothing" to "Clothes", "thing" to "Other thing")
/** Tile pictures; "thing" has no tile of its own, so it borrows a library picture. */
private fun tile(key: String) = if (key == "thing") "library/lamp.jpg" else Library.tilePath(key)

private sealed interface DescPhase {
    data object Room : DescPhase
    data class Kind(val room: String) : DescPhase
    data class Pick(val room: String, val kind: String) : DescPhase
    data class Ladder(val ladder: LadderData, val room: String, val kind: String, val pic: String?,
                      val source: Source = Source.TEMPLATE,
                      val itemId: String? = null) : DescPhase
    data class Saved(val word: String, val found: Boolean) : DescPhase
}

/**
 * Where is it, what kind of thing, then pick its picture. Pictures only, never the
 * words: the person knows the thing, it is the name that won't come. Every picture is
 * a library word with hand-written hints, so this needs no AI and works offline.
 */
@Composable
fun DescribeScreen() {
    val app = LocalApp.current
    val profile = app.profile ?: return
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf<DescPhase>(DescPhase.Room) }
    // The family's own photos ("My words") come first in the picture grid.
    var mine by remember { mutableStateOf<List<MyItem>>(emptyList()) }
    DisposableEffect(profile.circleId) {
        val reg = Store.subscribeItems(profile.circleId) { mine = it }
        onDispose { reg.remove() }
    }

    fun pick(word: String, room: String, kind: String) {
        phase = DescPhase.Ladder(Library.ladder(word) ?: Validate.templateLadder(word), room, kind, Library.imagePath(word))
    }
    fun pickMine(item: MyItem, room: String, kind: String) {
        phase = DescPhase.Ladder(item.ladder(profile.circleId), room, kind, item.photo, item.source, item.id)
    }

    val p = phase
    val ladderState = (p as? DescPhase.Ladder)?.let {
        // A family item rotates its hints: remember which one was shown (see HintPick).
        val own = it.itemId
        rememberLadder(it.ladder, profile.prefs.cueOrder, profile.prefs.skipHints,
            if (own == null) null else { text -> HintHistory.markShown(profile.circleId, own, text) })
    }
    val progress = when (p) {
        DescPhase.Room -> 0.25f
        is DescPhase.Kind -> 0.5f
        is DescPhase.Pick -> 0.75f
        else -> null
    }

    ScreenFrame(
        onBack = {
            when (p) {
                is DescPhase.Kind -> phase = DescPhase.Room
                is DescPhase.Pick -> phase = DescPhase.Kind(p.room)
                is DescPhase.Ladder -> phase = DescPhase.Pick(p.room, p.kind)
                else -> app.screen = Screen.HOME
            }
        },
        progress = progress,
        trailing = { if (p is DescPhase.Ladder) SourceBadge(p.source, profile.prefs.showSourceBadge) },
        actions = {
            when (p) {
                is DescPhase.Pick -> {
                    BigButton("Take a photo instead", { app.screen = Screen.STUCK }, icon = Icons.Rounded.PhotoCamera)
                    BigButton("Start again", { phase = DescPhase.Room }, Kind.QUIET, icon = Icons.AutoMirrored.Rounded.Undo)
                }
                is DescPhase.Ladder -> LadderActions(ladderState!!, onDone = { level, found ->
                    scope.launch {
                        Store.logMoment(profile.circleId, Moment(
                            word = p.ladder.word, category = p.kind, cueLevelReached = level, found = found,
                            source = MomentSource.DESCRIBE, inferenceSource = p.source.key,
                        ))
                    }
                    phase = DescPhase.Saved(p.ladder.word, found)
                }, onNotIt = { phase = DescPhase.Pick(p.room, p.kind) })
                is DescPhase.Saved -> {
                    BigButton("Another word", { phase = DescPhase.Room }, Kind.PRIMARY, icon = Icons.Rounded.Extension)
                    BigButton("Home", { app.screen = Screen.HOME }, Kind.QUIET, icon = Icons.Rounded.Home)
                }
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
                Tiles(KINDS) { phase = DescPhase.Pick(p.room, it) }
            }
            is DescPhase.Pick -> {
                Prompt("Which one is it?")
                Muted("Tap its picture. The hints come next.")
                val own = mine.filter { it.kind == p.kind && (!MyWords.hasRoom(it.kind) || it.room.isBlank() || it.room == p.room) }
                val lib = remember(p) { Library.wordsFor(p.room, p.kind) }
                Pictures(own.map { it.photo } + lib.map { Library.imagePath(it) }) { i ->
                    if (i < own.size) pickMine(own[i], p.room, p.kind) else pick(lib[i - own.size], p.room, p.kind)
                }
            }
            is DescPhase.Ladder -> {
                // Keep the chosen picture in view while they think.
                if (!ladderState!!.revealed) Centered {
                    Surface(shape = RoundedCornerShape(28.dp), color = Color.White, border = paperEdge()) {
                        AssetImage(p.pic, Modifier.size(180.dp), 540)
                    }
                }
                LadderView(ladderState!!, profile.prefs.speakHints, p.pic)
            }
            is DescPhase.Saved -> Saved(p.word, p.found)
        }
    }
}

/** Three-column grid of pictures with no labels, so the word stays hidden. */
@Composable
private fun Pictures(pics: List<String?>, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        pics.chunked(3).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { c, w ->
                    Surface(
                        onClick = { onPick(r * 3 + c) }, shape = RoundedCornerShape(20.dp), color = Color.White, border = paperEdge(),
                        modifier = Modifier.weight(1f).aspectRatio(1f).semantics { contentDescription = "Picture ${r * 3 + c + 1}" },
                    ) {
                        AssetImage(w, Modifier.padding(4.dp).clip(RoundedCornerShape(16.dp)), 360)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Two-column picture tiles with labels (rooms and kinds). */
@Composable
private fun Tiles(items: List<String>, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { key ->
                    Surface(
                        onClick = { onPick(key) }, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = paperEdge(), modifier = Modifier.weight(1f),
                    ) {
                        Column {
                            AssetImage(tile(key), Modifier.fillMaxWidth().aspectRatio(1.15f).background(Color.White), 480)
                            Text((KIND_LABEL[key] ?: key).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp))
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
