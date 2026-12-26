package com.nuvio.app.features.settings

import android.content.Context
import android.content.SharedPreferences

internal actual object NuvioPlusSettingsStorage {
    private const val PREFERENCES_NAME = "nuvio_plus_settings"
    private const val KEY_VOLUME_HAPTIC_AT_100 = "volume_haptic_at_100"
    private const val KEY_PASSTHROUGH_BOOST_HINT = "passthrough_boost_hint"
    private const val KEY_MAX_VOLUME_BOOST_PERCENT = "max_volume_boost_percent"
    private const val KEY_SHOW_NIGHT_MODE_QUICK_TOGGLE = "show_night_mode_quick_toggle"
    private const val KEY_INSTANT_APP_EXIT = "instant_app_exit"
    private const val KEY_SMART_REWIND_ON_RESUME = "smart_rewind_on_resume"
    private const val KEY_SMART_REWIND_SECONDS = "smart_rewind_seconds"
    private const val KEY_SHOW_PLAYBACK_STATS_OVERLAY = "show_playback_stats_overlay"

    private var preferences: SharedPreferences? = null

    fun initialize(context: Context) {
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    actual fun load(): NuvioPlusSettingsUiState {
        val prefs = preferences ?: return NuvioPlusSettingsUiState()
        val rawBoost = prefs.getInt(KEY_MAX_VOLUME_BOOST_PERCENT, 200)
        val rawRewind = prefs.getInt(KEY_SMART_REWIND_SECONDS, 3)
        return NuvioPlusSettingsUiState(
            volumeHapticAt100 = prefs.getBoolean(KEY_VOLUME_HAPTIC_AT_100, true),
            passthroughBoostHintEnabled = prefs.getBoolean(KEY_PASSTHROUGH_BOOST_HINT, true),
            maxVolumeBoostPercent = if (rawBoost in listOf(100, 150, 200)) rawBoost else 200,
            showNightModeQuickToggle = prefs.getBoolean(KEY_SHOW_NIGHT_MODE_QUICK_TOGGLE, true),
            instantAppExit = prefs.getBoolean(KEY_INSTANT_APP_EXIT, false),
            smartRewindOnResume = prefs.getBoolean(KEY_SMART_REWIND_ON_RESUME, false),
            smartRewindSeconds = if (rawRewind in listOf(2, 3, 5)) rawRewind else 3,
            showPlaybackStatsOverlay = prefs.getBoolean(KEY_SHOW_PLAYBACK_STATS_OVERLAY, false),
        )
    }

    actual fun save(state: NuvioPlusSettingsUiState) {
        preferences
            ?.edit()
            ?.putBoolean(KEY_VOLUME_HAPTIC_AT_100, state.volumeHapticAt100)
            ?.putBoolean(KEY_PASSTHROUGH_BOOST_HINT, state.passthroughBoostHintEnabled)
            ?.putInt(KEY_MAX_VOLUME_BOOST_PERCENT, state.maxVolumeBoostPercent)
            ?.putBoolean(KEY_SHOW_NIGHT_MODE_QUICK_TOGGLE, state.showNightModeQuickToggle)
            ?.putBoolean(KEY_INSTANT_APP_EXIT, state.instantAppExit)
            ?.putBoolean(KEY_SMART_REWIND_ON_RESUME, state.smartRewindOnResume)
            ?.putInt(KEY_SMART_REWIND_SECONDS, state.smartRewindSeconds)
            ?.putBoolean(KEY_SHOW_PLAYBACK_STATS_OVERLAY, state.showPlaybackStatsOverlay)
            ?.apply()
    }
}
