package com.atlasfinance.app.ui.screens.reports

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.SharingStarted

class ReportsViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as AtlasApplication).financeRepository

    val income = repo.getTotalIncome()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val expense = repo.getTotalExpense()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val expenseByCategory: StateFlow<List<Pair<String, Double>>> = repo.getAllTransactions()
        .map { list ->
            list.filter { it.type == "EXPENSE" }
                .groupBy { it.category }
                .mapValues { (_, txs) -> txs.sumOf { it.amount } }
                .toList()
                .sortedByDescending { it.second }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
