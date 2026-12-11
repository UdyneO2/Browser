package com.udyneos.browser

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.udyneos.browser.ui.BrowserScreen
import com.udyneos.browser.ui.DownloadsScreen
import com.udyneos.browser.ui.ExtensionsScreen
import com.udyneos.browser.ui.LibraryScreen
import com.udyneos.browser.ui.SettingsScreen
import com.udyneos.browser.ui.TabsScreen
import com.udyneos.browser.ui.UdyTheme

enum class Screen { Browser, Tabs, Downloads, Library, Settings, Extensions }

class MainActivity : ComponentActivity() {
    private lateinit var tabs: TabManager
    private var screen by mutableStateOf(Screen.Browser)

    private val installPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            Thread {
                val r = Engine.extensions.install(uri)
                runOnUiThread { tabs.message = r.fold({ "Installed ${it.name}" }, { "Install failed: " + (it.message ?: "invalid file") }) }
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
                else -> finish()
            }
        }
        val back = { screen = Screen.Browser }
        when (screen) {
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
}
