package com.nuvio.app.features.settings

import platform.Foundation.NSUserDefaults

internal actual object NuvioPlusSettingsStorage {
    private const val KEY_VOLUME_HAPTIC_AT_100 = "nuvio_plus_volume_haptic_at_100"
    private const val KEY_PASSTHROUGH_BOOST_HINT = "nuvio_plus_passthrough_boost_hint"
    private const val KEY_MAX_VOLUME_BOOST_PERCENT = "nuvio_plus_max_volume_boost_percent"
    private const val KEY_SHOW_NIGHT_MODE_QUICK_TOGGLE = "nuvio_plus_show_night_mode_quick_toggle"
    private const val KEY_INSTANT_APP_EXIT = "nuvio_plus_instant_app_exit"
    private const val KEY_SMART_REWIND_ON_RESUME = "nuvio_plus_smart_rewind_on_resume"
    private const val KEY_SMART_REWIND_SECONDS = "nuvio_plus_smart_rewind_seconds"
    private const val KEY_SHOW_PLAYBACK_STATS_OVERLAY = "nuvio_plus_show_playback_stats_overlay"

    actual fun load(): NuvioPlusSettingsUiState {
        val defaults = NSUserDefaults.standardUserDefaults
        fun boolOrDefault(key: String, default: Boolean): Boolean =
            if (defaults.objectForKey(key) != null) defaults.boolForKey(key) else default

        val rawBoost = if (defaults.objectForKey(KEY_MAX_VOLUME_BOOST_PERCENT) != null) {
            defaults.integerForKey(KEY_MAX_VOLUME_BOOST_PERCENT).toInt()
        } else {
            200
        }
        val rawRewind = if (defaults.objectForKey(KEY_SMART_REWIND_SECONDS) != null) {
            defaults.integerForKey(KEY_SMART_REWIND_SECONDS).toInt()
        } else {
            3
        }
        return NuvioPlusSettingsUiState(
            volumeHapticAt100 = boolOrDefault(KEY_VOLUME_HAPTIC_AT_100, true),
            passthroughBoostHintEnabled = boolOrDefault(KEY_PASSTHROUGH_BOOST_HINT, true),
            maxVolumeBoostPercent = if (rawBoost in listOf(100, 150, 200)) rawBoost else 200,
            showNightModeQuickToggle = boolOrDefault(KEY_SHOW_NIGHT_MODE_QUICK_TOGGLE, true),
            instantAppExit = boolOrDefault(KEY_INSTANT_APP_EXIT, false),
            smartRewindOnResume = boolOrDefault(KEY_SMART_REWIND_ON_RESUME, false),
            smartRewindSeconds = if (rawRewind in listOf(2, 3, 5)) rawRewind else 3,
            showPlaybackStatsOverlay = boolOrDefault(KEY_SHOW_PLAYBACK_STATS_OVERLAY, false),
        )
    }

    actual fun save(state: NuvioPlusSettingsUiState) {
        val defaults = NSUserDefaults.standardUserDefaults
        defaults.setBool(state.volumeHapticAt100, forKey = KEY_VOLUME_HAPTIC_AT_100)
        defaults.setBool(state.passthroughBoostHintEnabled, forKey = KEY_PASSTHROUGH_BOOST_HINT)
        defaults.setInteger(state.maxVolumeBoostPercent.toLong(), forKey = KEY_MAX_VOLUME_BOOST_PERCENT)
        defaults.setBool(state.showNightModeQuickToggle, forKey = KEY_SHOW_NIGHT_MODE_QUICK_TOGGLE)
        defaults.setBool(state.instantAppExit, forKey = KEY_INSTANT_APP_EXIT)
        defaults.setBool(state.smartRewindOnResume, forKey = KEY_SMART_REWIND_ON_RESUME)
        defaults.setInteger(state.smartRewindSeconds.toLong(), forKey = KEY_SMART_REWIND_SECONDS)
        defaults.setBool(state.showPlaybackStatsOverlay, forKey = KEY_SHOW_PLAYBACK_STATS_OVERLAY)
    }
}
