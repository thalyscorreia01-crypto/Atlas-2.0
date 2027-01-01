package com.atlasfinance.app.ui.screens.planning

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.data.local.entity.DebtEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlanningViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as AtlasApplication).financeRepository

    val goals = repo.getAllGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debts = repo.getAllDebts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addGoal(title: String, target: Double, deadlineMonths: Int? = null) {
        viewModelScope.launch {
            val deadline = deadlineMonths?.takeIf { it > 0 }?.let { months ->
                com.atlasfinance.app.util.FinanceInsights.addMonths(
                    System.currentTimeMillis(), months
                )
            }
            repo.insertGoal(
                GoalEntity(title = title, targetAmount = target, deadline = deadline)
            )
        }
    }

    /** Adiciona um aporte à meta (atualiza o valor guardado). */
    fun addToGoal(goal: GoalEntity, amount: Double) {
        viewModelScope.launch {
            val newAmount = (goal.currentAmount + amount).coerceAtLeast(0.0)
            repo.updateGoal(
                goal.copy(
                    currentAmount = newAmount,
                    isCompleted = newAmount >= goal.targetAmount
                )
            )
        }
    }

    fun deleteGoal(goal: GoalEntity) {
        viewModelScope.launch { repo.deleteGoal(goal) }
    }

    fun addDebt(name: String, total: Double, remaining: Double) {
        viewModelScope.launch {
            repo.insertDebt(DebtEntity(name = name, totalAmount = total, remainingAmount = remaining))
        }
    }

    fun deleteDebt(debt: DebtEntity) {
        viewModelScope.launch { repo.deleteDebt(debt) }
    }
}
