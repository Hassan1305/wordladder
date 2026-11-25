package app.wordladder.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.wordladder.data.Source
import app.wordladder.library.Library

/**
 * Screen scaffold: safe areas, a round back button, an optional step progress bar
 * (one question per screen), scrolling content, and actions pinned for the thumb.
 */
@Composable
fun ScreenFrame(
    onBack: (() -> Unit)? = null,
    title: String? = null,
    progress: Float? = null,
    trailing: @Composable () -> Unit = {},
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    background: Color = MaterialTheme.colorScheme.background,
    content: @Composable ColumnScope.() -> Unit,
) {
    // On tablets, keep a comfortable reading width instead of stretching across the screen.
    Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize().safeDrawingPadding()) {
            if (onBack != null || title != null || progress != null) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                    Spacer(Modifier.width(14.dp))
                    when {
                        progress != null -> StepBar(progress, Modifier.weight(1f))
                        title != null -> Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        else -> Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.width(14.dp))
                    trailing()
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                content()
                Spacer(Modifier.height(8.dp))
            }
            if (actions != null) {
                Column(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = actions,
                )
            }
        }
    }
}

/** Duolingo-style progress for multi-step flows. */
@Composable
fun StepBar(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), spring(stiffness = Spring.StiffnessLow), label = "step")
    LinearProgressIndicator(
        progress = { p }, modifier = modifier.height(14.dp).clip(CircleShape),
        color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
    )
}

/** 52dp round icon button on a white disc. */
@Composable
fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 52.dp,
              container: Color = MaterialTheme.colorScheme.surface, content: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(onClick = onClick, shape = CircleShape, color = container, contentColor = content,
        border = if (container == MaterialTheme.colorScheme.surface) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = modifier.size(size).semantics { contentDescription = label }) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(size * 0.5f)) }
    }
}

enum class Kind { PRIMARY, NORMAL, QUIET }

/**
 * Big, forgiving "chunky" buttons (min 64dp) with a pressed-down feel and a haptic tick.
 * The darker ledge under the button makes it read as tappable at a glance.
 */
@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    kind: Kind = Kind.NORMAL,
    icon: ImageVector? = null,
    note: String? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ledge = if (kind == Kind.QUIET) 0.dp else 5.dp
    val drop by animateDpAsState(if (pressed && enabled) ledge else 0.dp, spring(stiffness = Spring.StiffnessHigh), label = "drop")
    val cs = MaterialTheme.colorScheme
    val (bg, fg, under) = when {
        !enabled -> Triple(cs.surfaceContainerHigh, cs.onSurfaceVariant.copy(alpha = 0.6f), cs.surfaceContainerHigh)
        kind == Kind.PRIMARY -> Triple(cs.primary, cs.onPrimary, Shade.primary)
        kind == Kind.NORMAL -> Triple(cs.surface, cs.onSurface, Shade.outline)
        else -> Triple(Color.Transparent, cs.primary, Color.Transparent)
    }
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.fillMaxWidth().padding(top = drop)
            .clickable(source, null, enabled, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick()
            },
    ) {
        Box(Modifier.matchParentSize().padding(top = ledge - drop).clip(shape).background(under))
        Row(
            Modifier.fillMaxWidth().padding(bottom = ledge - drop).heightIn(min = 64.dp).clip(shape).background(bg)
                .then(if (kind == Kind.NORMAL && enabled) Modifier.border(2.dp, cs.outline, shape) else Modifier)
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) { Icon(icon, null, Modifier.size(26.dp), tint = fg); Spacer(Modifier.width(12.dp)) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, style = MaterialTheme.typography.labelLarge, color = fg, textAlign = TextAlign.Center)
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center)
            }
        }
    }
}

/** One selectable answer in a question screen. */
@Composable
fun OptionCard(
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val border by animateColorAsState(if (selected) cs.primary else cs.outline, label = "b")
    val bg by animateColorAsState(if (selected) cs.primary.copy(alpha = 0.07f).compositeOver(cs.surface) else cs.surface, label = "bg")
    Surface(
        onClick = onClick, shape = RoundedCornerShape(22.dp), color = bg,
        border = BorderStroke(2.dp, border), modifier = modifier.fillMaxWidth().heightIn(min = 76.dp),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) { leading(); Spacer(Modifier.width(16.dp)) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (selected) cs.onPrimaryContainer else cs.onSurface)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            if (selected) {
                Spacer(Modifier.width(12.dp))
                Box(Modifier.size(30.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = cs.onPrimary)
                }
            }
        }
    }
}

/** A coloured rounded square holding an icon. */
@Composable
fun IconTile(icon: ImageVector, bg: Color, fg: Color, size: Dp = 52.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.52f), tint = fg)
    }
}

/** Quiet loading state: a spinner and one short line. */
@Composable
fun Thinking(text: String = "Thinking…") {
    Column(Modifier.fillMaxWidth().padding(vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        CircularProgressIndicator(Modifier.size(56.dp), strokeWidth = 5.dp, strokeCap = StrokeCap.Round,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center)
    }
}

/** Screen question / heading. */
@Composable
fun Prompt(text: String, muted: Boolean = false, modifier: Modifier = Modifier) = Text(
    text,
    style = if (muted) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
    color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
    modifier = modifier,
)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, center: Boolean = false) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier,
        textAlign = if (center) TextAlign.Center else null)

/** Small uppercase label above a group. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) =
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier)

/** Where inference ran. Lets judges (and curious users) see the hybrid at work. */
@Composable
fun SourceBadge(source: Source?, show: Boolean) {
    if (source == null || !show) return
    val (label, icon, on) = when (source) {
        Source.ON_DEVICE -> Triple("On device", Icons.Rounded.PhoneAndroid, true)
        Source.IN_CLOUD -> Triple("Cloud", Icons.Rounded.Cloud, false)
        Source.TEMPLATE -> Triple("Built-in", Icons.Rounded.Description, false)
    }
    Surface(
        shape = CircleShape,
        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        contentColor = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        border = if (on) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Bundled picture (asset path or data: URL), loaded off the main thread. */
@Composable
fun AssetImage(path: String?, modifier: Modifier = Modifier, maxSide: Int = 720, crop: Boolean = true, fallback: @Composable () -> Unit = {}) {
    var img by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(path) { mutableStateOf(path == null) }
    LaunchedEffect(path) {
        if (path != null) {
            val b = Library.bitmap(path, maxSide)
            if (b != null) img = b.asImageBitmap() else failed = true
        }
    }
    val i = img
    when {
        i != null -> Image(i, null, modifier, contentScale = if (crop) ContentScale.Crop else ContentScale.Fit)
        failed -> fallback()
        else -> Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

/** Library picture for a word, or an icon in the same slot. */
@Composable
fun WordPic(word: String, size: Int = 64, fallback: ImageVector? = null) {
    val m = Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.24f).dp))
    AssetImage(Library.imagePath(word), m, maxSide = size * 3) {
        Box(m.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            if (fallback != null) Icon(fallback, null, Modifier.size((size * 0.5f).dp), tint = MaterialTheme.colorScheme.primary)
            else Text(word.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** White rounded card. */
@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: Dp = 18.dp,
         color: Color = MaterialTheme.colorScheme.surface, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val border = if (color == MaterialTheme.colorScheme.surface) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, border = border) {
            Column(Modifier.padding(padding), content = content)
        }
    } else {
        Surface(modifier = modifier, shape = shape, color = color, border = border) { Column(Modifier.padding(padding), content = content) }
    }
}

/** Big check that pops in: the "you did it" moment. */
@Composable
fun Celebrate(icon: ImageVector = Icons.Rounded.Check, color: Color = MaterialTheme.colorScheme.primary) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val s by animateFloatAsState(if (shown) 1f else 0.4f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow), label = "pop")
    Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(150.dp).scale(s).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(104.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(60.dp), tint = Color.White)
            }
        }
    }
}

/** Centre a hero block in the available height. */
@Composable
fun Centered(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) =
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center, content = content)

fun Modifier.semanticsButton(label: String) = semantics { role = Role.Button; contentDescription = label }

