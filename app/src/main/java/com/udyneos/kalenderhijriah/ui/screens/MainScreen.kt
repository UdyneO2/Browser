package com.udyneos.kalenderhijriah.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.Motion
import com.udyneos.kalenderhijriah.ui.theme.pressScale

object Route {
    const val CALENDAR = 1
    const val PRAYER = 2
    const val QURAN = 3
    const val FEATURES = 4
    const val SETTINGS = 5
    const val QIBLA = 6
    const val DUA = 7
    const val TASBIH = 8
    const val CONVERTER = 9
    const val ZAKAT = 10
    const val TRACKER = 11
    const val JOURNAL = 12
    const val CHECKLIST = 13
    const val DATA = 14
    const val MOSQUE = 15
}

@Composable
fun MainScreen(ui: UiState, viewModel: MainViewModel) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val entry by nav.currentBackStackEntryAsState()
    var parent by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(Route.CALENDAR) }
    val current = entry?.destination?.route?.toIntOrNull() ?: Route.CALENDAR
    if (current <= Route.SETTINGS) parent = current

    fun open(target: Int) {
        if (target == Route.MOSQUE) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=masjid+terdekat")))
            } catch (e: ActivityNotFoundException) {
                android.widget.Toast.makeText(context, "Belum ada aplikasi peta di HP ini.", android.widget.Toast.LENGTH_SHORT).show()
            }
            return
        }
        nav.navigate("$target") {
            if (target <= Route.SETTINGS) popUpTo(nav.graph.findStartDestination().id)
            launchSingleTop = true
        }
    }

    val compact = LocalConfiguration.current.screenWidthDp < 600
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { if (compact) BottomNavBar(parent, ::open) },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            if (!compact) SideNavBar(parent, ::open)
            Box(Modifier.weight(1f).fillMaxHeight(), Alignment.TopCenter) {
                NavHost(
                    nav,
                    startDestination = "${Route.CALENDAR}",
                    modifier = Modifier.widthIn(max = 960.dp).fillMaxSize(),
                    enterTransition = { fadeIn(Motion.fade()) + scaleIn(Motion.main(), initialScale = 0.96f) },
                    exitTransition = { fadeOut(Motion.fade()) },
                    popEnterTransition = { fadeIn(Motion.fade()) + scaleIn(Motion.main(), initialScale = 0.96f) },
                    popExitTransition = { fadeOut(Motion.fade()) },
                ) {
                    composable("${Route.CALENDAR}") { CalendarScreen(ui, viewModel) }
                    composable("${Route.PRAYER}") { PrayerScreen(ui, viewModel, ::open) }
                    composable("${Route.QURAN}") { QuranScreen(ui, viewModel) }
                    composable("${Route.FEATURES}") { FeaturesScreen(ui, viewModel, ::open) }
                    composable("${Route.SETTINGS}") { SettingsScreen(ui, viewModel, ::open) }
                    composable("${Route.QIBLA}") { QiblaScreen(ui) }
                    composable("${Route.DUA}") { DuaScreen(ui, viewModel) }
                    composable("${Route.TASBIH}") { TasbihScreen(ui, viewModel) }
                    composable("${Route.CONVERTER}") { ConverterScreen(ui) }
                    composable("${Route.ZAKAT}") { ZakatScreen(ui, viewModel) }
                    composable("${Route.TRACKER}") { TrackerScreen(ui, viewModel) }
                    composable("${Route.JOURNAL}") { JournalScreen(ui, viewModel) }
                    composable("${Route.CHECKLIST}") { ChecklistScreen(ui, viewModel) }
                    composable("${Route.DATA}") { DataScreen(ui, viewModel) }
                }
            }
        }
    }
}
