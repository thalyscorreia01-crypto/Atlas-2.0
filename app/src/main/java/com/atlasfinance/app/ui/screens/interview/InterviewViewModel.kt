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

    init {
        viewModelScope.launch {
            val json = settings.interviewJson.first()
            if (json.isNotBlank()) {
                runCatching {
                    gson.fromJson(json, InterviewAnswers::class.java)
                }.getOrNull()?.let { saved ->
                    // Gson ignora defaults: listas podem vir nulas.
                    _answers.value = saved.copy(
                        extraIncomeLabel = (saved.extraIncomeLabel as String?)
                            ?: "Outras entradas",
                        reduceHabits = saved.reduceHabits ?: emptyList(),
                        receivedThisMonth = saved.receivedThisMonth ?: emptyList(),
                        goalName = (saved.goalName as String?) ?: "",
                        feeling = (saved.feeling as String?) ?: "",
                        improveFocus = (saved.improveFocus as String?) ?: ""
                    )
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
            val summary = "Retrato da entrevista inicial: entra " +
                "${Money.formatBrl(p.income)}/mês, essencial " +
                "${Money.formatBrl(p.essential)}, alimentação fora " +
                "${Money.formatBrl(p.foodOut)}, hábitos " +
                "${Money.formatBrl(p.habits)}, sobra " +
                "${Money.formatBrl(p.leftover)}. " +
                if (current.hasGoal && current.goalTarget > 0) {
                    "Meta: ${current.goalName} de " +
                        "${Money.formatBrl(current.goalTarget)}, já guardou " +
                        "${Money.formatBrl(current.goalSaved)}. "
                } else {
                    ""
                } +
                "Como se sente: ${current.feeling.ifBlank { "não disse" }}."
            val result = app.aiService.sendMessage(
                "Escreva uma boas-vindas curta (3-4 frases) para quem " +
                    "acabou de responder a entrevista inicial do Atlas, " +
                    "usando só os números do contexto, sem julgamento " +
                    "sobre hábitos e com um próximo passo concreto.",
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
                val current = _answers.value
                settings.setInterviewJson(gson.toJson(current))
                repo.syncInterview(current, applyBudgets, applyGoal)
                // A planilha já nasce montada a partir da entrevista.
                settings.setSpreadsheetJson(
                    gson.toJson(InterviewLogic.toSpreadsheet(current))
                )
                settings.setInitialBalance(current.initialBalance)
                settings.setSpreadsheetDone(true)
                settings.setInterviewDone(true)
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
