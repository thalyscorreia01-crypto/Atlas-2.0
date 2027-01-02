package com.atlasfinance.app.ui.screens.ai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.data.local.entity.ChatMessageEntity
import com.atlasfinance.app.data.remote.AiService
import com.atlasfinance.app.data.remote.ChatMessageDto
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class UiMessage(val role: String, val content: String)

class AiChatViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AtlasApplication
    private val financeRepo = app.financeRepository
    private val settingsRepo = app.settingsRepository
    private val aiService = app.aiService
    private val chatDao = app.database.chatMessageDao()

    private val _messages = MutableStateFlow<List<UiMessage>>(emptyList())
    val messages: StateFlow<List<UiMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** IA ligada (chave salva) ou desligada. */
    val aiConfigured: StateFlow<Boolean> = settingsRepo.apiKey
        .map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        viewModelScope.launch {
            chatDao.getAll().collect { entities ->
                _messages.value = entities.map { UiMessage(it.role, it.content) }
            }
        }
        // Configure AI when settings change
        viewModelScope.launch {
            combine(
                settingsRepo.apiKey,
                settingsRepo.apiBaseUrl,
                settingsRepo.aiModel
            ) { key, url, model ->
                Triple(key, url, model)
            }.collect { (key, url, model) ->
                aiService.configure(url, key, model)
            }
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank() || _isLoading.value) return
        viewModelScope.launch {
            _error.value = null
            _isLoading.value = true
            try {
                // Histórico ANTES de inserir: senão a mensagem vai duplicada.
                val history = _messages.value.map {
                    ChatMessageDto(it.role, it.content)
                }
                chatDao.insert(ChatMessageEntity(role = "user", content = text))
                // Build financial context
                val balance = financeRepo.getBalance().first() +
                    settingsRepo.initialBalance.first()
                val income = financeRepo.getTotalIncome().first()
                val expense = financeRepo.getTotalExpense().first()
                val transactions = financeRepo.getAllTransactions().first()
                val debts = financeRepo.getAllDebts().first()
                val cards = financeRepo.getAllCards().first()
                val goals = financeRepo.getAllGoals().first()

                // Conversa simples com dados reais, sem IA: as
                // perguntas mais comuns são respondidas no aparelho,
                // com números conferíveis, mesmo sem chave.
                val localAnswer = com.atlasfinance.app.util.LocalChat
                    .answer(
                        text,
                        transactions,
                        financeRepo.getAllBills().first(),
                        cards,
                        financeRepo.getAllBudgets().first(),
                        settingsRepo.initialBalance.first()
                    )
                if (localAnswer != null &&
                    !aiService.isConfigured()
                ) {
                    chatDao.insert(
                        ChatMessageEntity(
                            role = "assistant", content = localAnswer
                        )
                    )
                    return@launch
                }
                if (localAnswer != null &&
                    com.atlasfinance.app.util.FinanceInsights
                        .normalizeText(text) in
                    com.atlasfinance.app.util.LocalChat.suggestions
                        .map {
                            com.atlasfinance.app.util.FinanceInsights
                                .normalizeText(it)
                        }
                ) {
                    // Pergunta pronta: resposta local exata, sem
                    // gastar a IA nem arriscar número inventado.
                    chatDao.insert(
                        ChatMessageEntity(
                            role = "assistant", content = localAnswer
                        )
                    )
                    return@launch
                }

                val context = AiService.buildFinancialContext(
                    balance, income, expense, transactions, debts, cards, goals
                )

                val result = aiService.sendMessage(text, history, context)

                result.fold(
                    onSuccess = { reply ->
                        chatDao.insert(ChatMessageEntity(role = "assistant", content = reply))
                    },
                    onFailure = { e ->
                        if (localAnswer != null) {
                            // IA falhou: entrega a resposta local
                            // pronta em vez de só mostrar erro.
                            viewModelScope.launch {
                                chatDao.insert(
                                    ChatMessageEntity(
                                        role = "assistant",
                                        content = localAnswer
                                    )
                                )
                            }
                        } else {
                            _error.value = e.message
                                ?: "Erro ao consultar a IA"
                        }
                    }
                )
            } catch (e: Exception) {
                _error.value = e.message ?: "Erro inesperado"
            } finally {
                _isLoading.value = false
            }
        }
    }
}
