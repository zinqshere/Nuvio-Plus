package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.player.AndroidPlaybackEngine
import com.nuvio.app.features.player.AudioLanguageOption
import com.nuvio.app.features.player.AudioOutputChannels
import com.nuvio.app.features.player.AvailableLanguageOptions
import com.nuvio.app.features.player.IosAudioOutputMode
import com.nuvio.app.features.player.NightMode
import com.nuvio.app.features.player.PlayerSettingsRepository
import com.nuvio.app.features.player.effectiveDownmixEnabled
import com.nuvio.app.features.player.languageLabelForCode
import com.nuvio.app.isIos
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import com.nuvio.app.features.player.PlayerSettingsUiState

@Composable
internal fun PlaybackAudioSettings(
    isTablet: Boolean,
    settings: PlayerSettingsUiState,
) {
    val plusSettings by remember {
        NuvioPlusSettingsRepository.ensureLoaded()
        NuvioPlusSettingsRepository.state
    }.collectAsStateWithLifecycle()
    var showPreferredAudioDialog by remember { mutableStateOf(false) }
    var showSecondaryAudioDialog by remember { mutableStateOf(false) }
    var showIosAudioOutputDialog by remember { mutableStateOf(false) }
    var showDownmixChannelsDialog by remember { mutableStateOf(false) }
    var showNightModeDialog by remember { mutableStateOf(false) }
    var showVolumeBoostLimitDialog by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(if (isTablet) 18.dp else 12.dp)) {
        SettingsSection(
            title = stringResource(Res.string.settings_playback_page_audio),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.settings_playback_preferred_audio_language),
                    description = when (settings.preferredAudioLanguage) {
                        AudioLanguageOption.DEFAULT -> stringResource(Res.string.settings_playback_option_default)
                        AudioLanguageOption.DEVICE -> stringResource(Res.string.settings_playback_option_device_language)
                        AudioLanguageOption.ORIGINAL -> stringResource(Res.string.settings_playback_option_original)
                        else -> languageLabelForCode(settings.preferredAudioLanguage)
                    },
                    enabled = !settings.externalPlayerEnabled,
                    isTablet = isTablet,
                    onClick = { showPreferredAudioDialog = true },
                )
                SettingsGroupDivider(isTablet = isTablet)
                SettingsNavigationRow(
                    title = stringResource(Res.string.settings_playback_secondary_audio_language),
                    description = languageLabelForCode(settings.secondaryPreferredAudioLanguage),
                    enabled = !settings.externalPlayerEnabled,
                    isTablet = isTablet,
                    onClick = { showSecondaryAudioDialog = true },
                )
                if (!isIos) {
                    SettingsGroupDivider(isTablet = isTablet)
                    // The night mode processor sits in ExoPlayer's audio sink.
                    SettingsNavigationRow(
                        title = stringResource(Res.string.settings_playback_night_mode),
                        description = stringResource(Res.string.settings_playback_night_mode_description),
                        enabled = !settings.externalPlayerEnabled &&
                            settings.androidPlaybackEngine != AndroidPlaybackEngine.Libmpv,
                        isTablet = isTablet,
                        trailingContent = {
                            Text(
                                text = nightModeLabel(settings.nightMode),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.nuvio.colors.textSecondary,
                            )
                        },
                        onClick = { showNightModeDialog = true },
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_playback_remember_audio_delay),
                        description = stringResource(Res.string.settings_playback_remember_audio_delay_description),
                        checked = settings.rememberAudioDelayPerDevice,
                        enabled = !settings.externalPlayerEnabled,
                        isTablet = isTablet,
                        onCheckedChange = PlayerSettingsRepository::setRememberAudioDelayPerDevice,
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsNavigationRow(
                        title = "Volume boost limit",
                        description = "Maximum volume allowed when dragging the volume gesture above 100%.",
                        enabled = !settings.externalPlayerEnabled,
                        isTablet = isTablet,
                        trailingContent = {
                            Text(
                                text = "${plusSettings.maxVolumeBoostPercent}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.nuvio.colors.textSecondary,
                            )
                        },
                        onClick = { showVolumeBoostLimitDialog = true },
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = "Haptic tick at 100% volume",
                        description = "Play a subtle vibration when crossing between hardware volume and software boost.",
                        checked = plusSettings.volumeHapticAt100,
                        enabled = !settings.externalPlayerEnabled && plusSettings.maxVolumeBoostPercent > 100,
                        isTablet = isTablet,
                        onCheckedChange = NuvioPlusSettingsRepository::setVolumeHapticAt100,
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = "Passthrough boost hint",
                        description = "Show a brief hint when boosting volume above 100% on encoded passthrough audio.",
                        checked = plusSettings.passthroughBoostHintEnabled,
                        enabled = !settings.externalPlayerEnabled && plusSettings.maxVolumeBoostPercent > 100,
                        isTablet = isTablet,
                        onCheckedChange = NuvioPlusSettingsRepository::setPassthroughBoostHintEnabled,
                    )
                    SettingsGroupDivider(isTablet = isTablet)
                    SettingsSwitchRow(
                        title = "Night mode quick toggle",
                        description = "Show the Night Mode / Dialogue Boost selector in the player's Audio modal.",
                        checked = plusSettings.showNightModeQuickToggle,
                        enabled = !settings.externalPlayerEnabled &&
                            settings.androidPlaybackEngine != AndroidPlaybackEngine.Libmpv,
                        isTablet = isTablet,
                        onCheckedChange = NuvioPlusSettingsRepository::setShowNightModeQuickToggle,
                    )
                }
            }
        }

        if (!isIos) {
            // The downmix runs in the app's FFmpeg decoder, which ExoPlayer only prefers with that decoder priority.
            val downmixAvailable = !settings.externalPlayerEnabled &&
                settings.androidPlaybackEngine != AndroidPlaybackEngine.Libmpv &&
                settings.decoderPriority == 2
            SettingsSection(
                title = stringResource(Res.string.settings_playback_downmix_section),
                isTablet = isTablet,
            ) {
                SettingsGroup(isTablet = isTablet) {
                    SettingsSwitchRow(
                        title = stringResource(Res.string.settings_playback_downmix),
                        description = stringResource(Res.string.settings_playback_downmix_description),
                        checked = settings.effectiveDownmixEnabled,
                        enabled = downmixAvailable,
                        isTablet = isTablet,
                        onCheckedChange = PlayerSettingsRepository::setDownmixEnabled,
                    )
                    if (settings.effectiveDownmixEnabled) {
                        SettingsGroupDivider(isTablet = isTablet)
                        SettingsNavigationRow(
                            title = stringResource(Res.string.settings_playback_downmix_channels),
                            description = settings.audioOutputChannels.settingValue,
                            enabled = downmixAvailable,
                            isTablet = isTablet,
                            onClick = { showDownmixChannelsDialog = true },
                        )
                        SettingsGroupDivider(isTablet = isTablet)
                        SettingsSwitchRow(
                            title = stringResource(Res.string.settings_playback_downmix_maintain_volume),
                            description = stringResource(Res.string.settings_playback_downmix_maintain_volume_description),
                            checked = settings.maintainOriginalAudioOnDownmix,
                            enabled = downmixAvailable,
                            isTablet = isTablet,
                            onCheckedChange = PlayerSettingsRepository::setMaintainOriginalAudioOnDownmix,
                        )
                    }
                }
            }
        }

        if (isIos) {
            SettingsSection(
                title = stringResource(Res.string.settings_playback_ios_audio_output_section),
                isTablet = isTablet,
            ) {
                SettingsGroup(isTablet = isTablet) {
                    SettingsNavigationRow(
                        title = stringResource(Res.string.settings_playback_ios_audio_output),
                        description = settings.iosAudioOutputMode.label,
                        isTablet = isTablet,
                        onClick = { showIosAudioOutputDialog = true },
                    )
                }
            }
        }
    }

    if (showDownmixChannelsDialog) {
        SettingsChoiceDialog(
            title = stringResource(Res.string.settings_playback_downmix_channels),
            options = AudioOutputChannels.entries,
            selected = settings.audioOutputChannels,
            label = { it.settingValue },
            onSelect = {
                PlayerSettingsRepository.setAudioOutputChannels(it)
                showDownmixChannelsDialog = false
            },
            onDismiss = { showDownmixChannelsDialog = false },
        )
    }

    if (showNightModeDialog) {
        SettingsChoiceDialog(
            title = stringResource(Res.string.settings_playback_night_mode),
            options = NightMode.entries,
            selected = settings.nightMode,
            label = { nightModeLabel(it) },
            description = {
                when (it) {
                    NightMode.OFF -> null
                    NightMode.LIGHT -> stringResource(Res.string.settings_playback_night_mode_light_desc)
                    NightMode.MEDIUM -> stringResource(Res.string.settings_playback_night_mode_medium_desc)
                    NightMode.STRONG -> stringResource(Res.string.settings_playback_night_mode_strong_desc)
                }
            },
            onSelect = {
                PlayerSettingsRepository.setNightMode(it)
                showNightModeDialog = false
            },
            onDismiss = { showNightModeDialog = false },
        )
    }

    if (showPreferredAudioDialog) {
        val originalHint = stringResource(Res.string.settings_playback_option_original_hint)
        LanguageSelectionDialog(
            title = stringResource(Res.string.settings_playback_preferred_audio_language),
            options = listOf(
                LanguageSelectionOption(AudioLanguageOption.DEFAULT, stringResource(Res.string.settings_playback_option_default)),
                LanguageSelectionOption(AudioLanguageOption.DEVICE, stringResource(Res.string.settings_playback_option_device_language)),
                LanguageSelectionOption(AudioLanguageOption.ORIGINAL, stringResource(Res.string.settings_playback_option_original), description = originalHint),
            ) + AvailableLanguageOptions.map { option ->
                LanguageSelectionOption(option.code, stringResource(option.labelRes))
            },
            selectedValue = settings.preferredAudioLanguage,
            onSelect = { value ->
                PlayerSettingsRepository.setPreferredAudioLanguage(value ?: AudioLanguageOption.DEVICE)
                showPreferredAudioDialog = false
            },
            onDismiss = { showPreferredAudioDialog = false },
        )
    }

    if (showSecondaryAudioDialog) {
        val originalHint = stringResource(Res.string.settings_playback_option_original_hint)
        LanguageSelectionDialog(
            title = stringResource(Res.string.settings_playback_secondary_audio_language),
            options = listOf(
                LanguageSelectionOption(null, stringResource(Res.string.settings_playback_option_none)),
                LanguageSelectionOption(AudioLanguageOption.ORIGINAL, stringResource(Res.string.settings_playback_option_original), description = originalHint),
            ) + AvailableLanguageOptions.map { option ->
                LanguageSelectionOption(option.code, stringResource(option.labelRes))
            },
            selectedValue = settings.secondaryPreferredAudioLanguage,
            onSelect = { value ->
                PlayerSettingsRepository.setSecondaryPreferredAudioLanguage(value)
                showSecondaryAudioDialog = false
            },
            onDismiss = { showSecondaryAudioDialog = false },
        )
    }

    if (showIosAudioOutputDialog) {
        SettingsChoiceDialog(
            title = stringResource(Res.string.settings_playback_ios_audio_output_dialog),
            options = IosAudioOutputMode.selectableEntries,
            selected = settings.iosAudioOutputMode,
            label = { it.label },
            description = {
                when (it) {
                    IosAudioOutputMode.Auto -> stringResource(Res.string.settings_playback_ios_audio_output_auto_desc)
                    IosAudioOutputMode.AvFoundation -> stringResource(Res.string.settings_playback_ios_audio_output_avfoundation_desc)
                    IosAudioOutputMode.AudioUnit -> stringResource(Res.string.settings_playback_ios_audio_output_audiounit_desc)
                }
            },
            onSelect = {
                PlayerSettingsRepository.setIosAudioOutputMode(it)
                showIosAudioOutputDialog = false
            },
            onDismiss = { showIosAudioOutputDialog = false },
        )
    }

    if (showVolumeBoostLimitDialog) {
        SettingsChoiceDialog(
            title = "Volume boost limit",
            options = NuvioPlusSettingsRepository.allowedVolumeBoostPercents,
            selected = plusSettings.maxVolumeBoostPercent,
            label = { "$it%" },
            description = { percent ->
                when (percent) {
                    100 -> "Disable software volume boost above system maximum."
                    150 -> "Allow boosting up to 150% (1.5x linear gain)."
                    else -> "Allow boosting up to 200% (2.0x linear gain)."
                }
            },
            onSelect = { percent ->
                NuvioPlusSettingsRepository.setMaxVolumeBoostPercent(percent)
                showVolumeBoostLimitDialog = false
            },
            onDismiss = { showVolumeBoostLimitDialog = false },
        )
    }
}

@Composable
private fun nightModeLabel(mode: NightMode): String = when (mode) {
    NightMode.OFF -> stringResource(Res.string.settings_playback_night_mode_off)
    NightMode.LIGHT -> stringResource(Res.string.settings_playback_night_mode_light)
    NightMode.MEDIUM -> stringResource(Res.string.settings_playback_night_mode_medium)
    NightMode.STRONG -> stringResource(Res.string.settings_playback_night_mode_strong)
}
