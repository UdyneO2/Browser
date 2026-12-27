package com.udyneos.kalenderhijriah.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
    const val HOME = 0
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
private fun PopIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected) scale.animateTo(1.12f, Motion.micro())
        scale.animateTo(1f, Motion.micro())
    }
    Icon(icon, null, Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value })
}

@Composable
fun MainScreen(ui: UiState, viewModel: MainViewModel) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val entry by nav.currentBackStackEntryAsState()
    var parent by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(Route.HOME) }
    val current = entry?.destination?.route?.toIntOrNull() ?: Route.HOME
    if (current <= Route.FEATURES) parent = current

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
            if (target <= Route.FEATURES) popUpTo(nav.graph.findStartDestination().id)
            launchSingleTop = true
        }
    }

    val tabs = listOf(
        "Beranda" to AppIcons.Home,
        "Kalender" to AppIcons.Calendar,
        "Sholat" to AppIcons.Mosque,
        "Qur'an" to AppIcons.Book,
        "Fitur" to AppIcons.Grid,
    )
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, (label, icon) ->
                    NavigationBarItem(
                        selected = parent == index,
                        onClick = { open(index) },
                        icon = { PopIcon(icon, parent == index) },
                        label = { Text(label) },
                        modifier = Modifier.pressScale(),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            nav,
            startDestination = "${Route.HOME}",
            modifier = Modifier.fillMaxSize().padding(padding),
            enterTransition = { fadeIn(Motion.fade()) + scaleIn(Motion.main(), initialScale = 0.96f) },
            exitTransition = { fadeOut(Motion.fade()) },
            popEnterTransition = { fadeIn(Motion.fade()) + scaleIn(Motion.main(), initialScale = 0.96f) },
            popExitTransition = { fadeOut(Motion.fade()) },
        ) {
            composable("${Route.HOME}") { HomeScreen(ui, ::open) }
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
