package app.wordladder.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wordladder.ai.Hybrid
import app.wordladder.ai.ModelState
import app.wordladder.audio.Speech
import app.wordladder.data.Demo
import app.wordladder.data.Prefs
import app.wordladder.data.Profile
import app.wordladder.data.Store
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Step { WELCOME, WHO, HOW, VOICE, PHOTOS, CAMERA, JOIN, BUSY, DONE }

/** Survivor path, for the progress bar. */
private val PATH = listOf(Step.WHO, Step.HOW, Step.VOICE, Step.PHOTOS, Step.CAMERA)

/**
 * First run, one question per screen. Pseudonyms only ("Dad", "Sam"):
 * no real names, emails or other personal data are asked for.
 */
@Composable
fun OnboardScreen(uid: String) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(Step.WELCOME) }
    var history by remember { mutableStateOf(listOf<Step>()) }
    var family by remember { mutableStateOf<Boolean?>(null) }
    var speak by remember { mutableStateOf(true) }
    var cloud by remember { mutableStateOf<Boolean?>(null) }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var busyText by remember { mutableStateOf("Setting up…") }
    var err by remember { mutableStateOf<String?>(null) }
    var made by remember { mutableStateOf<Profile?>(null) }
    val model by rememberModelState()
    var later by remember { mutableStateOf(false) }

    fun go(s: Step) { history = history + step; step = s; err = null }
    fun back() { Speech.stop(); history.lastOrNull()?.let { step = it; history = history.dropLast(1) }; err = null }

    fun run(label: String, then: Step?, block: suspend () -> Profile) = scope.launch {
        val from = step
        busyText = label
        step = Step.BUSY
        err = null
        try {
            val p = block()
            if (then == null) app.ready(p) else { made = p; history = emptyList(); step = then }
        } catch (e: Exception) {
            step = from
            err = if (e is Store.InviteNotFound) "That code wasn’t found. Please check it and try again."
            else "That didn’t work. Please check the connection and try again."
        }
    }

    fun finish() = run("Setting up…", Step.DONE) {
        Store.createCircle(uid, "Me", prefs = Prefs(speakHints = speak, cloudPhotoOptIn = cloud == true))
    }

    val askCam = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { finish() }

    androidx.activity.compose.BackHandler(enabled = history.isNotEmpty() && step != Step.BUSY) { back() }

    AnimatedContent(step, transitionSpec = {
        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + androidx.compose.animation.fadeOut())
    }, label = "onboard") { s ->
        val idx = PATH.indexOf(s)
        val progress = if (idx >= 0) (idx + 1f) / (PATH.size + 1f) else null
        val onBack: (() -> Unit)? = if (history.isNotEmpty()) ::back else null
        when (s) {
            Step.WELCOME -> Welcome(
                onStart = { go(Step.WHO) },
                onDemo = { run("Opening the demo…", null) { Demo.createAccount(uid) } },
                err = err,
            )

            Step.WHO -> ScreenFrame(onBack, progress = progress, actions = {
                BigButton("Continue", {
                    if (family == true) go(Step.JOIN) else go(Step.HOW)
                }, Kind.PRIMARY, enabled = family != null)
            }) {
                Question("Who will use WordLadder on this phone?")
                OptionCard("I have trouble finding words", { family = false }, "After a stroke or brain injury, for example",
                    selected = family == false, leading = { LeadIcon(Icons.Rounded.RecordVoiceOver) })
                OptionCard("I’m family or a friend", { family = true }, "Join someone’s circle with their code",
                    selected = family == true, leading = { LeadIcon(Icons.Rounded.Group) })
            }

            Step.HOW -> ScreenFrame(onBack, progress = progress, actions = {
                BigButton("Continue", { go(Step.VOICE) }, Kind.PRIMARY)
            }) {
                Question("When a word won’t come, you get one small hint at a time.")
                LadderDemo()
                Muted("You decide when you’ve got it. No timers, no scores.")
            }

            Step.VOICE -> ScreenFrame(onBack, progress = progress, actions = {
                BigButton("Continue", { Speech.stop(); go(Step.PHOTOS) }, Kind.PRIMARY)
            }) {
                Question("Should I read the hints out loud?")
                OptionCard("Yes, read them to me", { speak = true; Speech.speak("You boil water in it.") },
                    "You can always tap a hint to hear it", selected = speak,
                    leading = { LeadIcon(Icons.AutoMirrored.Rounded.VolumeUp) })
                OptionCard("No, I’ll read them", { speak = false; Speech.stop() }, selected = !speak,
                    leading = { LeadIcon(Icons.AutoMirrored.Rounded.VolumeOff) })
            }

            Step.PHOTOS -> ScreenFrame(onBack, progress = progress, actions = {
                BigButton("Continue", { go(Step.CAMERA) }, Kind.PRIMARY, enabled = cloud != null)
            }) {
                Question("Where should your photos go?")
                PhoneStatusCard(model, later, onLater = { later = true })
                OptionCard("Keep photos on this phone", { cloud = false }, "Describe the thing when the phone can’t tell",
                    selected = cloud == false, leading = { LeadIcon(Icons.Rounded.Lock) })
                OptionCard("Let the cloud help", { cloud = true }, "The photo is sent to Google only to name the thing",
                    selected = cloud == true, leading = { LeadIcon(Icons.Rounded.Cloud) })
                if (model != ModelState.Available && model != ModelState.Unavailable) {
                    Muted("“Keep photos on this phone” works fully once the model is ready.")
                }
                Muted("You can change this any time in Settings.")
            }

            Step.CAMERA -> ScreenFrame(onBack, progress = progress, actions = {
                BigButton("Allow the camera", { askCam.launch(Manifest.permission.CAMERA) }, Kind.PRIMARY, icon = Icons.Rounded.PhotoCamera)
                BigButton("Not now", { finish() }, Kind.QUIET)
            }) {
                Spacer(Modifier.height(24.dp))
                HeroIcon(Icons.Rounded.PhotoCamera)
                Text("Point the camera at the thing you can’t name.", style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Muted("WordLadder only looks when you press the button. Pictures aren’t saved.", center = true,
                    modifier = Modifier.fillMaxWidth())
                err?.let { Error(it) }
            }

            Step.JOIN -> ScreenFrame(onBack, progress = 0.66f, actions = {
                BigButton("Join", { run("Joining…", Step.DONE) { Store.joinCircle(uid, code, name.trim().ifEmpty { "Family" }) } },
                    Kind.PRIMARY, enabled = code.length == 6)
            }) {
                Question("Enter the invite code")
                Muted("It’s on their phone, under “Words found again”.")
                CodeBoxes(code) { code = it }
                OutlinedTextField(name, { name = it.take(24) }, Modifier.fillMaxWidth(), label = { Text("What do they call you?") },
                    placeholder = { Text("Sam, or Mum") }, singleLine = true, textStyle = MaterialTheme.typography.titleMedium,
                    shape = RoundedCornerShape(18.dp))
                err?.let { Error(it) }
            }

            Step.BUSY -> Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) { Thinking(busyText) }

            Step.DONE -> ScreenFrame(actions = { BigButton("Start", { made?.let(app::ready) }, Kind.PRIMARY) }) {
                Spacer(Modifier.height(48.dp))
                Celebrate()
                Text("You’re all set", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth())
                Muted(
                    if (made?.actsAsSurvivor == true) "Next time a word won’t come, open WordLadder and tap the camera."
                    else "You’ll see the words they find again, and can send a heart.",
                    center = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable private fun cs() = MaterialTheme.colorScheme

@Composable
private fun Question(text: String) =
    Text(text, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))

@Composable
private fun Error(text: String) =
    Card(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
    }

/**
 * What this phone can do with photos by itself, from the shared on-device model state.
 * A download started here keeps going in the background while onboarding continues.
 * Never claims on-device processing unless the model is actually ready.
 */
@Composable
private fun PhoneStatusCard(state: ModelState, later: Boolean, onLater: () -> Unit) {
    val ready = state == ModelState.Available
    Card(Modifier.fillMaxWidth(), padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LeadIcon(Icons.Rounded.PhoneAndroid, tint = if (ready) cs().primary else cs().onSurfaceVariant)
            Spacer(Modifier.width(14.dp))
            Text(
                when (state) {
                    ModelState.Checking -> "Checking this phone…"
                    ModelState.Available -> "This phone reads photos by itself, even offline."
                    ModelState.Downloadable ->
                        if (later) "This phone can do it all by itself once the model is downloaded. You can do that later in Settings."
                        else "This phone can do it all by itself. Download the model once (best on Wi-Fi)."
                    is ModelState.Downloading -> "Getting the on-device model ready. You can carry on."
                    is ModelState.Failed -> state.message
                    ModelState.Unavailable ->
                        "This phone can’t run the on-device model. You can describe things, or let the cloud help if you allow it."
                },
                style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
            )
        }
        when (state) {
            ModelState.Downloadable -> if (!later) {
                Spacer(Modifier.height(12.dp))
                BigButton("Download now", Hybrid::startDownload, icon = Icons.Rounded.Download)
                Spacer(Modifier.height(8.dp))
                BigButton("Later", onLater, Kind.QUIET)
            }
            is ModelState.Downloading -> ModelProgress(state, Modifier.padding(top = 12.dp))
            is ModelState.Failed -> {
                Spacer(Modifier.height(12.dp))
                BigButton("Try again", Hybrid::startDownload, icon = Icons.Rounded.Refresh)
            }
            else -> {}
        }
    }
}

/** Cover illustration, promise, and the two ways in. */
@Composable
private fun Welcome(onStart: () -> Unit, onDemo: () -> Unit, err: String?) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                AssetImage("brand/cover.jpg", Modifier.fillMaxSize(), maxSide = 1400)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    0.55f to Color.Transparent, 1f to MaterialTheme.colorScheme.background)))
            }
            Column(Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppLogo(40.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("WordLadder", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
                Text("Find your words again.", style = MaterialTheme.typography.headlineLarge)
                Muted("Gentle hints, one at a time, for when a word is on the tip of your tongue. A support for speech therapy, not a replacement.")
                err?.let { Error(it) }
                Spacer(Modifier.height(4.dp))
                BigButton("Get started", onStart, Kind.PRIMARY)
                BigButton("Try the demo", onDemo, Kind.QUIET, note = "Made-up words and wins, yours alone to explore")
            }
        }
    }
}

/** The idea in one picture: hints climb towards the word. */
@Composable
private fun LadderDemo() {
    val rungs = listOf(
        Triple(Icons.Rounded.FrontHand, "You boil water in it.", "What it’s for"),
        Triple(Icons.Rounded.Category, "It’s a kitchen thing.", "What kind of thing"),
        Triple(Icons.Rounded.TextFields, "It starts with “k”.", "First sound"),
    )
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { repeat(4) { delay(550); shown++ } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rungs.forEachIndexed { i, (icon, text, label) ->
            AnimatedVisibility(shown > i, enter = fadeIn() + slideInVertically { it / 2 }) {
                Card(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LeadIcon(icon)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Eyebrow("Hint ${i + 1} · $label")
                            Text(text, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
        AnimatedVisibility(shown > 3, enter = fadeIn() + slideInVertically { it / 2 }) {
            Card(Modifier.fillMaxWidth(), padding = 14.dp, color = cs().secondaryContainer) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WordPic("kettle", 56)
                    Spacer(Modifier.width(14.dp))
                    Text("Kettle", style = MaterialTheme.typography.headlineMedium, color = cs().onSecondaryContainer,
                        modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.Favorite, cs().tertiary)
                }
            }
        }
    }
}

@Composable private fun Icon(icon: ImageVector, tint: Color) = androidx.compose.material3.Icon(icon, null, tint = tint)

/** Six big boxes for the invite code. */
@Composable
private fun CodeBoxes(code: String, onChange: (String) -> Unit) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { delay(350); runCatching { focus.requestFocus() } }
    BasicTextField(
        value = code, onValueChange = { onChange(it.uppercase().filter(Char::isLetterOrDigit).take(6)) },
        modifier = Modifier.focusRequester(focus),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
        singleLine = true,
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.Transparent),
        decorationBox = { inner ->
            Box {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    repeat(6) { i ->
                        val c = code.getOrNull(i)
                        val active = i == code.length
                        Box(
                            Modifier.weight(1f).aspectRatio(0.82f).clip(RoundedCornerShape(14.dp)).background(cs().surfaceContainerLow)
                                .border(if (active) 2.dp else 1.dp, if (active) cs().primary else cs().outlineVariant, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(c?.toString() ?: "", fontSize = 30.sp, fontWeight = FontWeight.Medium, color = cs().onSurface,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif)
                        }
                    }
                }
                Box(Modifier.matchParentSize()) { inner() }
            }
        },
    )
}

