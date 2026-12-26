package com.nuvio.app.features.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class NuvioPlusSettingsUiState(
    val volumeHapticAt100: Boolean = true,
    val passthroughBoostHintEnabled: Boolean = true,
    val maxVolumeBoostPercent: Int = 200,
    val showNightModeQuickToggle: Boolean = true,
    val instantAppExit: Boolean = false,
    val smartRewindOnResume: Boolean = false,
    val smartRewindSeconds: Int = 3,
    val showPlaybackStatsOverlay: Boolean = false,
) {
    val maxVolumeBoostFraction: Float
        get() = (maxVolumeBoostPercent.coerceIn(100, 200) / 100f)
}

internal object NuvioPlusSettingsRepository {
    val allowedVolumeBoostPercents: List<Int> = listOf(100, 150, 200)
    val allowedSmartRewindSeconds: List<Int> = listOf(2, 3, 5)

    private val _state = MutableStateFlow(NuvioPlusSettingsUiState())
    val state: StateFlow<NuvioPlusSettingsUiState> = _state.asStateFlow()

    private var hasLoaded = false

    fun ensureLoaded() {
        if (hasLoaded) return
        hasLoaded = true
        _state.value = NuvioPlusSettingsStorage.load()
    }

    fun setVolumeHapticAt100(enabled: Boolean) {
        update { it.copy(volumeHapticAt100 = enabled) }
    }

    fun setPassthroughBoostHintEnabled(enabled: Boolean) {
        update { it.copy(passthroughBoostHintEnabled = enabled) }
    }

    fun setMaxVolumeBoostPercent(percent: Int) {
        val coerced = if (percent in allowedVolumeBoostPercents) percent else 200
        update { it.copy(maxVolumeBoostPercent = coerced) }
    }

    fun setShowNightModeQuickToggle(enabled: Boolean) {
        update { it.copy(showNightModeQuickToggle = enabled) }
    }

    fun setInstantAppExit(enabled: Boolean) {
        update { it.copy(instantAppExit = enabled) }
    }

    fun setSmartRewindOnResume(enabled: Boolean) {
        update { it.copy(smartRewindOnResume = enabled) }
    }

    fun setSmartRewindSeconds(seconds: Int) {
        val coerced = if (seconds in allowedSmartRewindSeconds) seconds else 3
        update { it.copy(smartRewindSeconds = coerced) }
    }

    fun setShowPlaybackStatsOverlay(enabled: Boolean) {
        update { it.copy(showPlaybackStatsOverlay = enabled) }
    }

    private fun update(transform: (NuvioPlusSettingsUiState) -> NuvioPlusSettingsUiState) {
        ensureLoaded()
        val next = transform(_state.value)
        if (next == _state.value) return
        _state.value = next
        NuvioPlusSettingsStorage.save(next)
    }
}
