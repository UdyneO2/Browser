package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState

@Composable
fun TasbihScreen(ui: UiState, viewModel: MainViewModel) {
    val haptic = LocalHapticFeedback.current
    val count = ui.settings.tasbih
    val target = ui.settings.tasbihTarget

    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(24.dp), Alignment.CenterHorizontally) {
        Text("Tasbih", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(33, 99, 100, 1000).forEach { t ->
                PressChip(target == t, { viewModel.change { it.copy(tasbihTarget = t) } }, { Text("$t") })
            }
        }
        PressButton(
            onClick = {
                haptic.performHapticFeedback(
                    if ((count + 1) % target == 0) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
                )
                viewModel.change { it.copy(tasbih = it.tasbih + 1) }
            },
            modifier = Modifier.size(240.dp),
            shape = CircleShape,
        ) { Text("$count", style = MaterialTheme.typography.displayMedium) }
        Text("Putaran ${count / target} · ${count % target} dari $target")
        PressOutlinedButton({ viewModel.change { it.copy(tasbih = 0) } }) { Text("Ulang dari nol") }
    }
}
