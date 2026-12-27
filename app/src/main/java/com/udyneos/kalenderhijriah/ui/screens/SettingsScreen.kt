package com.udyneos.kalenderhijriah.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.udyneos.kalenderhijriah.BuildConfig
import com.udyneos.kalenderhijriah.data.Release
import com.udyneos.kalenderhijriah.ui.theme.Motion
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.SyncState
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.UpdateState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
fun SettingsScreen(ui: UiState, viewModel: MainViewModel, open: (Int) -> Unit) {
    val s = ui.settings
    val sync by viewModel.sync.collectAsStateWithLifecycle()
    val update by viewModel.update.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val askNotification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.change { it.copy(reminders = granted) }
    }

    val systemDark = isSystemInDarkTheme()
    val dark = s.themeMode == "dark" || (s.themeMode == "system" && systemDark)

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Pengaturan", style = MaterialTheme.typography.headlineMedium)

        var release by remember { mutableStateOf<Release?>(null) }
        (update as? UpdateState.Available)?.let { release = it.release }
        NaturalCard(Modifier.animateContentSize(Motion.main())) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(AppIcons.Download)
                Column(Modifier.weight(1f)) {
                    Text("Pembaruan Aplikasi", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Versi terpasang: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when (update) {
                UpdateState.Latest -> Text("Sudah versi terbaru.")
                UpdateState.NoRelease -> Text("Belum ada rilis untuk diunduh.")
                UpdateState.Failed -> Text("Gagal mengecek. Coba lagi sebentar.", color = MaterialTheme.colorScheme.error)
                else -> Unit
            }
            PressButton(viewModel::checkUpdate, Modifier.fillMaxWidth(), update != UpdateState.Checking) {
                if (update == UpdateState.Checking) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(AppIcons.Refresh, null, Modifier.size(16.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(if (update == UpdateState.Checking) "Mengecek…" else "Cek Pembaruan")
            }
            AnimatedVisibility(
                update is UpdateState.Available,
                enter = expandVertically(Motion.main()) + fadeIn(Motion.fade()),
                exit = shrinkVertically(Motion.main()) + fadeOut(Motion.fade()),
            ) {
                release?.let { r ->
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.primaryContainer).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Pembaruan tersedia: ${r.version}", style = MaterialTheme.typography.titleSmall)
                        Text(r.notes.ifBlank { "Belum ada catatan perubahan." }, style = MaterialTheme.typography.bodySmall)
                        PressButton({ context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(r.apkUrl))) }, Modifier.fillMaxWidth()) {
                            Text("Unduh APK")
                        }
                        PressTextButton(viewModel::dismissUpdate) { Text("Nanti saja") }
                    }
                }
            }
        }

        NaturalCard {
            Toggle("Mode Gelap", dark) { on -> viewModel.change { it.copy(themeMode = if (on) "dark" else "light") } }
            PressTextButton({ viewModel.change { it.copy(themeMode = "system") } }, enabled = s.themeMode != "system") {
                Text("Ikuti pengaturan HP")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Koreksi Cepat Hijriah", style = MaterialTheme.typography.titleSmall)
            OffsetStepper(s.offset, viewModel::setOffset)
            PressTextButton({ viewModel.setOffset(0) }, enabled = s.offset != 0) { Text("Kembalikan ke nol") }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            PressTonalButton({ viewModel.change { it.copy(onboarded = false) } }, Modifier.fillMaxWidth()) {
                Icon(AppIcons.Restart, null, Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Buka ulang Setup Page")
            }
        }

        Section("Sinkronisasi") {
            SyncBadge(sync, s.lastSync != 0L)
            val last = if (s.lastSync == 0L) "Belum pernah"
            else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale("id", "ID")).format(Date(s.lastSync))
            Text("Terakhir berhasil: $last")
            if (sync == SyncState.Failed) Text("Gagal tersambung. Cek internet lalu coba lagi.", color = MaterialTheme.colorScheme.error)
            PressButton(viewModel::sync, enabled = sync != SyncState.Running) {
                SyncIcon(sync == SyncState.Running)
                Spacer(Modifier.width(8.dp))
                Text("Sinkronkan sekarang")
            }
            PressTextButton(viewModel::clearCache) { Text("Hapus data tersimpan") }
        }

        Section("Notifikasi") {
            Toggle("Pengingat H-1 hari besar", s.reminders) { on ->
                if (on && Build.VERSION.SDK_INT >= 33) askNotification.launch(Manifest.permission.POST_NOTIFICATIONS)
                else viewModel.change { it.copy(reminders = on) }
            }
        }

        Section("Data & keamanan") {
            PressTonalButton({ open(Route.DATA) }) { Text("Cadangan dan kunci PIN") }
            Text("Widget bisa ditambahkan dari menu widget di layar utama HP.")
        }
    }
}
