package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.domain.Rules
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.Motion
import com.udyneos.kalenderhijriah.ui.theme.pressScale
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(ui: UiState, viewModel: MainViewModel) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var sheet by remember { mutableStateOf(false) }
    val title = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("id", "ID"))
    val offset = ui.settings.offset
    val behind by animateFloatAsState(if (sheet) 0.96f else 1f, Motion.main(), label = "behind")

    fun go(target: YearMonth) {
        month = target
        selected = if (target == YearMonth.now()) LocalDate.now() else target.atDay(1)
    }

    Column(
        Modifier.graphicsLayer { scaleX = behind; scaleY = behind }
            .verticalScroll(rememberScrollState()).padding(16.dp)
            .pointerInput(Unit) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        if (drag < -80.dp.toPx()) go(month.plusMonths(1))
                        if (drag > 80.dp.toPx()) go(month.minusMonths(1))
                    },
                ) { _, amount -> drag += amount }
            },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ go(month.minusMonths(1)) }, Modifier.pressScale()) { Icon(AppIcons.Back, "Bulan sebelumnya") }
            Text(month.format(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            PressTextButton({ go(YearMonth.now()) }) { Text("Hari ini") }
            IconButton({ go(month.plusMonths(1)) }, Modifier.pressScale()) { Icon(AppIcons.Next, "Bulan berikutnya") }
        }
        Row {
            listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach {
                Box(Modifier.weight(1f), Alignment.Center) { Text(it, style = MaterialTheme.typography.labelMedium) }
            }
        }
        AnimatedContent(
            targetState = month,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(Motion.main()) { it * dir } + fadeIn(Motion.fade())) togetherWith
                    (slideOutHorizontally(Motion.main()) { -it * dir } + fadeOut(Motion.fade()))
            },
            label = "month",
        ) { shownMonth ->
            val blanks = shownMonth.atDay(1).dayOfWeek.value - 1
            val cells = List<LocalDate?>(blanks) { null } + (1..shownMonth.lengthOfMonth()).map { shownMonth.atDay(it) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.chunked(7).forEach { week ->
                    Row {
                        week.forEach { day ->
                            Box(Modifier.weight(1f)) {
                                if (day != null) {
                                    DayCell(ui, day, day == selected) {
                                        selected = day
                                        sheet = true
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        DualDateCard(ui.calculator.dual(selected, offset))
    }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }) {
            val detail = ui.calculator.dual(selected, offset)
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                DualDateCard(detail)
                val events = Rules.eventsOn(detail.active).map { it.name } + Rules.sunnahFasts(selected, detail.active)
                if (events.isNotEmpty()) Section("Catatan hari ini") { Text(events.distinct().joinToString("\n")) }
                NoteEditor(ui.settings, viewModel, selected)
            }
        }
    }
}

@Composable
private fun DayCell(ui: UiState, day: LocalDate, chosen: Boolean, onClick: () -> Unit) {
    val h = ui.calculator.dual(day, ui.settings.offset).active
    val marked = Rules.eventsOn(h).isNotEmpty()
    val scheme = MaterialTheme.colorScheme
    val pill by animateColorAsState(if (chosen) scheme.primary else scheme.primary.copy(alpha = 0f), Motion.fade(), label = "pill")
    val scale by animateFloatAsState(if (chosen) 1f else 0.94f, Motion.micro(), label = "pillScale")
    val color by animateColorAsState(
        when {
            chosen -> scheme.onPrimary
            marked -> scheme.primary
            else -> scheme.onSurface
        },
        Motion.fade(),
        label = "text",
    )
    Column(
        Modifier.fillMaxWidth().height(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(16.dp)).background(pill).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "${h.day}",
            color = color,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (marked || day == LocalDate.now()) FontWeight.ExtraBold else FontWeight.Medium,
        )
        Text("${day.dayOfMonth}", color = color, style = MaterialTheme.typography.labelSmall)
    }
}
