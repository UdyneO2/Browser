package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState

private val PHRASES = listOf("Subhanallah", "Alhamdulillah", "Allahu Akbar")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasbihCard(ui: UiState, viewModel: MainViewModel) {
    val haptic = LocalHapticFeedback.current
    val count = ui.settings.tasbih
    val target = ui.settings.tasbihTarget
    var phrase by rememberSaveable { mutableStateOf(PHRASES[0]) }

    NaturalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Tasbih Digital", style = MaterialTheme.typography.titleSmall)
                Text(phrase, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            PressTextButton({ viewModel.change { it.copy(tasbih = 0) } }) { Text("Reset") }
        }
        Box(Modifier.fillMaxWidth(), Alignment.Center) {
            PressButton(
                onClick = {
                    haptic.performHapticFeedback(
                        if ((count + 1) % target == 0) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
                    )
                    viewModel.change { it.copy(tasbih = it.tasbih + 1) }
                },
                modifier = Modifier.size(144.dp),
                shape = CircleShape,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$count", style = MaterialTheme.typography.displayMedium)
                    Text("Ketuk", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text(
            "Putaran ${count / target} • ${count % target} dari $target",
            Modifier.align(Alignment.CenterHorizontally),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PHRASES.forEach { PressChip(phrase == it, { phrase = it }, { Text(it) }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(33, 99, 100, 1000).forEach { t ->
                PressChip(target == t, { viewModel.change { it.copy(tasbihTarget = t) } }, { Text("$t") })
            }
        }
    }
}

@Composable
fun TasbihScreen(ui: UiState, viewModel: MainViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { TasbihCard(ui, viewModel) }
}
