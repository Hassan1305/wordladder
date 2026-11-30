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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.wordladder.Fb
import app.wordladder.ai.Hybrid
import app.wordladder.ai.ModelState
import app.wordladder.data.IdentifyResult
import app.wordladder.data.LadderData
import app.wordladder.data.Moment
import app.wordladder.data.MomentSource
import app.wordladder.data.Source
import app.wordladder.data.Store
import app.wordladder.library.Library
import com.google.firebase.ai.InferenceMode
import kotlinx.coroutines.launch

private sealed interface StuckPhase {
    data object Camera : StuckPhase
    data object Thinking : StuckPhase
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
    var camGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val askCam = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { camGranted = it }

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
            // Straight to hints for the best guess. Never list the words: that would give the answer away.
            // "television" and "tv" are the same word: drop repeats so "That's not it" always moves on.
            val (raw, _) = Hybrid.identifyObject(bmp, mode)
            val data = raw.copy(candidates = raw.candidates.distinctBy { Library.ladder(it.word)?.word ?: it.word.trim().lowercase() })
            startLadder(data, 0)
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
    fun onDeviceMode() = if (profile.prefs.cloudPhotoOptIn) InferenceMode.PREFER_ON_DEVICE else InferenceMode.ONLY_ON_DEVICE

    fun usePhoto(b: Bitmap) {
        photo = b
        when {
            Hybrid.onDeviceReady -> identify(onDeviceMode())
            profile.prefs.cloudPhotoOptIn -> identify(InferenceMode.ONLY_IN_CLOUD)
            else -> phase = StuckPhase.AskCloud("This phone can’t recognise photos by itself.")
        }
    }

    // "Get on-device mode": once the download finishes, read the same photo again on this phone.
    val model by rememberModelState()
    var waitingForModel by remember { mutableStateOf(false) }
    LaunchedEffect(model, waitingForModel) {
        if (waitingForModel && model == ModelState.Available && phase is StuckPhase.AskCloud && photo != null) {
            waitingForModel = false
            identify(onDeviceMode())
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
    val ladderState = (p as? StuckPhase.Ladder)?.let { rememberLadder(it.ladder, profile.prefs.cueOrder, profile.prefs.skipHints) }
    val openPicker = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val home = { app.screen = Screen.HOME }

    if (p == StuckPhase.Camera) {
        if (camGranted) CameraView(controller, onClose = home, onShoot = ::capture, onPick = openPicker,
            onDescribe = { app.screen = Screen.DESCRIBE })
        else ScreenFrame(onBack = home, actions = {
            BigButton("Allow the camera", { askCam.launch(Manifest.permission.CAMERA) }, Kind.PRIMARY, icon = Icons.Rounded.PhotoCamera)
            BigButton("Choose a photo instead", openPicker, icon = Icons.Rounded.PhotoLibrary)
        }) {
            Spacer(Modifier.height(32.dp))
            HeroIcon(Icons.Rounded.PhotoCamera)
            Text("Show me the thing", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth())
            Muted("WordLadder needs the camera to see it. It only looks when you press the button.", center = true,
                modifier = Modifier.fillMaxWidth())
        }
        return
    }

    ScreenFrame(
        onBack = home,
        trailing = {
            when (p) {
                is StuckPhase.Ladder -> SourceBadge(p.source, profile.prefs.showSourceBadge)
                else -> {}
            }
        },
        actions = {
            when (p) {
                is StuckPhase.Ladder -> LadderActions(ladderState!!, onDone = { level, found ->
                    // Their own photo becomes the practice picture. It stays on this phone.
                    photo?.let { scope.launch { Library.savePhoto(p.ladder.word, it) } }
                    // Not awaited for the server: saved to the local cache at once, synced when online.
                    scope.launch {
                        Store.logMoment(profile.circleId, Moment(
                            word = p.ladder.word, visual = p.id.visual, cueLevelReached = level, found = found,
                            source = MomentSource.CAMERA, inferenceSource = p.source.key,
                        ))
                    }
                    phase = StuckPhase.Saved(p.ladder.word, found)
                }, onNotIt = {
                    // Quietly try the next guess, still without showing any word.
                    val next = p.idx + 1
                    if (next >= p.id.candidates.size) phase = StuckPhase.AskCloud("Let’s try another way.", cloudTried = true)
                    else startLadder(p.id, next)
                })
                is StuckPhase.AskCloud -> {
                    BigButton("Describe it", { app.screen = Screen.DESCRIBE }, Kind.PRIMARY, icon = Icons.Rounded.Extension)
                    if (Fb.rc.bool("cloud_photo_fallback") && !p.cloudTried && photo != null) {
                        BigButton("Ask the cloud", { identify(InferenceMode.ONLY_IN_CLOUD) }, icon = Icons.Rounded.Cloud,
                            note = "This photo will be sent to Google to name it")
                    }
                    if (photo != null && ModelState.offerOnScan(model)) when (model) {
                        is ModelState.Downloading -> {}
                        is ModelState.Failed -> BigButton("Try the download again", {
                            waitingForModel = true; Hybrid.startDownload()
                        }, icon = Icons.Rounded.Download, note = "Then this photo is read on this phone")
                        else -> BigButton("Get on-device mode", {
                            waitingForModel = true; Hybrid.startDownload()
                        }, icon = Icons.Rounded.PhoneAndroid, note = "One-time download, best on Wi-Fi")
                    }
                    BigButton("Take another photo", { waitingForModel = false; phase = StuckPhase.Camera }, Kind.QUIET,
                        icon = Icons.Rounded.Refresh)
                }
                is StuckPhase.Saved -> {
                    BigButton("Another word", { phase = StuckPhase.Camera }, Kind.PRIMARY, icon = Icons.Rounded.PhotoCamera)
                    BigButton("Home", home, Kind.QUIET, icon = Icons.Rounded.Home)
                }
                else -> {}
            }
        },
    ) {
        when (p) {
            StuckPhase.Thinking -> {
                photo?.let { PhotoThumb(it, big = true) }
                Thinking("Looking…")
            }
            is StuckPhase.Ladder -> {
                photo?.let { PhotoThumb(it) }
                LadderView(ladderState!!, profile.prefs.speakHints)
            }
            is StuckPhase.AskCloud -> {
                photo?.let { PhotoThumb(it) }
                Prompt(p.reason)
                Muted("You can describe it with a few taps instead.")
                if (photo != null) when (val m = model) {
                    is ModelState.Downloading -> {
                        ModelProgress(m)
                        if (waitingForModel) Muted("When it’s ready, I’ll read this photo on this phone.")
                    }
                    is ModelState.Failed -> Muted(m.message)
                    else -> {}
                }
            }
            is StuckPhase.Saved -> Saved(p.word, p.found)
            StuckPhase.Camera -> {}
        }
    }
}

/** The photo the person took, so they can see what's being named. */
@Composable
private fun PhotoThumb(b: Bitmap, big: Boolean = false) {
    val img = remember(b) { b.asImageBitmap() }
    Image(img, "Your photo", Modifier.fillMaxWidth().aspectRatio(if (big) 1f else 2.2f).clip(RoundedCornerShape(24.dp)),
        contentScale = ContentScale.Crop)
}

/** Full-screen viewfinder: corner brackets, one big shutter, gallery and Describe either side. */
@Composable
private fun CameraView(
    controller: LifecycleCameraController,
    onClose: () -> Unit, onShoot: () -> Unit, onPick: () -> Unit, onDescribe: () -> Unit,
) {
    // Light status bar icons over the dark viewfinder.
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(Unit) {
        val win = (view.context as android.app.Activity).window
        val c = androidx.core.view.WindowCompat.getInsetsController(win, view)
        val prev = c.isAppearanceLightStatusBars
        c.isAppearanceLightStatusBars = false
        onDispose { c.isAppearanceLightStatusBars = prev }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { PreviewView(it).apply { this.controller = controller; scaleType = PreviewView.ScaleType.FILL_CENTER } },
            modifier = Modifier.fillMaxSize(),
        )
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Rounded.Close, "Close", onClose, container = Color.Black.copy(alpha = 0.45f), content = Color.White)
                Spacer(Modifier.weight(1f))
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f), contentColor = Color.White) {
                    Text("Point at the thing", style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp))
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(52.dp))
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Brackets(Modifier.widthIn(max = 420.dp).fillMaxWidth(0.78f).aspectRatio(1f))
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                CamSide(Icons.Rounded.PhotoLibrary, "Photos", onPick)
                Box(
                    Modifier.size(92.dp).clip(CircleShape).border(5.dp, Color.White, CircleShape).padding(9.dp).clip(CircleShape)
                        .background(Color.White).clickable(onClick = onShoot).semantics { contentDescription = "What is this?" },
                )
                CamSide(Icons.Rounded.Extension, "Describe", onDescribe)
            }
        }
    }
}

@Composable
private fun CamSide(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(80.dp)) {
        RoundIcon(icon, label, onClick, size = 60.dp, container = Color.White.copy(alpha = 0.2f), content = Color.White)
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White)
    }
}

@Composable
private fun Brackets(modifier: Modifier) {
    Canvas(modifier) {
        val l = size.minDimension * 0.16f
        val w = 5.dp.toPx()
        val c = Color.White
        val (W, H) = size.width to size.height
        listOf(
            Offset(0f, 0f) to Pair(Offset(l, 0f), Offset(0f, l)),
            Offset(W, 0f) to Pair(Offset(W - l, 0f), Offset(W, l)),
            Offset(0f, H) to Pair(Offset(l, H), Offset(0f, H - l)),
            Offset(W, H) to Pair(Offset(W - l, H), Offset(W, H - l)),
        ).forEach { (corner, ends) ->
            drawLine(c, corner, ends.first, w, StrokeCap.Round)
            drawLine(c, corner, ends.second, w, StrokeCap.Round)
        }
    }
}
