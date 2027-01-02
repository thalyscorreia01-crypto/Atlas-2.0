package com.atlasfinance.app.ui.screens.transactions

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TransactionsViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as AtlasApplication).financeRepository

    val transactions = repo.getAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories = repo.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addTransaction(type: String, amount: Double, description: String, category: String) {
        viewModelScope.launch {
            repo.insertTransaction(
                TransactionEntity(
                    type = type,
                    amount = amount,
                    description = description,
                    category = category,
                    date = System.currentTimeMillis()
                )
            )
        }
    }

    fun updateTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            // Editar também confirma: sai da fila de revisão.
            repo.updateTransaction(tx.copy(reviewed = true))
        }
    }

    fun confirmTransaction(tx: TransactionEntity) {
        viewModelScope.launch { repo.confirmTransaction(tx) }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.deleteTransaction(tx)
        }
    }
}
