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

    fun addGoal(title: String, target: Double) {
        viewModelScope.launch {
            repo.insertGoal(GoalEntity(title = title, targetAmount = target))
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
