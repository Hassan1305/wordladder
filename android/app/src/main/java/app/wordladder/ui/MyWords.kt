@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package app.wordladder.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.wordladder.ai.Hybrid
import app.wordladder.data.HintPick
import app.wordladder.data.MyItem
import app.wordladder.data.Sourced
import app.wordladder.data.Source
import com.google.firebase.ai.InferenceMode
import app.wordladder.data.MyWords
import app.wordladder.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * "My words": the family's own photos with names (their kettle, "Sarah"). They appear
 * first in Describe it and become practice cards. Shared with the family group only.
 */
@Composable
fun MyWordsScreen() {
    val app = LocalApp.current
    val profile = app.profile ?: return
    var items by remember { mutableStateOf<List<MyItem>?>(null) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MyItem?>(null) }
    DisposableEffect(profile.circleId) {
        val reg = Store.subscribeItems(profile.circleId) { items = it }
        onDispose { reg.remove() }
    }
    val cs = MaterialTheme.colorScheme

    if (adding) {
        ItemEditor(null, onDone = { adding = false })
        return
    }
    editing?.let { item ->
        ItemEditor(item, onDone = { editing = null })
        return
    }

    ScreenFrame(
        onBack = { app.screen = Screen.HOME }, title = "My words",
        actions = { BigButton("Add a photo", { adding = true }, Kind.PRIMARY, icon = Icons.Rounded.AddAPhoto) },
    ) {
        Muted(
            if (profile.actsAsSurvivor) "Photos of your own people and things, with their names. They show up in Describe it and in practice. Tap one to change it."
            else "Add photos of their people and things, with names. They show up on their phone in Describe it and in practice. Tap one to change it.",
        )
        val list = items
        when {
            list == null -> Thinking("Loading…")
            list.isEmpty() -> {
                EmptyState("kettle", "No photos yet", "Try a family member, a pet, or the kettle in the kitchen.")
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                list.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { item ->
                            Card(Modifier.weight(1f), onClick = { editing = item }, padding = 0.dp) {
                                AssetImage(item.photo, Modifier.fillMaxWidth().aspectRatio(1f), 480)
                                Text(item.name, style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp))
                                Muted(MyWords.KIND_LABEL[item.kind] ?: item.kind, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp))
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Adds a new item ([item] null) or edits one: same fields, same hint list, same checks. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemEditor(item: MyItem?, onDone: () -> Unit) {
    val app = LocalApp.current
    val profile = app.profile ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    // Editing keeps the saved photo as it is unless they take or choose a new one.
    var photoChanged by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(item?.name ?: "") }
    var kind by remember { mutableStateOf(item?.kind?.takeIf { it in MyWords.KINDS }) }
    var room by remember { mutableStateOf(item?.room ?: "") }
    // Any number of hints (up to 20), each with a stable key so rows keep their focus and text.
    val startHints = item?.hints.orEmpty()
    var rows by remember {
        mutableStateOf(startHints.mapIndexed { i, h -> HintRow(i, h) }.ifEmpty { listOf(HintRow(0), HintRow(1)) })
    }
    var nextKey by remember { mutableIntStateOf(maxOf(2, startHints.size)) }
    var focusKey by remember { mutableStateOf<Int?>(null) }
    var hintSource by remember { mutableStateOf(item?.hintSource ?: "family") }
    var confirmRemove by remember { mutableStateOf(false) }
    LaunchedEffect(item?.id) {
        val saved = item?.photo ?: return@LaunchedEffect
        if (photo == null) photo = withContext(Dispatchers.Default) { decodeDataUrl(saved) }
    }
    var suggesting by remember { mutableStateOf(false) }
    var suggestError by remember { mutableStateOf<String?>(null) }
    var suggested by remember { mutableStateOf<Source?>(null) }

    fun load(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            val b = withContext(Dispatchers.IO) { ctx.decodeUri(uri, 1024) } ?: return@launch
            photo = b; photoChanged = true
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { load(it) }
    val shotUri = remember {
        val f = File(ctx.cacheDir, "shots/new.jpg").apply { parentFile?.mkdirs() }
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) load(shotUri) }
    var camDenied by remember { mutableStateOf(false) }
    // The app declares CAMERA, so Android refuses the camera app until it is granted: ask first.
    val askCam = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        camDenied = !granted
        if (granted) runCatching { take.launch(shotUri) }
    }
    fun openCamera() {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) runCatching { take.launch(shotUri) }.onFailure { camDenied = true }
        else askCam.launch(android.Manifest.permission.CAMERA)
    }

    androidx.activity.compose.BackHandler(onBack = onDone)
    // Saving needs no hint: the first sound is always there. A hint that gives the name away blocks saving.
    val anyLeak = rows.any { MyWords.hintLeaks(name, it.text) }
    val hasPhoto = photo != null || !item?.photo.isNullOrEmpty()
    val ready = hasPhoto && name.isNotBlank() && kind != null && !anyLeak && !suggesting
    val filled = rows.filter { it.text.isNotBlank() }

    // Hybrid AI: with a photo, on this phone when it can; the photo goes to the cloud only if
    // they allowed that. Without the photo (things only), just the name and kind are sent.
    val cloudOk = profile.prefs.cloudPhotoOptIn
    val plan: Pair<InferenceMode, Boolean>? = when {
        photo != null && Hybrid.onDeviceReady -> (if (cloudOk) InferenceMode.PREFER_ON_DEVICE else InferenceMode.ONLY_ON_DEVICE) to true
        photo != null && cloudOk -> InferenceMode.ONLY_IN_CLOUD to true
        kind != null && kind != "person" -> Hybrid.textMode() to false
        else -> null
    }
    val planNote = when {
        kind == null -> "Gemini drafts hints from the photo and name. You check them before saving."
        plan == null -> "For people, the AI needs to see the photo. Allow the cloud to help with photos in Settings, or write the hints yourself."
        plan.second && plan.first == InferenceMode.ONLY_IN_CLOUD -> "Gemini looks at the photo in the cloud. It is sent to Google only for this."
        plan.second -> "Gemini Nano looks at the photo on this phone. It stays here."
        plan.first == InferenceMode.ONLY_IN_CLOUD -> "Gemini writes them from the name in the cloud. The photo is not sent."
        else -> "Gemini Nano writes them on this phone."
    }

    fun suggest() {
        val k = kind ?: return
        val (mode, withPhoto) = plan ?: return
        suggesting = true; suggestError = null
        scope.launch {
            // Runs on its own so a model that stops answering can't hold the screen: after
            // SUGGEST_TIMEOUT_MS the wait ends with a friendly message and the work is cancelled.
            // Its own job, so a failure here can't cancel the rest of the screen.
            val work = scope.async(SupervisorJob()) {
                val small = if (withPhoto) photo?.shrink(512) else null
                val rm = if (MyWords.hasRoom(k)) room else ""
                val have = filled.map { it.text.trim() }
                if (have.isEmpty()) Hybrid.suggestItemHints(name, k, rm, small, mode)
                    .let { s -> Sourced(listOf(s.data.hint1, s.data.hint2), s.source) }
                else Hybrid.suggestMoreHints(name, k, rm, small, mode, have)
            }
            try {
                val (fresh, src) = withTimeout(SUGGEST_TIMEOUT_MS) { work.await() }
                // Added after what is there; the family edits before saving.
                val keep = filled
                val added = HintPick.clean(fresh).filter { !MyWords.hintLeaks(name, it) }
                    .take(HintPick.MAX_HINTS - keep.size).map { HintRow(nextKey++, it) }
                if (added.isNotEmpty()) { rows = keep + added; hintSource = src.key; suggested = src }
                if (added.isEmpty()) suggestError = "The AI couldn’t write hints this time. Try again, or write them yourself."
            } catch (e: Exception) {
                android.util.Log.w("MyWords", "suggest", e)
                suggestError = if (e is TimeoutCancellationException || ctx.isOnline() || mode == InferenceMode.ONLY_ON_DEVICE)
                    "The AI couldn’t write hints this time. Try again, or write them yourself."
                else "You’re offline, so the AI can’t help right now. You can write the hints yourself."
            } finally {
                work.cancel()
                suggesting = false
            }
        }
    }

    ScreenFrame(
        onBack = onDone, title = if (item == null) "Add a photo" else "Change “${item.name}”",
        actions = {
            BigButton(if (item == null) "Save" else "Save changes", {
                val k = kind ?: return@BigButton
                val bmp = photo
                val kept = item?.photo?.takeIf { !photoChanged && it.isNotEmpty() }
                if (kept == null && bmp == null) return@BigButton
                scope.launch {
                    val url = kept ?: withContext(Dispatchers.Default) { bmp!!.toJpegDataUrl() }
                    val rm = if (MyWords.hasRoom(k)) room else ""
                    val hs = filled.map { it.text }
                    if (item == null) Store.addItem(profile.circleId, profile, name, k, rm, hs, url, hintSource)
                    else Store.updateItem(profile.circleId, profile, item, name, k, rm, hs, url, hintSource)
                    onDone()
                }
            }, Kind.PRIMARY, icon = Icons.Rounded.Check, enabled = ready)
        },
    ) {
        // Photo
        val b = photo
        if (b != null) {
            val img = remember(b) { b.asImageBitmap() }
            Image(img, "The photo", Modifier.fillMaxWidth().aspectRatio(1.3f).clip(RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop)
        } else if (!item?.photo.isNullOrEmpty()) {
            AssetImage(item!!.photo, Modifier.fillMaxWidth().aspectRatio(1.3f).clip(RoundedCornerShape(24.dp)), 1024)
        } else {
            Surface(shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerLow, border = paperEdge(),
                modifier = Modifier.fillMaxWidth().aspectRatio(1.6f)) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.AddAPhoto, null, Modifier.size(48.dp), tint = cs.primary)
                    Spacer(Modifier.height(10.dp))
                    Muted("No photo yet")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton(if (!hasPhoto) "Camera" else "Retake", ::openCamera,
                icon = Icons.Rounded.PhotoCamera, modifier = Modifier.weight(1f))
            BigButton("Choose", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                icon = Icons.Rounded.PhotoLibrary, modifier = Modifier.weight(1f))
        }

        if (camDenied) Muted("The camera isn’t allowed. Choose a photo from the gallery instead.")

        // Name
        Eyebrow("Name", Modifier.padding(top = 8.dp))
        OutlinedTextField(
            name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("For example: Sarah, or kettle") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            textStyle = MaterialTheme.typography.titleLarge,
        )

        // Kind
        Eyebrow("What is it?", Modifier.padding(top = 8.dp))
        Chips(MyWords.KINDS, kind, { MyWords.KIND_LABEL[it] ?: it }) { kind = it }

        // Room
        if (kind != null && MyWords.hasRoom(kind!!)) {
            Eyebrow("Where is it? (optional)", Modifier.padding(top = 8.dp))
            Chips(MyWords.ROOMS, room.ifEmpty { null }, { it.replaceFirstChar { c -> c.uppercase() } }) { room = if (room == it) "" else it }
        }

        // Hints: the AI drafts, the family edits.
        Eyebrow("Hints", Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth(), color = cs.secondaryContainer, padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(28.dp), tint = cs.onSecondaryContainer)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Let AI suggest hints", style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer)
                    Text(planNote, style = MaterialTheme.typography.bodySmall, color = cs.onSecondaryContainer)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (suggesting) SuggestThinking()
            else BigButton(if (filled.isEmpty()) "Suggest hints" else "Suggest 3 more", ::suggest, icon = Icons.Rounded.AutoAwesome,
                enabled = plan != null && name.isNotBlank() && kind != null && filled.size < HintPick.MAX_HINTS)
            if (name.isBlank() || kind == null) Muted("Add the name and what it is first.", Modifier.padding(top = 6.dp))
            suggestError?.let { Muted(it, Modifier.padding(top = 6.dp)) }
            suggested?.let {
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    SourceBadge(it, true)
                    Spacer(Modifier.width(10.dp))
                    Text("Drafted by AI. Change anything that isn’t right.", style = MaterialTheme.typography.bodySmall,
                        color = cs.onSecondaryContainer, modifier = Modifier.weight(1f))
                }
            }
        }
        Muted("Leave the name out. The app adds the first sound itself. Each time, two of these are used, the ones seen longest ago.")
        rows.forEachIndexed { n, row ->
            HintField(
                n + 1, row, MyWords.hintLeaks(name, row.text), name, focusKey == row.key, isLast = n == rows.lastIndex,
                example = if (n == 0) { if (kind == "person") "For example: She is your wife." else "For example: You boil water in it." }
                else if (n == 1) { if (kind == "person") "For example: She has curly grey hair." else "For example: It is silver with a black handle." } else "",
                onFocused = { focusKey = null },
                onRemove = { rows = rows.filter { it.key != row.key } },
                onMove = if (rows.size > 1) { delta -> rows = HintPick.move(rows, rows.indexOfFirst { it.key == row.key }, delta) } else null,
            ) { t -> rows = rows.map { if (it.key == row.key) it.copy(text = t) else it } }
        }
        BigButton("Add a hint", {
            val r = HintRow(nextKey++); rows = rows + r; focusKey = r.key
        }, icon = Icons.Rounded.Add, enabled = rows.size < HintPick.MAX_HINTS,
            note = if (rows.size >= HintPick.MAX_HINTS) "That’s the most hints for one item." else null)

        // Privacy
        Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerHigh) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, null, tint = cs.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Text("This photo and name are shared with your family group on WordLadder, and no one else.",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }

        if (item != null) {
            Spacer(Modifier.height(8.dp))
            BigButton("Remove from My words", { confirmRemove = true }, Kind.QUIET, icon = Icons.Rounded.DeleteOutline)
        }
    }

    if (confirmRemove && item != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            text = { Text("Remove “${item.name}” from My words? It goes for everyone in the family group.", style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton({ Store.deleteItem(profile.circleId, item.id); confirmRemove = false; onDone() }) { Text("Remove") } },
            dismissButton = { TextButton({ confirmRemove = false }) { Text("Keep it") } },
        )
    }
}

private const val SUGGEST_TIMEOUT_MS = 25_000L

/** Inline and calm: the card stays put while the AI writes, and TalkBack hears it once. */
@Composable
private fun SuggestThinking() {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp, color = cs.onSecondaryContainer)
        Spacer(Modifier.width(14.dp))
        Text("Thinking… writing hints", style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer)
    }
}

/** A saved photo ("data:image/jpeg;base64,…") back into a bitmap, or null if it can't be read. */
private fun decodeDataUrl(url: String): Bitmap? = runCatching {
    val bytes = android.util.Base64.decode(url.substringAfter("base64,", ""), android.util.Base64.DEFAULT)
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<String>, selected: String?, label: (String) -> String, onPick: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(
                selected = o == selected, onClick = { onPick(o) },
                label = { Text(label(o), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 10.dp)) },
                leadingIcon = if (o == selected) { { Icon(Icons.Rounded.Check, null) } } else null,
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary,
                    selectedLeadingIconColor = cs.onPrimary, containerColor = cs.surfaceContainerLow),
                shape = RoundedCornerShape(14.dp),
            )
        }
    }
}

/** One hint in the editor. [key] stays the same while it is edited or others are removed. */
private data class HintRow(val key: Int, val text: String = "")

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HintField(
    number: Int, row: HintRow, leaks: Boolean, name: String, wantFocus: Boolean, isLast: Boolean, example: String,
    onFocused: () -> Unit, onRemove: () -> Unit, onMove: ((Int) -> Unit)?, onChange: (String) -> Unit,
) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val visible = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    // A new row gets the cursor, and the keyboard never hides the row being typed in.
    LaunchedEffect(wantFocus) { if (wantFocus) { focus.requestFocus(); onFocused() } }
    var focused by remember { mutableStateOf(false) }
    // Keep the whole row (and its warning) above the keyboard and the Save bar while it grows.
    LaunchedEffect(focused, leaks, row.text.length / 24) {
        if (focused) { kotlinx.coroutines.delay(if (row.text.isEmpty()) 300 else 120); visible.bringIntoView() }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
    OutlinedTextField(
        row.text, { onChange(it.replace('\n', ' ').take(HintPick.MAX_LEN)) },
        Modifier.weight(1f).focusRequester(focus).bringIntoViewRequester(visible)
            .onFocusChanged { focused = it.isFocused },
        label = { Text("Hint $number") },
        placeholder = if (example.isNotEmpty()) { { Text(example) } } else null,
        isError = leaks,
        trailingIcon = {
            IconButton(onRemove, Modifier.size(48.dp)) { Icon(Icons.Rounded.Close, "Remove hint $number") }
        },
        supportingText = if (leaks) { {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Warning, null, Modifier.padding(end = 6.dp))
                Text("This gives the name away. Describe it without saying “${name.trim()}”.")
            }
        } } else null,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences,
            imeAction = if (isLast) ImeAction.Done else ImeAction.Next),
    )
    // Move up / down so the best hint can go first. Kept at the edges (disabled) so rows don't jump.
    if (onMove != null) {
        Column(Modifier.padding(start = 4.dp)) {
            IconButton({ onMove(-1) }, Modifier.size(48.dp), enabled = number > 1) {
                Icon(Icons.Rounded.KeyboardArrowUp, "Move hint $number up")
            }
            IconButton({ onMove(1) }, Modifier.size(48.dp), enabled = !isLast) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Move hint $number down")
            }
        }
    }
    }
}
