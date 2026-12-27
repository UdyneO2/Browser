package com.udyneos.kalenderhijriah.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.udyneos.kalenderhijriah.App
import com.udyneos.kalenderhijriah.BuildConfig
import com.udyneos.kalenderhijriah.data.Release
import com.udyneos.kalenderhijriah.data.Settings
import com.udyneos.kalenderhijriah.domain.HijriCalculator
import com.udyneos.kalenderhijriah.domain.Rules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SyncState {
    data object Idle : SyncState
    data object Running : SyncState
    data object Done : SyncState
    data object Failed : SyncState
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Latest : UpdateState
    data object NoRelease : UpdateState
    data object Failed : UpdateState
    data class Available(val release: Release) : UpdateState
}

data class UiState(val settings: Settings, val calculator: HijriCalculator)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App

    /** null selama preferensi belum terbaca. */
    val state = combine(app.settings.flow, app.hijri.days) { settings, days ->
        UiState(settings, HijriCalculator(days))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val sync = MutableStateFlow<SyncState>(SyncState.Idle)
    val update = MutableStateFlow<UpdateState>(UpdateState.Idle)

    init { sync() }

    fun change(block: (Settings) -> Settings) {
        viewModelScope.launch { app.settings.update(block) }
    }

    fun setOffset(value: Int) = change { it.copy(offset = Rules.clampOffset(value)) }

    fun sync() {
        if (sync.value == SyncState.Running) return
        sync.value = SyncState.Running
        viewModelScope.launch {
            sync.value = try {
                app.hijri.sync()
                app.settings.update { it.copy(lastSync = System.currentTimeMillis()) }
                SyncState.Done
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SyncState.Failed
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            app.hijri.clear()
            app.settings.update { it.copy(lastSync = 0) }
            sync.value = SyncState.Idle
        }
    }

    fun checkUpdate() {
        update.value = UpdateState.Checking
        viewModelScope.launch {
            update.value = try {
                val release = app.updates.latest()
                when {
                    release == null -> UpdateState.NoRelease
                    Rules.isNewerVersion(release.version, BuildConfig.VERSION_NAME) -> UpdateState.Available(release)
                    else -> UpdateState.Latest
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateState.Failed
            }
        }
    }

    fun dismissUpdate() { update.value = UpdateState.Idle }
}
