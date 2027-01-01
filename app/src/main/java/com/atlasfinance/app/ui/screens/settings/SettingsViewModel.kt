package com.atlasfinance.app.ui.screens.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.data.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = (application as AtlasApplication).settingsRepository
    private val aiService = (application as AtlasApplication).aiService

    val apiKey = settings.apiKey
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val apiBaseUrl = settings.apiBaseUrl
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            SettingsRepository.DEFAULT_BASE_URL
        )

    val aiModel = settings.aiModel
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            SettingsRepository.DEFAULT_MODEL
        )

    val notificationEnabled = settings.notificationMonitoringEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** Salva chave + base URL + modelo de uma vez e reconfigura a IA. */
    fun saveAiConfig(key: String, baseUrl: String, model: String) {
        viewModelScope.launch {
            settings.setApiKey(key)
            settings.setApiBaseUrl(baseUrl)
            settings.setAiModel(model)
            reconfigureAi()
        }
    }

    fun saveApiKey(key: String) {
        viewModelScope.launch {
            settings.setApiKey(key)
            reconfigureAi()
        }
    }

    fun saveApiBaseUrl(url: String) {
        viewModelScope.launch {
            settings.setApiBaseUrl(url)
            reconfigureAi()
        }
    }

    fun saveAiModel(model: String) {
        viewModelScope.launch {
            settings.setAiModel(model)
            reconfigureAi()
        }
    }

    private suspend fun reconfigureAi() {
        val key = settings.apiKey.first()
        if (key.isNotBlank()) {
            aiService.configure(
                baseUrl = settings.apiBaseUrl.first(),
                apiKey = key,
                model = settings.aiModel.first()
            )
        }
    }

    val billRemindersEnabled = settings.billRemindersEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setBillReminders(enabled: Boolean) {
        viewModelScope.launch { settings.setBillReminders(enabled) }
    }

    fun setNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setNotificationMonitoring(enabled)
        }
    }
}
