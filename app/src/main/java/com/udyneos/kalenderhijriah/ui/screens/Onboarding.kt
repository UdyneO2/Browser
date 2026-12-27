package com.udyneos.kalenderhijriah.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.udyneos.kalenderhijriah.domain.CITIES
import com.udyneos.kalenderhijriah.domain.METHODS
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.SyncState
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.LocalReduceMotion
import com.udyneos.kalenderhijriah.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.absoluteValue

/** Lokasi hanya dipakai untuk mencari kota terdekat, tidak disimpan. */
@SuppressLint("MissingPermission")
private fun nearestCity(context: Context): String? {
    val manager = context.getSystemService(LocationManager::class.java)
    val location = manager.getProviders(true).firstNotNullOfOrNull { manager.getLastKnownLocation(it) } ?: return null
    return CITIES.minByOrNull { abs(it.latitude - location.latitude) + abs(it.longitude - location.longitude) }?.name
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(ui: UiState, viewModel: MainViewModel) {
    val pager = rememberPagerState { 4 }
    val scope = rememberCoroutineScope()
    val step = pager.currentPage
    val reduce = LocalReduceMotion.current
    fun goTo(page: Int) {
        scope.launch { pager.animateScrollToPage(page, animationSpec = Motion.main()) }
    }
    val nudge = if (reduce) null else rememberInfiniteTransition(label = "nudge").animateFloat(
        0f, 3f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "arrow",
    )
    var locationNote by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val sync by viewModel.sync.collectAsStateWithLifecycle()
    val s = ui.settings

    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val city = if (granted) nearestCity(context) else null
        if (city != null) {
            viewModel.change { it.copy(city = city) }
            locationNote = "Kota terdekat: $city"
        } else {
            locationNote = "Lokasi belum terbaca. Pilih kota di bawah, ya."
        }
    }
    val askNotification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.change { it.copy(reminders = granted) }
    }

    BackHandler(step > 0) { goTo(step - 1) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Langkah ${step + 1} dari 4", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) { i ->
                val width by animateDpAsState(if (i == step) 48.dp else 16.dp, Motion.main(), label = "dot")
                Box(
                    Modifier.width(width).height(8.dp).clip(CircleShape)
                        .background(if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }

        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(
                Modifier.fillMaxSize().graphicsLayer {
                    val away = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue
                    alpha = 1f - away.coerceIn(0f, 1f)
                }.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (page) {
                    0 -> {
                        Staggered(0, pager.currentPage == page) {
                            Icon(AppIcons.Crescent, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        Staggered(1, pager.currentPage == page) {
                            Text("Assalamualaikum", style = MaterialTheme.typography.displayMedium)
                        }
                        Staggered(2, pager.currentPage == page) {
                            Text("Di sini kamu bisa melihat tanggal Hijriah, menyesuaikannya dengan hasil rukyat di daerahmu, dan bersiap sebelum hari besar datang.")
                        }
                        Staggered(3, pager.currentPage == page) {
                            Text("Pilih warna yang kamu suka", style = MaterialTheme.typography.titleMedium)
                        }
                        Staggered(4, pager.currentPage == page) {
                            PalettePicker(s.palette) { name -> viewModel.change { it.copy(palette = name, dynamicColor = false) } }
                        }
                    }
                    1 -> {
                        Staggered(0, pager.currentPage == page) {
                            Text("Kamu di mana?", style = MaterialTheme.typography.headlineMedium)
                        }
                        Staggered(1, pager.currentPage == page) {
                            Text("Dipakai untuk menghitung jadwal sholat dan arah kiblat.")
                        }
                        Staggered(2, pager.currentPage == page) {
                            PressOutlinedButton(onClick = { askLocation.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }) {
                                Icon(AppIcons.Location, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Pakai lokasi HP")
                            }
                        }
                        Staggered(3, pager.currentPage == page) {
                            if (locationNote.isNotEmpty()) Text(locationNote, color = MaterialTheme.colorScheme.primary)
                        }
                        Staggered(4, pager.currentPage == page) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CITIES.forEach { (name) ->
                                    PressChip(s.city == name, { viewModel.change { it.copy(city = name) } }, { Text(name) })
                                }
                            }
                        }
                        Staggered(5, pager.currentPage == page) {
                            Text("Metode hisab", style = MaterialTheme.typography.titleMedium)
                        }
                        Staggered(6, pager.currentPage == page) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                METHODS.keys.forEach { m ->
                                    PressChip(s.method == m, { viewModel.change { it.copy(method = m) } }, { Text(m) })
                                }
                            }
                        }
                    }
                    2 -> {
                        Staggered(0, pager.currentPage == page) {
                            Text("Cocokkan tanggalnya", style = MaterialTheme.typography.headlineMedium)
                        }
                        Staggered(1, pager.currentPage == page) {
                            Text(
                                when (sync) {
                                    SyncState.Running -> "Sedang mengambil kalender dari internet…"
                                    SyncState.Done -> "Tersambung. Kalender sudah tersimpan di HP."
                                    SyncState.Failed -> "Belum bisa tersambung. Sementara pakai hitungan HP."
                                    SyncState.Idle -> "Uji dulu sambungan ke server kalender."
                                },
                            )
                        }
                        Staggered(2, pager.currentPage == page) {
                            PressOutlinedButton(onClick = viewModel::sync, enabled = sync != SyncState.Running) { Text("Uji koneksi") }
                        }
                        Staggered(3, pager.currentPage == page) {
                            DualDateCard(ui.calculator.dual(LocalDate.now(), s.offset))
                        }
                        Staggered(4, pager.currentPage == page) {
                            Text("Beda dengan pengumuman di daerahmu? Geser di sini.")
                        }
                        Staggered(5, pager.currentPage == page) {
                            OffsetStepper(s.offset, viewModel::setOffset)
                        }
                    }
                    else -> {
                        Staggered(0, pager.currentPage == page) {
                            Icon(AppIcons.Bell, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                        Staggered(1, pager.currentPage == page) {
                            Text("Mau diingatkan?", style = MaterialTheme.typography.headlineMedium)
                        }
                        Staggered(2, pager.currentPage == page) {
                            Text("Kami kabari sehari sebelum hari besar Islam. Notifikasi adzan belum tersedia.")
                        }
                        Staggered(3, pager.currentPage == page) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Pengingat hari besar", Modifier.weight(1f))
                                Switch(s.reminders, { on ->
                                    if (on && Build.VERSION.SDK_INT >= 33) {
                                        askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.change { it.copy(reminders = on) }
                                    }
                                })
                            }
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (step > 0) PressTextButton({ goTo(step - 1) }) { Text("← Kembali") } else Spacer(Modifier.width(8.dp))
            PressButton({ if (step < 3) goTo(step + 1) else viewModel.change { it.copy(onboarded = true) } }) {
                Text(if (step < 3) "Lanjut" else "Mulai Gunakan")
                if (step < 3) {
                    Spacer(Modifier.width(8.dp))
                    Icon(AppIcons.Next, null, Modifier.graphicsLayer { translationX = (nudge?.value ?: 0f).dp.toPx() })
                }
            }
        }
    }
}

/** Muncul berurutan, jeda 40 ms per elemen. */
@Composable
private fun Staggered(index: Int, shown: Boolean, content: @Composable () -> Unit) {
    val reduce = LocalReduceMotion.current
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(shown) {
        if (shown && !reduce) {
            delay(index * 40L)
            progress.animateTo(1f, Motion.main())
        }
    }
    Box(Modifier.graphicsLayer { alpha = progress.value.coerceIn(0f, 1f); translationY = (1f - progress.value) * 24.dp.toPx() }) {
        content()
    }
}
