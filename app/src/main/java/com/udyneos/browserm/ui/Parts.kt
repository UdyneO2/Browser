package com.udyneos.browserm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Screen header: serif title with a back arrow. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTap(G.Back, onBack, "Kembali")
        Text(title, style = Ty.title, color = p.text, modifier = Modifier.weight(1f).padding(start = 4.dp))
        trailing()
    }
}

@Composable
fun IconTap(g: G, onClick: () -> Unit, label: String, tint: Color = LocalPalette.current.text, enabled: Boolean = true) {
    Box(
        Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(g, if (enabled) tint else tint.copy(alpha = 0.35f))
    }
}

@Composable
fun TextAction(text: String, onClick: () -> Unit, color: Color = LocalPalette.current.accent, enabled: Boolean = true) {
    Text(
        text,
        style = Ty.label.copy(fontWeight = FontWeight.SemiBold),
        color = if (enabled) color else color.copy(alpha = 0.4f),
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp),
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = Ty.heading, color = LocalPalette.current.text, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 6.dp))
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = Ty.caption.copy(lineHeight = 18.sp), color = LocalPalette.current.dim, modifier = modifier.padding(horizontal = 20.dp, vertical = 4.dp))
}

@Composable
fun SettingRow(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    val p = LocalPalette.current
    val mod = Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }
    Row(mod.padding(horizontal = 20.dp, vertical = 10.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Ty.body, color = p.text)
            if (subtitle != null) Text(subtitle, style = Ty.caption, color = p.dim)
        }
        trailing()
    }
}

@Composable
fun UdySwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPalette.current
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedTrackColor = p.accent, checkedThumbColor = p.onAccent,
            uncheckedTrackColor = p.rule, uncheckedThumbColor = p.dim, uncheckedBorderColor = p.rule,
        ),
    )
}

/** A choice row with a left rail that marks the selected option. */
@Composable
fun ChoiceRow(title: String, subtitle: String? = null, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight(0.7f).background(if (selected) p.accent else Color.Transparent))
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).weight(1f)) {
            Text(title, style = if (selected) Ty.bodyStrong else Ty.body, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = Ty.caption, color = p.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (selected) Glyph(G.Check, p.accent, Modifier.padding(end = 20.dp), 20.dp)
    }
}

private val monoColors = listOf(0xFF1F5F7F, 0xFFB8286F, 0xFF25805F, 0xFF6B5B95, 0xFF9A6A1F, 0xFF3A6EA5)

/** Letter tile used for tabs and bookmarks; colour comes from the host so it is stable. */
@Composable
fun Monogram(host: String, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 36.dp, outlined: Boolean = false) {
    val p = LocalPalette.current
    val c = remember(host) { Color(monoColors[(host.hashCode() and 0x7fffffff) % monoColors.size]) }
    val letter = host.removePrefix("www.").firstOrNull()?.uppercaseChar()?.toString() ?: "·"
    Box(
        modifier.size(size).clip(RoundedCornerShape(8.dp)).background(if (outlined) p.surface else c),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, style = Ty.heading, color = if (outlined) c else Color.White)
    }
}

/** URL text with the registrable host emphasised and the rest dimmed. */
@Composable
fun UrlText(url: String, modifier: Modifier = Modifier, maxLines: Int = 1) {
    val p = LocalPalette.current
    val (host, rest) = splitUrl(url)
    val text = androidx.compose.ui.text.buildAnnotatedString {
        if (host.isEmpty()) {
            append(url)
        } else {
            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold, color = p.text))
            append(host)
            pop()
            pushStyle(androidx.compose.ui.text.SpanStyle(color = p.dim))
            append(rest)
            pop()
        }
    }
    Text(text, style = Ty.body, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

fun hostOf(url: String): String = try {
    android.net.Uri.parse(url).host ?: ""
} catch (_: Exception) {
    ""
}

fun splitUrl(url: String): Pair<String, String> {
    val u = try {
        android.net.Uri.parse(url)
    } catch (_: Exception) {
        return "" to url
    }
    val host = u.host ?: return "" to url
    val after = url.substringAfter(host, "")
    return host.removePrefix("www.") to after.trimEnd('/').let { if (it.isEmpty()) "" else it }
}

@Composable
fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "") {
    val p = LocalPalette.current
    Column(modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
        Text(label, style = Ty.caption, color = p.dim)
        Box(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(10.dp)).background(p.surface).padding(horizontal = 12.dp, vertical = 12.dp)) {
            if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = Ty.body, color = p.dim)
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = Ty.body.copy(color = p.text),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(p.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

fun formatTime(ms: Long): String =
    java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms))


/** Asked when Back would close the app. [note] says what the person would lose or keep. */
@Composable
fun ExitDialog(note: String, onExit: () -> Unit, onStay: () -> Unit) {
    val p = LocalPalette.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onStay,
        containerColor = p.surface,
        title = { Text("Keluar dari Browserm?", style = Ty.heading, color = p.text) },
        text = { Text(note, style = Ty.body, color = p.dim) },
        confirmButton = { TextAction("Keluar", onExit, color = p.alert) },
        dismissButton = { TextAction("Tetap di sini", onStay) },
    )
}


/** Scales an animation length by the motion setting: smooth, fast, or none. */
fun dur(ms: Int): Int = when (com.udyneos.browserm.Engine.prefs.motion) {
    0 -> ms
    1 -> ms / 2
    else -> 0
}

/** The spring used for movement that responds to a touch. */
fun <T> udySpring(): androidx.compose.animation.core.FiniteAnimationSpec<T> = when (com.udyneos.browserm.Engine.prefs.motion) {
    0 -> androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 380f)
    1 -> androidx.compose.animation.core.tween(110)
    else -> androidx.compose.animation.core.snap()
}
