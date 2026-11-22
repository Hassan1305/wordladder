@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package app.wordladder.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.wordladder.Fb
import app.wordladder.ai.Hybrid
import app.wordladder.data.IdentifyResult
import app.wordladder.data.LadderData
import app.wordladder.data.Moment
import app.wordladder.data.MomentSource
import app.wordladder.data.Source
import app.wordladder.data.Store
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.launch

private sealed interface StuckPhase {
    data object Camera : StuckPhase
    data object Thinking : StuckPhase
    data class Choose(val id: IdentifyResult, val source: Source) : StuckPhase
    data class Ladder(val ladder: LadderData, val source: Source, val id: IdentifyResult, val idx: Int) : StuckPhase
    data class AskCloud(val reason: String, val cloudTried: Boolean = false) : StuckPhase
    data class Saved(val word: String, val found: Boolean) : StuckPhase
}

/**
 * Point the camera at the thing, get a hint ladder. The photo is processed on the
 * phone and never saved or uploaded unless the person explicitly asks the cloud.
 */
@Composable
fun StuckScreen() {
    val app = LocalApp.current
    val profile = app.profile ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf<StuckPhase>(StuckPhase.Camera) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var misses by remember { mutableIntStateOf(0) }
    var camGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val askCam = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { camGranted = it }
    LaunchedEffect(Unit) { if (!camGranted) askCam.launch(Manifest.permission.CAMERA) }

    val lifecycle = LocalLifecycleOwner.current
    val controller = remember {
        LifecycleCameraController(ctx).apply { setEnabledUseCases(LifecycleCameraController.IMAGE_CAPTURE) }
    }
    DisposableEffect(camGranted) {
        if (camGranted) controller.bindToLifecycle(lifecycle)
        onDispose { controller.unbind() }
    }

    fun startLadder(id: IdentifyResult, idx: Int) = scope.launch {
        phase = StuckPhase.Thinking
        val (ladder, source) = Hybrid.buildLadder(id.candidates[idx].word)
        phase = StuckPhase.Ladder(ladder, source, id, idx)
    }

    fun identify(mode: InferenceMode) = scope.launch {
        val bmp = photo ?: return@launch
        phase = StuckPhase.Thinking
        try {
            val (data, source) = Hybrid.identifyObject(bmp, mode)
            val top = data.candidates[0]
            val second = data.candidates.getOrNull(1)
            if (top.confidence >= Fb.rc.num("confidence_threshold") && (second == null || top.confidence - second.confidence > 0.2)) {
                startLadder(data, 0)
            } else {
                phase = StuckPhase.Choose(data, source)
            }
        } catch (e: Exception) {
            android.util.Log.w("Stuck", "identify", e)
            val cloud = mode == InferenceMode.ONLY_IN_CLOUD
            phase = StuckPhase.AskCloud(
                reason = when {
                    cloud && ctx.isOnline() -> "The cloud couldn’t read that photo either."
                    cloud -> "You’re offline, so the cloud can’t help right now."
                    else -> "I couldn’t read that photo on this phone."
                },
                cloudTried = cloud,
            )
        }
    }

    // The photo stays on the phone unless the person opted in to cloud fallback.
    fun usePhoto(b: Bitmap) {
        photo = b
        misses = 0
        when {
            Hybrid.onDeviceReady -> identify(
                if (profile.prefs.cloudPhotoOptIn) InferenceMode.PREFER_ON_DEVICE else InferenceMode.ONLY_ON_DEVICE,
            )
            profile.prefs.cloudPhotoOptIn -> identify(InferenceMode.ONLY_IN_CLOUD)
            else -> phase = StuckPhase.AskCloud("This phone can’t recognise photos by itself.")
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) ctx.decodeUri(uri)?.let(::usePhoto)
    }

    fun capture() {
        controller.takePicture(ContextCompat.getMainExecutor(ctx), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val b = image.toBitmap().shrink(768, image.imageInfo.rotationDegrees)
                image.close()
                usePhoto(b)
            }
            override fun onError(exception: ImageCaptureException) {
                phase = StuckPhase.AskCloud("The camera didn’t take that picture. Please try again.", cloudTried = true)
            }
        })
    }

    val p = phase
    val ladderState = (p as? StuckPhase.Ladder)?.let { rememberLadder(it.ladder, profile.prefs.cueOrder) }

    ScreenFrame(
        onBack = { app.screen = Screen.HOME },
        trailing = {
            when (p) {
                is StuckPhase.Ladder -> SourceBadge(p.source, profile.prefs.showSourceBadge)
                is StuckPhase.Choose -> SourceBadge(p.source, profile.prefs.showSourceBadge)
                else -> {}
            }
        },
        actions = {
            when (p) {
                StuckPhase.Camera -> {
                    if (camGranted) BigButton("What is this?", ::capture, Kind.PRIMARY, emoji = "📷")
                    BigButton("Pick a photo", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        if (camGranted) Kind.NORMAL else Kind.PRIMARY, emoji = "🖼️")
                }
                is StuckPhase.Choose -> BigButton("Describe it instead", { app.screen = Screen.DESCRIBE }, Kind.QUIET, emoji = "🧩")
                is StuckPhase.Ladder -> LadderActions(ladderState!!, onDone = { level, found ->
                    // Not awaited for the server: saved to the local cache at once, synced when online.
                    scope.launch {
                        Store.logMoment(profile.circleId, Moment(
                            word = p.ladder.word, visual = p.id.visual, cueLevelReached = level, found = found,
                            source = MomentSource.CAMERA, inferenceSource = p.source.key,
                        ))
                    }
                    phase = StuckPhase.Saved(p.ladder.word, found)
                }, onNotIt = {
                    misses++
                    val next = p.idx + 1
                    if (misses >= 2 || next >= p.id.candidates.size) phase = StuckPhase.AskCloud("Let’s try another way.")
                    else startLadder(p.id, next)
                })
                is StuckPhase.AskCloud -> {
                    BigButton("Describe it", { app.screen = Screen.DESCRIBE }, Kind.PRIMARY, emoji = "🧩")
                    if (Fb.rc.bool("cloud_photo_fallback") && !p.cloudTried && photo != null) {
                        BigButton("Ask the cloud", { identify(InferenceMode.ONLY_IN_CLOUD) }, emoji = "☁️",
                            note = "This photo will be sent to Google to identify it.")
                    }
                    BigButton("Try again", { phase = StuckPhase.Camera }, Kind.QUIET, emoji = "📷")
                }
                is StuckPhase.Saved -> {
                    BigButton("Another word", { phase = StuckPhase.Camera }, Kind.PRIMARY, emoji = "📷")
                    BigButton("Home", { app.screen = Screen.HOME }, emoji = "🏠")
                }
                StuckPhase.Thinking -> {}
            }
        },
    ) {
        when (p) {
            StuckPhase.Camera ->
                if (camGranted) {
                    AndroidView(
                        factory = { PreviewView(it).apply { this.controller = controller; scaleType = PreviewView.ScaleType.FILL_CENTER } },
                        modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(RoundedCornerShape(24.dp)),
                    )
                } else {
                    Prompt("The camera isn’t allowed. Pick a photo of the thing instead.", muted = true)
                }
            StuckPhase.Thinking -> Thinking()
            is StuckPhase.Choose -> {
                Prompt("Is it one of these?")
                p.id.candidates.forEachIndexed { i, c ->
                    Card(Modifier.fillMaxWidth(), onClick = { startLadder(p.id, i) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WordPic(c.word, fallbackEmoji = "🔹")
                            Spacer(Modifier.width(16.dp))
                            Text(c.word.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
            is StuckPhase.Ladder -> LadderView(ladderState!!, profile.prefs.speakHints)
            is StuckPhase.AskCloud -> Prompt(p.reason)
            is StuckPhase.Saved -> Saved(p.word, p.found)
        }
    }
}

@Composable
fun Saved(word: String, found: Boolean) {
    Text(word, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 40.dp))
    Text(if (found) "You found it. 🎉" else "Saved for tonight’s practice.", style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}
