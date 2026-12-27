package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.domain.DualDate
import com.udyneos.kalenderhijriah.domain.Rules
import com.udyneos.kalenderhijriah.ui.SyncState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.Motion
import com.udyneos.kalenderhijriah.ui.theme.Sage
import com.udyneos.kalenderhijriah.ui.theme.pressScale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val longDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("id", "ID"))

fun LocalDate.indonesian(): String = format(longDate)

fun signed(value: Int) = if (value > 0) "+$value" else "$value"

/** Permukaan bersih dengan garis tepi 1 dp. */
@Composable
fun NaturalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tap = if (onClick != null) Modifier.pressScale().clickable(onClick = onClick) else Modifier
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Column(tap.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    NaturalCard(modifier) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, hint: String) {
    OutlinedTextField(
        value,
        onChange,
        Modifier.fillMaxWidth(),
        placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall) },
        leadingIcon = { Icon(AppIcons.Search, null, Modifier.size(18.dp)) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

/** Kotak kecil berisi ikon beraksen. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color = MaterialTheme.colorScheme.primary) {
    Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.14f)),
        Alignment.Center,
    ) { Icon(icon, null, Modifier.size(18.dp), tint = tint) }
}

@Composable
private fun GlassButton(onClick: () -> Unit, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.pressScale().clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.18f else 0.07f))
            .clickable(enabled = enabled, onClick = onClick)
            .defaultMinSize(40.dp, 40.dp).padding(horizontal = 12.dp),
        Arrangement.Center,
        Alignment.CenterVertically,
        content,
    )
}

/** Tanggal Hijriah yang bergulir naik saat koreksi bertambah, turun saat berkurang. */
@Composable
private fun RollingDate(date: DualDate) {
    AnimatedContent(
        targetState = date,
        contentKey = { it.active },
        transitionSpec = {
            val up = if (targetState.offset >= initialState.offset) 1 else -1
            (slideInVertically(Motion.main()) { it * up } + fadeIn(Motion.fade())) togetherWith
                (slideOutVertically(Motion.main()) { -it * up } + fadeOut(Motion.fade()))
        },
        label = "hijri",
    ) {
        FlowRowBaseline(it.active.day.toString(), "${it.active.monthName} ${it.active.year} H")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowBaseline(day: String, rest: String) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(day, Modifier.alignByBaseline(), style = MaterialTheme.typography.displayLarge)
        Text(rest, Modifier.alignByBaseline(), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun DualDateHeroCard(
    date: DualDate,
    city: String,
    sync: SyncState,
    hasCache: Boolean,
    onSync: () -> Unit,
    onOffset: (Int) -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, shadowElevation = 6.dp, color = Sage.HeroEnd, contentColor = Color.White) {
        Column(
            Modifier.background(Brush.linearGradient(listOf(Sage.HeroStart, Sage.HeroEnd))).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    SyncBadge(sync, hasCache)
                }
                GlassButton(onSync, sync != SyncState.Running) {
                    SyncIcon(sync == SyncState.Running)
                    Spacer(Modifier.width(8.dp))
                    Text("Sinkron", style = MaterialTheme.typography.labelLarge)
                }
            }
            Column {
                Text("TANGGAL AKTIF (TERKOREKSI)", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                RollingDate(date)
                Text("${date.gregorian.indonesian()} • $city", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
            }
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Color.Black.copy(alpha = 0.2f)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (date.fromServer) "Referensi Internet (murni)" else "Hitungan HP (belum sinkron)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                    Text("${date.reference}", style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("Lokal: ${signed(date.offset)} hari", style = MaterialTheme.typography.labelSmall)
                }
                GlassButton({ onOffset(date.offset - 1) }, date.offset > Rules.MIN_OFFSET) { Icon(AppIcons.Minus, "Mundur satu hari", Modifier.size(16.dp)) }
                Text(signed(date.offset), style = MaterialTheme.typography.titleSmall, color = Sage.SandDark)
                GlassButton({ onOffset(date.offset + 1) }, date.offset < Rules.MAX_OFFSET) { Icon(AppIcons.Plus, "Maju satu hari", Modifier.size(16.dp)) }
            }
        }
    }
}

/** Ringkas, dipakai di sheet tanggal dan setup. */
@Composable
fun DualDateCard(date: DualDate, modifier: Modifier = Modifier) {
    NaturalCard(modifier) {
        Text(date.gregorian.indonesian(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RollingDate(date)
        Text(
            (if (date.fromServer) "Internet: " else "Hitungan HP: ") + "${date.reference} • Lokal: ${signed(date.offset)} hari",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Berputar hanya selama mengambil data, lalu selesai rapi di 0 derajat. */
@Composable
fun SyncIcon(running: Boolean) {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(running) {
        while (running) {
            angle.animateTo(360f, tween(900, easing = LinearEasing))
            angle.snapTo(0f)
        }
        if (angle.value > 0f) {
            angle.animateTo(360f, Motion.main())
            angle.snapTo(0f)
        }
    }
    Icon(AppIcons.Sync, null, Modifier.size(16.dp).graphicsLayer { rotationZ = angle.value })
}

@Composable
fun SyncBadge(state: SyncState, hasCache: Boolean) {
    val label = when {
        state == SyncState.Running -> "Menyinkronkan"
        state == SyncState.Done -> "Tersinkron"
        hasCache -> "Offline Cache"
        else -> "Belum sinkron"
    }
    val color by animateColorAsState(
        when (label) {
            "Tersinkron" -> Sage.PrimaryDark
            "Menyinkronkan" -> Sage.SandDark
            else -> Sage.MutedDark
        },
        Motion.fade(),
        label = "badge",
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        AnimatedContent(label, transitionSpec = { fadeIn(Motion.fade()) togetherWith fadeOut(Motion.fade()) }, label = "status") {
            Text(it, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun OffsetStepper(offset: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton({ onChange(offset - 1) }, Modifier.size(48.dp).pressScale(), enabled = offset > Rules.MIN_OFFSET) {
            Icon(AppIcons.Minus, "Mundur satu hari")
        }
        Text(
            if (offset == 0) "Tanpa koreksi" else "${signed(offset)} hari",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        FilledTonalIconButton({ onChange(offset + 1) }, Modifier.size(48.dp).pressScale(), enabled = offset < Rules.MAX_OFFSET) {
            Icon(AppIcons.Plus, "Maju satu hari")
        }
    }
}
