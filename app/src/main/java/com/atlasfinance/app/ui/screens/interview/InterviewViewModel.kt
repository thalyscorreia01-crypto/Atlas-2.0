package com.atlasfinance.app.ui.screens.interview

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.util.InterviewAnswers
import com.atlasfinance.app.util.InterviewLogic
import com.atlasfinance.app.util.Money
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class InterviewViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AtlasApplication
    private val repo = app.financeRepository
    private val settings = app.settingsRepository
    private val gson = Gson()

    private val _answers = MutableStateFlow(InterviewAnswers())
    val answers: StateFlow<InterviewAnswers> = _answers.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    /** Texto de boas-vindas: da IA se configurada, senão o local. */
    private val _welcome = MutableStateFlow("")
    val welcome: StateFlow<String> = _welcome.asStateFlow()

    /** IA ligada (chave salva) ou desligada — mostrado na entrevista. */
    val aiConfigured: StateFlow<Boolean> = settings.apiKey
        .let { flow ->
            val state = MutableStateFlow(false)
            viewModelScope.launch {
                flow.collect { state.value = it.isNotBlank() }
            }
            state.asStateFlow()
        }

    /**
     * Quem já fez a entrevista da 1.3.0 só complementa o que falta
     * (comida diária, feira, caminho da meta), sem repetir o resto.
     */
    private val _complementMode = MutableStateFlow(false)
    val complementMode: StateFlow<Boolean> = _complementMode.asStateFlow()

    /** Voz da entrevista ligada/desligada (botão de som e Configurações). */
    val voiceEnabled: StateFlow<Boolean> = settings.voiceInterviewEnabled
        .let { flow ->
            val state = MutableStateFlow(false)
            viewModelScope.launch { flow.collect { state.value = it } }
            state.asStateFlow()
        }

    /** Voz do Atlas escolhida nas Configurações ("" = automática). */
    val ttsVoiceName: StateFlow<String> = settings.ttsVoiceName
        .let { flow ->
            val state = MutableStateFlow("")
            viewModelScope.launch { flow.collect { state.value = it } }
            state.asStateFlow()
        }

    fun setVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setVoiceInterview(enabled) }
    }

    init {
        viewModelScope.launch {
            val json = settings.interviewJson.first()
            if (json.isNotBlank()) {
                runCatching {
                    gson.fromJson(json, InterviewAnswers::class.java)
                }.getOrNull()?.let { saved ->
                    // Gson ignora defaults: listas podem vir nulas.
                    _answers.value = normalize(saved)
                    val hasData = saved.salary > 0 || saved.extraIncome > 0 ||
                        saved.housing > 0 || saved.groceries > 0 ||
                        saved.hasGoal
                    // 1.5.0: quem já fez não refaz nem complementa.
                    _complementMode.value = false
                }
            }
            _loaded.value = true
        }
        // Mantém a IA configurada para o texto de boas-vindas opcional.
        viewModelScope.launch {
            combine(
                settings.apiKey, settings.apiBaseUrl, settings.aiModel
            ) { key, url, model -> Triple(key, url, model) }
                .collect { (key, url, model) ->
                    app.aiService.configure(url, key, model)
                }
        }
    }

    /** Gson ignora defaults: strings/listas novas podem vir nulas. */
    private fun normalize(saved: InterviewAnswers): InterviewAnswers =
        saved.copy(
            extraIncomeLabel = (saved.extraIncomeLabel as String?)
                ?: "Outras entradas",
            reduceHabits = saved.reduceHabits ?: emptyList(),
            receivedThisMonth = saved.receivedThisMonth ?: emptyList(),
            goalName = (saved.goalName as String?) ?: "",
            feeling = (saved.feeling as String?) ?: "",
            improveFocus = (saved.improveFocus as String?) ?: "",
            incomeSource = (saved.incomeSource as String?) ?: "",
            transportMode = (saved.transportMode as String?) ?: "",
            dailyFoodWhere = (saved.dailyFoodWhere as String?) ?: "",
            fairFrequency = (saved.fairFrequency as String?)
                ?: if (saved.groceries > 0) "mensal" else "",
            fairAmount = if (saved.fairAmount > 0) {
                saved.fairAmount
            } else {
                saved.groceries
            },
            fairWhere = (saved.fairWhere as String?) ?: "",
            fairWho = (saved.fairWho as String?) ?: "",
            goalPath = (saved.goalPath as String?) ?: "",
            preferredName = (saved.preferredName as String?) ?: ""
        )

    fun update(answers: InterviewAnswers) {
        _answers.value = answers
    }

    /**
     * Gera o texto de boas-vindas do retrato. Com IA configurada, pede
     * um texto personalizado usando SÓ os números do retrato; sem
     * chave ou em erro, usa o texto local por regras.
     */
    fun refreshWelcome() {
        val current = _answers.value
        _welcome.value = InterviewLogic.welcomeText(current)
        if (!app.aiService.isConfigured()) return
        viewModelScope.launch {
            val p = InterviewLogic.portrait(current)
            val goalSummary = InterviewLogic.goalPathPlan(current)
                ?.summary ?: ""
            val summary = "Retrato da entrevista: entra " +
                "${Money.formatBrl(p.income)}/mês, essencial " +
                "${Money.formatBrl(p.essential)} (feira/mercado " +
                "${Money.formatBrl(p.fair)}), comida de verdade " +
                "${Money.formatBrl(p.dailyFood)}/mês, lanche+delivery " +
                "${Money.formatBrl(p.snacksDelivery)}/mês, hábitos " +
                "${Money.formatBrl(p.habits)}, dia a dia " +
                "${Money.formatBrl(p.lifestyle)}, sobra " +
                "${Money.formatBrl(p.leftover)}. " +
                goalSummary + " " +
                "Como se sente: ${current.feeling.ifBlank { "não disse" }}. " +
                "Foco: ${current.improveFocus.ifBlank { "não disse" }}."
            val result = app.aiService.sendMessage(
                "Comente o retrato financeiro de quem acabou de " +
                    "responder a entrevista do Atlas em 4-5 frases, " +
                    "em linguagem humana: o que chama atenção nos " +
                    "gastos (comida de verdade x lanche, feira, dia a " +
                    "dia), se o caminho da meta faz sentido e um " +
                    "próximo passo concreto. Use só os números do " +
                    "contexto, sem julgamento sobre hábitos/vícios.",
                emptyList(),
                summary
            )
            result.onSuccess { text ->
                if (text.isNotBlank()) _welcome.value = text.trim()
            }
        }
    }

    /**
     * Conclui a entrevista: salva as respostas no aparelho e alimenta
     * planilha/recorrentes/orçamentos/meta sem duplicar.
     */
    fun finish(applyBudgets: Boolean, applyGoal: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            _saving.value = true
            try {
                val current = _answers.value.copy(interviewVersion = 3)
                settings.setInterviewJson(gson.toJson(current))
                repo.syncInterview(current, applyBudgets, applyGoal)
                // A planilha já nasce montada a partir da entrevista.
                settings.setSpreadsheetJson(
                    gson.toJson(InterviewLogic.toSpreadsheet(current))
                )
                // Não destrói saldo conferido pelo extrato.
                if (settings.balanceAnchorLabel.first().isBlank()) {
                    settings.setInitialBalance(current.initialBalance)
                }
                settings.setSpreadsheetDone(true)
                settings.setInterviewDone(true)
                settings.setInterviewVersion(3)
                onDone()
            } finally {
                _saving.value = false
            }
        }
    }

    /** "Fazer depois": entra no app sem responder agora. */
    fun skip(onDone: () -> Unit) {
        viewModelScope.launch {
            settings.setInterviewDone(true)
            onDone()
        }
    }
}
