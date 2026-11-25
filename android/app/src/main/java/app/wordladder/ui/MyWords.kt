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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.wordladder.data.MyItem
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
    var removing by remember { mutableStateOf<MyItem?>(null) }
    DisposableEffect(profile.circleId) {
        val reg = Store.subscribeItems(profile.circleId) { items = it }
        onDispose { reg.remove() }
    }
    val cs = MaterialTheme.colorScheme

    if (adding) {
        AddItem(onDone = { adding = false })
        return
    }

    ScreenFrame(
        onBack = { app.screen = Screen.HOME }, title = "My words",
        actions = { BigButton("Add a photo", { adding = true }, Kind.PRIMARY, icon = Icons.Rounded.AddAPhoto) },
    ) {
        Muted(
            if (profile.actsAsSurvivor) "Photos of your own people and things, with their names. They show up in Describe it and in practice."
            else "Add photos of their people and things, with names. They show up on their phone in Describe it and in practice.",
        )
        val list = items
        when {
            list == null -> Thinking("Loading…")
            list.isEmpty() -> {
                Spacer(Modifier.height(16.dp))
                Centered { IconTile(Icons.Rounded.AddAPhoto, cs.primaryContainer, cs.primary, 112.dp) }
                Text("No photos yet", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Muted("Try a family member, a pet, or the kettle in the kitchen.", center = true, modifier = Modifier.fillMaxWidth())
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                list.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { item ->
                            Card(Modifier.weight(1f), onClick = { removing = item }, padding = 8.dp) {
                                AssetImage(item.photo, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)), 480)
                                Text(item.name, style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(start = 6.dp, top = 8.dp))
                                Muted(MyWords.KIND_LABEL[item.kind] ?: item.kind, Modifier.padding(start = 6.dp, bottom = 4.dp))
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    removing?.let { item ->
        AlertDialog(
            onDismissRequest = { removing = null },
            text = { Text("Remove “${item.name}” from My words? It goes for everyone in the family group.", style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton({ Store.deleteItem(profile.circleId, item.id); removing = null }) { Text("Remove") } },
            dismissButton = { TextButton({ removing = null }) { Text("Keep it") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddItem(onDone: () -> Unit) {
    val app = LocalApp.current
    val profile = app.profile ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf<String?>(null) }
    var room by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }

    fun load(uri: Uri?) {
        if (uri == null) return
        scope.launch { photo = withContext(Dispatchers.IO) { ctx.decodeUri(uri, 1024) } }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { load(it) }
    val shotUri = remember {
        val f = File(ctx.cacheDir, "shots/new.jpg").apply { parentFile?.mkdirs() }
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) load(shotUri) }

    androidx.activity.compose.BackHandler(onBack = onDone)
    val leaks = MyWords.hintLeaks(name, hint)
    val ready = photo != null && name.isNotBlank() && kind != null && !leaks

    ScreenFrame(
        onBack = onDone, title = "Add a photo",
        actions = {
            BigButton("Save", {
                val bmp = photo ?: return@BigButton
                val k = kind ?: return@BigButton
                scope.launch {
                    val url = withContext(Dispatchers.Default) { bmp.toJpegDataUrl() }
                    Store.addItem(profile.circleId, profile, name, k, if (MyWords.hasRoom(k)) room else "", hint, url)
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
        } else {
            Surface(shape = RoundedCornerShape(24.dp), color = cs.surface, border = BorderStroke(2.dp, cs.outline),
                modifier = Modifier.fillMaxWidth().aspectRatio(1.6f)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    IconTile(Icons.Rounded.AddAPhoto, cs.primaryContainer, cs.primary, 88.dp)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton(if (b == null) "Camera" else "Retake", { take.launch(shotUri) },
                icon = Icons.Rounded.PhotoCamera, modifier = Modifier.weight(1f))
            BigButton("Choose", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                icon = Icons.Rounded.PhotoLibrary, modifier = Modifier.weight(1f))
        }

        // Name
        Eyebrow("Name", Modifier.padding(top = 8.dp))
        OutlinedTextField(
            name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("For example: Sarah, or kettle") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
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

        // Hint
        Eyebrow("First hint (optional)", Modifier.padding(top = 8.dp))
        OutlinedTextField(
            hint, { hint = it.take(120) }, Modifier.fillMaxWidth(),
            placeholder = { Text(if (kind == "person") "For example: She is your wife." else "For example: You boil water in it.") },
            isError = leaks,
            supportingText = {
                if (leaks) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, null, Modifier.padding(end = 6.dp))
                    Text("This gives the name away. Describe it without saying “${name.trim()}”.")
                } else Text("Leave the name out. The app adds the first sound itself.")
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )

        // Privacy
        Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerHigh) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, null, tint = cs.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Text("This photo and name are shared with your family group on WordLadder, and no one else.",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}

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
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = cs.primaryContainer),
                shape = RoundedCornerShape(14.dp),
            )
        }
    }
}
