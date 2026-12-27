package com.udyneos.kalenderhijriah

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.udyneos.kalenderhijriah.core.HijriWidget
import com.udyneos.kalenderhijriah.core.ReminderWorker
import com.udyneos.kalenderhijriah.ui.screens.LockScreen
import com.udyneos.kalenderhijriah.ui.theme.LocalReduceMotion
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.screens.MainScreen
import com.udyneos.kalenderhijriah.ui.screens.OnboardingScreen
import com.udyneos.kalenderhijriah.ui.theme.HijriTheme
import com.udyneos.kalenderhijriah.ui.theme.Palette

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private var locked by mutableStateOf(true)
    private var hasPin = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("locked", locked)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && hasPin) locked = true
        HijriWidget.refresh(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        locked = savedInstanceState?.getBoolean("locked") ?: true
        val reduceMotion = android.provider.Settings.Global.getFloat(
            contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) == 0f
        ReminderWorker.schedule(this)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val ui = state
            val settings = ui?.settings
            LaunchedEffect(settings?.themeMode) {
                // Ikon status bar mengikuti tema pilihan, bukan hanya tema sistem.
                val mode = settings?.themeMode ?: return@LaunchedEffect
                val night = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                val dark = mode == "dark" || (mode == "system" && night == android.content.res.Configuration.UI_MODE_NIGHT_YES)
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            hasPin = !settings?.pinHash.isNullOrEmpty()
            // Sekali saat preferensi pertama terbaca: tanpa PIN, tidak ada yang dikunci.
            LaunchedEffect(settings != null) {
                if (settings != null && settings.pinHash.isEmpty()) locked = false
            }
            HijriTheme(
                mode = settings?.themeMode ?: "system",
                palette = Palette.entries.firstOrNull { it.name == settings?.palette } ?: Palette.ZAMRUD,
                dynamic = settings?.dynamicColor ?: false,
            ) {
                CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
                Surface(Modifier.fillMaxSize()) {
                    if (ui != null) {
                        if (ui.settings.onboarded) MainScreen(ui, viewModel) else OnboardingScreen(ui, viewModel)
                        if (locked && ui.settings.pinHash.isNotEmpty()) {
                            LockScreen(ui.settings.pinHash, { moveTaskToBack(true) }) { locked = false }
                        }
                    }
                }
                }
            }
        }
    }
}
