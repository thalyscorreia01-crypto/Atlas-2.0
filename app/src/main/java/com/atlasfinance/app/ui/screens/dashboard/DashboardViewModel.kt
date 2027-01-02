package com.atlasfinance.app.ui.screens.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.data.local.entity.TransactionEntity
import com.atlasfinance.app.util.Automation
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AtlasApplication
    private val repo = app.financeRepository

    /** Saldo em dinheiro já com o saldo inicial/conferido. */
    val balance: StateFlow<Double> = combine(
        repo.getBalance(), app.settingsRepository.initialBalance
    ) { movement, initial -> movement + initial }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val income: StateFlow<Double> = repo.getTotalIncome()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val expense: StateFlow<Double> = repo.getTotalExpense()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val recentTransactions: StateFlow<List<TransactionEntity>> = repo.getAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgets = repo.getAllBudgets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val goals = repo.getAllGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bills = repo.getAllBills()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cards = repo.getAllCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val simpleMode = app.settingsRepository.simpleMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val initialBalance = app.settingsRepository.initialBalance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    /** IA ligada (chave salva nas Configurações) ou desligada. */
    val aiConfigured = app.settingsRepository.apiKey
        .map { it.isNotBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** 1.5.0: sem card de complemento — entrevista mínima, sem
     * interrogatório. O app aprende pelo uso. */
    val needsInterviewComplement: StateFlow<Boolean> =
        MutableStateFlow(false).asStateFlow()

    /** Marca renda esperada como recebida (um toque, sem duplicar). */
    fun markIncomeReceived(bill: com.atlasfinance.app.data.local.entity.BillEntity) {
        viewModelScope.launch {
            repo.markIncomeReceived(
                bill,
                com.atlasfinance.app.util.Automation
                    .monthKey(System.currentTimeMillis())
            )
        }
    }

    /** Fechamento automático do mês anterior (texto, pode ser vazio). */
    val balanceAnchorLabel = app.settingsRepository.balanceAnchorLabel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    /** Agentes ligados (Vigia de cobranças/futuro/padrão). */
    val enabledAgents = combine(
        app.settingsRepository.agentChargesEnabled,
        app.settingsRepository.agentFutureEnabled,
        app.settingsRepository.agentPatternEnabled
    ) { charges, future, pattern ->
        buildSet {
            if (charges) add(com.atlasfinance.app.util.Agents.CHARGES)
            if (future) add(com.atlasfinance.app.util.Agents.FUTURE)
            if (pattern) add(com.atlasfinance.app.util.Agents.PATTERN)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val dismissedAgents = app.settingsRepository.dismissedAgents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    /** Brasil informal: bico/dinheiro vivo/fiado com um toque. */
    fun quickCash(label: String, amount: Double, income: Boolean) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            repo.insertTransaction(
                TransactionEntity(
                    type = if (income) "INCOME" else "EXPENSE",
                    amount = amount,
                    description = label,
                    category = if (income) "Renda extra" else "Outros",
                    date = System.currentTimeMillis(),
                    notes = "lançamento rápido"
                )
            )
        }
    }

    fun dismissAgent(id: String) {
        viewModelScope.launch { app.settingsRepository.dismissAgent(id) }
    }

    val monthCloseText = app.settingsRepository.monthCloseText
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    /** Confirma um lançamento automático da fila de revisão. */
    fun confirmTransaction(tx: TransactionEntity) {
        viewModelScope.launch { repo.confirmTransaction(tx) }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch { repo.deleteTransaction(tx) }
    }

    /** Atalho de um toque: lança a despesa frequente de novo, hoje. */
    fun quickLaunch(shortcut: Automation.QuickShortcut) {
        viewModelScope.launch {
            repo.insertTransaction(
                TransactionEntity(
                    type = "EXPENSE",
                    amount = shortcut.amount,
                    description = shortcut.description,
                    category = shortcut.category,
                    date = System.currentTimeMillis()
                )
            )
        }
    }

    /** Aporte sugerido na meta (um toque), sem passar do alvo. */
    fun contributeToGoal(suggestion: Automation.GoalSuggestion) {
        viewModelScope.launch {
            val goal = suggestion.goal
            val newAmount = minOf(
                goal.targetAmount,
                goal.currentAmount + suggestion.suggestedAmount
            )
            repo.updateGoal(
                goal.copy(
                    currentAmount = newAmount,
                    isCompleted = newAmount >= goal.targetAmount
                )
            )
        }
    }
}
