package app.wordladder.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.wordladder.data.Source
import app.wordladder.library.Library

/** Screen scaffold: safe areas, back bar, scrolling content, actions pinned for the thumb. */
@Composable
fun ScreenFrame(
    onBack: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // On tablets, keep a comfortable reading width instead of stretching across the screen.
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier
            .widthIn(max = 640.dp)
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        if (onBack != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Home", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.weight(1f))
                trailing()
                Spacer(Modifier.width(12.dp))
            }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
        if (actions != null) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = actions,
            )
        }
    }
    }
}

enum class Kind { PRIMARY, NORMAL, QUIET }

/** Big, forgiving buttons (min 64dp) with a haptic tick. */
@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    kind: Kind = Kind.NORMAL,
    icon: ImageVector? = null,
    emoji: String? = null,
    note: String? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val click = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }
    val shape = RoundedCornerShape(20.dp)
    val inner: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (icon != null) { Icon(icon, null, Modifier.size(28.dp)); Spacer(Modifier.width(14.dp)) }
            if (emoji != null) { Text(emoji, style = MaterialTheme.typography.titleLarge); Spacer(Modifier.width(14.dp)) }
            Column(Modifier.weight(1f)) {
                Text(text, style = MaterialTheme.typography.labelLarge)
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.alpha(0.8f))
            }
        }
    }
    val m = modifier.fillMaxWidth().heightIn(min = if (kind == Kind.PRIMARY) 76.dp else 64.dp)
    val pad = PaddingValues(horizontal = 22.dp, vertical = 14.dp)
    when (kind) {
        Kind.PRIMARY -> Button(click, m, enabled, shape = shape, contentPadding = pad) { inner() }
        Kind.NORMAL -> OutlinedButton(
            click, m, enabled, shape = shape, contentPadding = pad,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) { inner() }
        Kind.QUIET -> TextButton(click, m, enabled, shape = shape, contentPadding = pad) { inner() }
    }
}

/** Gently "breathing" text while the app works. */
@Composable
fun Thinking(text: String = "Thinking…") {
    val t = rememberInfiniteTransition(label = "think")
    val a by t.animateFloat(0.45f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "a")
    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
        Text(
            text, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.alpha(a),
        )
    }
}

@Composable
fun Prompt(text: String, muted: Boolean = false) = Text(
    text,
    style = MaterialTheme.typography.titleLarge,
    color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

/** Where inference ran. Lets judges (and curious users) see the hybrid at work. */
@Composable
fun SourceBadge(source: Source?, show: Boolean) {
    if (source == null || !show) return
    val (label, on) = when (source) {
        Source.ON_DEVICE -> "📱 On device" to true
        Source.IN_CLOUD -> "☁️ Cloud" to false
        Source.TEMPLATE -> "📄 Built-in" to false
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    ) { Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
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

/** Library picture for a word, or an emoji in the same slot. */
@Composable
fun WordPic(word: String, size: Int = 64, fallbackEmoji: String? = null) {
    val m = Modifier.size(size.dp).clip(RoundedCornerShape(14.dp))
    AssetImage(Library.imagePath(word), m, maxSide = size * 3) {
        if (fallbackEmoji != null) Box(m.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Text(fallbackEmoji, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) { Column(Modifier.padding(18.dp), content = content) }
    } else {
        Surface(modifier = modifier, shape = shape, color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) { Column(Modifier.padding(18.dp), content = content) }
    }
}
