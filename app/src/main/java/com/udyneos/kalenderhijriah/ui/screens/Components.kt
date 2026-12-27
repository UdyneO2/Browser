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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.domain.DualDate
import com.udyneos.kalenderhijriah.domain.Rules
import com.udyneos.kalenderhijriah.ui.SyncState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.Motion
import com.udyneos.kalenderhijriah.ui.theme.pressScale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val longDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale("id", "ID"))

fun LocalDate.indonesian(): String = format(longDate)

@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth().pressScale(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** Tampilan ganda; tanggal aktif bergulir naik saat koreksi ditambah, turun saat dikurangi. */
@Composable
fun DualDateCard(date: DualDate, modifier: Modifier = Modifier) {
    val source = if (date.fromServer) "Internet" else "Hitungan HP (belum sinkron)"
    val offset = if (date.offset > 0) "+${date.offset}" else "${date.offset}"
    Card(
        modifier.fillMaxWidth().pressScale(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(date.gregorian.indonesian(), style = MaterialTheme.typography.labelLarge)
            AnimatedContent(
                targetState = date,
                contentKey = { it.active },
                transitionSpec = {
                    val up = if (targetState.offset >= initialState.offset) 1 else -1
                    (slideInVertically(Motion.main()) { it * up } + fadeIn(Motion.fade())) togetherWith
                        (slideOutVertically(Motion.main()) { -it * up } + fadeOut(Motion.fade()))
                },
                label = "hijri",
            ) { Text(it.active.toString(), style = MaterialTheme.typography.displayMedium) }
            Text("$source: ${date.reference}", style = MaterialTheme.typography.bodyMedium)
            Text("Lokal: $offset hari → ${date.active}", style = MaterialTheme.typography.bodyMedium)
        }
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
    Icon(AppIcons.Sync, null, Modifier.graphicsLayer { rotationZ = angle.value })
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
            "Tersinkron" -> MaterialTheme.colorScheme.primary
            "Menyinkronkan" -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.outline
        },
        Motion.fade(),
        label = "badge",
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        AnimatedContent(label, transitionSpec = { fadeIn(Motion.fade()) togetherWith fadeOut(Motion.fade()) }, label = "status") {
            Text(it, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun OffsetStepper(offset: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(
            { onChange(offset - 1) },
            Modifier.size(56.dp).pressScale(),
            enabled = offset > Rules.MIN_OFFSET,
        ) { Icon(AppIcons.Minus, "Mundur satu hari") }
        Text(
            if (offset == 0) "Tanpa koreksi" else (if (offset > 0) "+$offset hari" else "$offset hari"),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        FilledTonalIconButton(
            { onChange(offset + 1) },
            Modifier.size(56.dp).pressScale(),
            enabled = offset < Rules.MAX_OFFSET,
        ) { Icon(AppIcons.Plus, "Maju satu hari") }
    }
}
