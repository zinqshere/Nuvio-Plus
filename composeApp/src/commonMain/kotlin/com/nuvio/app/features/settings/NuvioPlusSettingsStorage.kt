package com.nuvio.app.features.settings

internal expect object NuvioPlusSettingsStorage {
    fun load(): NuvioPlusSettingsUiState
    fun save(state: NuvioPlusSettingsUiState)
}
