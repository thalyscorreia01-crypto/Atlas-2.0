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

    // Inicial vazio: usar o padrão como initial sobrescrevia o valor
    // customizado salvo quando ele chegava depois.
    val apiBaseUrl = settings.apiBaseUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val aiModel = settings.aiModel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val simpleMode = settings.simpleMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setSimpleMode(enabled: Boolean) {
        viewModelScope.launch { settings.setSimpleMode(enabled) }
    }

    val voiceInterviewEnabled = settings.voiceInterviewEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setVoiceInterview(enabled: Boolean) {
        viewModelScope.launch { settings.setVoiceInterview(enabled) }
    }

    val ttsVoiceName = settings.ttsVoiceName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    fun setTtsVoiceName(name: String) {
        viewModelScope.launch { settings.setTtsVoiceName(name) }
    }

    val premiumInterest = settings.premiumInterest
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setPremiumInterest(interested: Boolean) {
        viewModelScope.launch { settings.setPremiumInterest(interested) }
    }

    val initialBalance = settings.initialBalance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun setInitialBalance(value: Double) {
        viewModelScope.launch { settings.setInitialBalance(value) }
    }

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
        aiService.configure(
            baseUrl = settings.apiBaseUrl.first(),
            apiKey = settings.apiKey.first(),
            model = settings.aiModel.first()
        )
    }

    val billRemindersEnabled = settings.billRemindersEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setBillReminders(enabled: Boolean) {
        viewModelScope.launch { settings.setBillReminders(enabled) }
    }

    // --- Automação (1.2.0) ---
    val autoCategorizeEnabled = settings.autoCategorizeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val autoWeeklyReportEnabled = settings.autoWeeklyReportEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val proactiveAlertsEnabled = settings.proactiveAlertsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val monthCloseEnabled = settings.monthCloseEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setAutoCategorize(enabled: Boolean) {
        viewModelScope.launch { settings.setAutoCategorize(enabled) }
    }

    fun setAutoWeeklyReport(enabled: Boolean) {
        viewModelScope.launch { settings.setAutoWeeklyReport(enabled) }
    }

    fun setProactiveAlerts(enabled: Boolean) {
        viewModelScope.launch { settings.setProactiveAlerts(enabled) }
    }

    // --- Agentes (1.5.0) ---
    val agentChargesEnabled = settings.agentChargesEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val agentFutureEnabled = settings.agentFutureEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val agentPatternEnabled = settings.agentPatternEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setAgentCharges(enabled: Boolean) {
        viewModelScope.launch { settings.setAgentCharges(enabled) }
    }

    fun setAgentFuture(enabled: Boolean) {
        viewModelScope.launch { settings.setAgentFuture(enabled) }
    }

    fun setAgentPattern(enabled: Boolean) {
        viewModelScope.launch { settings.setAgentPattern(enabled) }
    }

    fun setMonthClose(enabled: Boolean) {
        viewModelScope.launch { settings.setMonthClose(enabled) }
    }

    fun setNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setNotificationMonitoring(enabled)
        }
    }
}
