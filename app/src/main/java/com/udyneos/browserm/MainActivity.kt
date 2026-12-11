package com.udyneos.browserm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.udyneos.browserm.ui.BrowserScreen
import com.udyneos.browserm.ui.DownloadsScreen
import com.udyneos.browserm.ui.ExitDialog
import com.udyneos.browserm.ui.ExtensionsScreen
import com.udyneos.browserm.ui.LibraryScreen
import com.udyneos.browserm.ui.SettingsScreen
import com.udyneos.browserm.ui.TabsScreen
import com.udyneos.browserm.ui.UdyTheme

enum class Screen { Browser, Tabs, Downloads, Library, Settings, Extensions }

class MainActivity : ComponentActivity() {
    private lateinit var tabs: TabManager
    private var screen by mutableStateOf(Screen.Browser)
    private var exitNote by mutableStateOf<String?>(null)

    private val installPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            Thread {
                val r = Engine.extensions.install(uri)
                runOnUiThread { tabs.message = r.fold({ "${it.name} terpasang" }, { "Pemasangan gagal: " + (it.message ?: "berkas tidak valid") }) }
            }.start()
        }
    }

    private val fileChooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        tabs.fileResult(it.resultCode, it.data)
    }

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        tabs = TabManager(this)
        tabs.launchChooser = { fileChooser.launch(it) }
        val restored = tabs.restore()
        val start = intent?.data?.toString()
        if (start != null) tabs.newTab(start) else if (!restored) tabs.newTab()
        if (intent?.getStringExtra("screen") == "downloads") screen = Screen.Downloads
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { UdyTheme { Root() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val url = intent.data?.toString()
        if (url != null) tabs.newTab(url)
        screen = if (intent.getStringExtra("screen") == "downloads") Screen.Downloads else Screen.Browser
    }

    @Composable
    private fun Root() {
        BackHandler {
            val t = tabs.current
            when {
                tabs.customView != null -> tabs.hideCustomView()
                tabs.popup != null -> tabs.popup = null
                screen != Screen.Browser -> screen = Screen.Browser
                t != null && t.web.canGoBack() -> t.web.goBack()
                tabs.tabs.size > 1 && t != null -> tabs.close(t.id)
                Engine.prefs.confirmExit -> exitNote = exitNoteText()
                else -> finish()
            }
        }
        val back = { screen = Screen.Browser }
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                val ms = com.udyneos.browserm.ui.dur(240)
                if (initialState == Screen.Tabs || targetState == Screen.Tabs) {
                    // Tab overview: the page zooms out into the grid and back.
                    val opening = targetState == Screen.Tabs
                    (fadeIn(tween(ms)) + scaleIn(tween(ms), initialScale = if (opening) 1.06f else 0.92f)) togetherWith
                        (fadeOut(tween((ms - 60).coerceAtLeast(0))) + scaleOut(tween(ms), targetScale = if (opening) 0.92f else 1.06f))
                } else if (targetState == Screen.Browser) {
                    // Leaving a page of the app: it slides away to the right.
                    (slideInHorizontally(tween(ms)) { -it / 4 } + fadeIn(tween(ms))) togetherWith
                        (slideOutHorizontally(tween(ms)) { it } + fadeOut(tween((ms - 40).coerceAtLeast(0))))
                } else {
                    (slideInHorizontally(tween(ms)) { it } + fadeIn(tween((ms - 40).coerceAtLeast(0)))) togetherWith
                        (slideOutHorizontally(tween(ms)) { -it / 4 } + fadeOut(tween((ms - 40).coerceAtLeast(0))))
                }
            },
            label = "screen",
        ) { s ->
            when (s) {
                Screen.Browser -> BrowserScreen(tabs) { screen = it }
                Screen.Tabs -> TabsScreen(tabs, back)
                Screen.Downloads -> DownloadsScreen(back)
                Screen.Library -> LibraryScreen(tabs, back)
                Screen.Settings -> SettingsScreen(tabs, back)
                Screen.Extensions -> ExtensionsScreen(tabs, back) {
                    installPicker.launch(arrayOf("application/zip", "application/x-chrome-extension", "application/octet-stream"))
                }
            }
        }
        exitNote?.let { note ->
            ExitDialog(note, onExit = { exitNote = null; finish() }, onStay = { exitNote = null })
        }
    }

    private fun exitNoteText(): String {
        val running = try {
            Engine.core.downloadList().count { it.status == "running" || it.status == "queued" }
        } catch (_: Exception) {
            0
        }
        val parts = ArrayList<String>()
        if (running > 0) parts.add(if (running == 1) "Satu unduhan masih berjalan." else "$running unduhan masih berjalan.")
        if (tabs.tabs.any { it.isPrivate }) parts.add("Tab privat akan ditutup dan dihapus.")
        if (tabs.tabs.any { !it.isPrivate && it.url.startsWith("http") }) parts.add("Tab lainnya akan ada lagi saat Anda membuka app.")
        return if (parts.isEmpty()) "Aplikasi akan ditutup." else parts.joinToString(" ")
    }
}
