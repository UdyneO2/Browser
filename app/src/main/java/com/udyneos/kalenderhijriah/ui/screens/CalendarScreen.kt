package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.udyneos.kalenderhijriah.domain.*
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.Motion
import com.udyneos.kalenderhijriah.ui.theme.pressScale
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(ui: UiState, viewModel: MainViewModel) {
    val sync by viewModel.sync.collectAsStateWithLifecycle()
    val s = ui.settings
    val today = LocalDate.now()
    val date = ui.calculator.dual(today, s.offset)
    // Indeks bulan relatif terhadap bulan Hijriah hari ini.
    var shift by rememberSaveable { mutableIntStateOf(0) }
    var selectedEpoch by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var sheet by remember { mutableStateOf(false) }
    val selected = LocalDate.ofEpochDay(selectedEpoch)
    val behind by animateFloatAsState(if (sheet) 0.96f else 1f, Motion.main(), label = "behind")

    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { scaleX = behind; scaleY = behind }) {
        val wide = maxWidth >= 720.dp
        val summary: @Composable ColumnScope.() -> Unit = {
            DualDateHeroCard(date, s.city, sync, s.lastSync != 0L, viewModel::sync, viewModel::setOffset)
            SummaryCards(ui, date)
        }
        val calendar: @Composable ColumnScope.() -> Unit = {
            CalendarGrid(ui, date.active, shift, selected, { shift = it }) {
                selectedEpoch = it.toEpochDay()
                sheet = true
            }
            Upcoming(ui, today)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp), content = summary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp), content = calendar)
                }
            } else {
                summary()
                calendar()
            }
        }
    }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }) {
            val detail = ui.calculator.dual(selected, s.offset)
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                DualDateCard(detail)
                val notes = Rules.eventsOn(detail.active).map { it.name } + Rules.sunnahFasts(selected, detail.active)
                Section(if (Rules.eventsOn(detail.active).isNotEmpty()) "Hari besar Islam" else if (notes.isNotEmpty()) "Puasa sunnah" else "Hari biasa") {
                    Text(
                        if (notes.isEmpty()) "Tidak ada agenda khusus di tanggal ini." else notes.distinct().joinToString("\n"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                NoteEditor(s, viewModel, selected)
            }
        }
    }
}

@Composable
private fun SummaryCards(ui: UiState, date: DualDate) {
    val fast = ui.calculator.nextFast(date.gregorian, date.offset)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NaturalCard(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MoonPhase(date.active.day)
                Text("Fase Bulan", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(moonName(date.active.day), style = MaterialTheme.typography.titleSmall)
            Text(
                "Terang sekitar ${illumination(date.active.day)}% • hari ke-${date.active.day}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NaturalCard(Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconBadge(AppIcons.Calendar)
                Text("Puasa Berikutnya", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(fast?.second ?: "Belum ada", style = MaterialTheme.typography.titleSmall)
            fast?.let { (day, _) ->
                val left = ChronoUnit.DAYS.between(date.gregorian, day)
                Text(
                    (if (left == 1L) "Besok" else "$left hari lagi") + " • ${ui.calculator.dual(day, date.offset).active}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CalendarGrid(
    ui: UiState,
    today: HijriDate,
    shift: Int,
    selected: LocalDate,
    onShift: (Int) -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val offset = ui.settings.offset
    val latestShift by rememberUpdatedState(shift)
    val latestOnShift by rememberUpdatedState(onShift)
    NaturalCard(
        Modifier.pointerInput(Unit) {
            var drag = 0f
            detectHorizontalDragGestures(
                onDragStart = { drag = 0f },
                onDragEnd = {
                    if (drag < -64.dp.toPx()) latestOnShift(latestShift + 1)
                    if (drag > 64.dp.toPx()) latestOnShift(latestShift - 1)
                },
            ) { _, amount -> drag += amount }
        },
    ) {
        AnimatedContent(
            targetState = shift,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(Motion.main()) { it * dir } + fadeIn(Motion.fade())) togetherWith
                    (slideOutHorizontally(Motion.main()) { -it * dir } + fadeOut(Motion.fade()))
            },
            label = "month",
        ) { index ->
            val (year, month) = shiftMonth(today.year, today.month, index)
            val days = remember(ui.calculator, year, month, offset) { ui.calculator.monthDays(year, month, offset) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("${HIJRI_MONTHS[month - 1]} $year H", style = MaterialTheme.typography.titleSmall)
                        Text(gregorianRange(days), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (index != 0) PressTextButton({ onShift(0) }) { Text("Hari ini") }
                    MonthButton(AppIcons.Back, "Bulan sebelumnya") { onShift(index - 1) }
                    MonthButton(AppIcons.Next, "Bulan berikutnya") { onShift(index + 1) }
                }
                Row(Modifier.padding(top = 8.dp)) {
                    listOf("Aha", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab").forEach {
                        Text(
                            it, Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1,
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val blanks = days.firstOrNull()?.let { it.dayOfWeek.value % 7 } ?: 0
                val cells = List<LocalDate?>(blanks) { null } + days
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    // Sel mengikuti lebar kolom, dibatasi supaya tidak raksasa di tablet.
                    val cell = (maxWidth / 7).coerceIn(40.dp, 56.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        cells.chunked(7).forEach { week ->
                            Row {
                                week.forEach { day ->
                                    Box(Modifier.weight(1f).heightIn(min = cell + 4.dp), Alignment.Center) {
                                        if (day != null) DayCell(ui, day, day == selected, cell) { onSelect(day) }
                                    }
                                }
                                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Legend(MaterialTheme.colorScheme.primary, "Puasa sunnah")
            Legend(MaterialTheme.colorScheme.secondary, "Hari besar")
            Legend(MaterialTheme.colorScheme.outline, "Ayyamul Bidh")
        }
    }
}

@Composable
private fun MonthButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    FilledTonalIconButton(
        onClick,
        Modifier.size(36.dp).pressScale(),
        shape = RoundedCornerShape(12.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) { Icon(icon, label, Modifier.size(16.dp)) }
}

@Composable
private fun DayCell(ui: UiState, day: LocalDate, chosen: Boolean, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val h = ui.calculator.dual(day, ui.settings.offset).active
    val scheme = MaterialTheme.colorScheme
    val isToday = day == LocalDate.now()
    val dot = when {
        Rules.eventsOn(h).isNotEmpty() -> scheme.secondary
        h.day in 13..15 && h.month != 9 && !(h.month == 12 && h.day == 13) -> scheme.outline
        Rules.sunnahFasts(day, h).isNotEmpty() -> scheme.primary
        else -> Color.Transparent
    }
    val pill by animateColorAsState(
        when {
            chosen -> scheme.primary
            isToday -> scheme.primaryContainer
            else -> scheme.primary.copy(alpha = 0f)
        },
        Motion.fade(),
        label = "pill",
    )
    val scale by animateFloatAsState(if (chosen) 1f else 0.96f, Motion.micro(), label = "pillScale")
    val text = if (chosen) scheme.onPrimary else scheme.onSurface
    Column(
        Modifier.widthIn(max = size).fillMaxWidth().heightIn(min = size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .pressScale()
            .clip(RoundedCornerShape(12.dp)).background(pill)
            .then(if (isToday && !chosen) Modifier.border(BorderStroke(1.dp, scheme.primary.copy(alpha = 0.5f)), RoundedCornerShape(12.dp)) else Modifier)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("${h.day}", color = text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        Text("${day.dayOfMonth}", color = text.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Box(Modifier.size(4.dp).clip(CircleShape).background(if (chosen && dot != Color.Transparent) scheme.onPrimary else dot))
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun gregorianRange(days: List<LocalDate>): String {
    if (days.isEmpty()) return "Bulan ini di luar jangkauan kalender"
    val format = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("id", "ID"))
    val first = days.first().format(format)
    val last = days.last().format(format)
    return if (first == last) first else "$first — $last"
}

@Composable
private fun Upcoming(ui: UiState, today: LocalDate) {
    val offset = ui.settings.offset
    val events = remember(ui.calculator, offset, today) { ui.calculator.upcoming(today, offset).take(4) }
    Section("Menuju hari besar") {
        events.forEach { (event, day) ->
            val left = ChronoUnit.DAYS.between(today, day)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(event.name, style = MaterialTheme.typography.labelLarge)
                    Text(day.indonesian(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (left == 0L) "Hari ini" else "$left hari", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

private fun moonName(day: Int) = when (day) {
    in 1..3 -> "Hilal Muda"
    in 4..6 -> "Sabit Awal"
    in 7..9 -> "Separuh Awal"
    in 10..12 -> "Cembung Awal"
    in 13..16 -> "Purnama"
    in 17..20 -> "Cembung Akhir"
    in 21..23 -> "Separuh Akhir"
    else -> "Sabit Akhir"
}

@Composable
private fun MoonPhase(day: Int) {
    val lit = MaterialTheme.colorScheme.secondary
    val shade = MaterialTheme.colorScheme.surfaceVariant
    androidx.compose.foundation.Canvas(Modifier.size(32.dp)) {
        val r = size.minDimension / 2
        drawCircle(shade)
        val phase = ((day - 1) / 29.5).coerceIn(0.0, 1.0)
        val k = kotlin.math.cos(2 * Math.PI * phase).toFloat()
        val waxing = phase <= 0.5
        var y = -r
        while (y < r) {
            val half = kotlin.math.sqrt(kotlin.math.abs(r * r - y * y))
            val from = if (waxing) k * half else -half
            val to = if (waxing) half else -k * half
            if (to > from) {
                drawRect(lit, androidx.compose.ui.geometry.Offset(r + from, r + y), androidx.compose.ui.geometry.Size(to - from, 1.5f))
            }
            y += 1f
        }
    }
}
