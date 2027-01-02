package com.atlasfinance.app.ui.screens.cards

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.data.local.entity.CreditCardEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CardsViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as AtlasApplication).financeRepository

    val cards = repo.getAllCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Cadastra/edita com a situação real: limite, quanto já está
     * gasto (fatura atual) e parcelas futuras comprometidas.
     */
    fun saveCard(
        existing: CreditCardEntity?,
        name: String,
        lastFour: String,
        limit: Double,
        alreadySpent: Double,
        futureTotal: Double,
        futureCount: Int,
        closingDay: Int,
        dueDay: Int
    ) {
        viewModelScope.launch {
            val card = (existing ?: CreditCardEntity(
                name = name, lastFourDigits = lastFour,
                limitAmount = limit, availableLimit = limit,
                closingDay = closingDay, dueDay = dueDay
            )).copy(
                name = name,
                lastFourDigits = lastFour,
                limitAmount = limit,
                currentInvoice = alreadySpent.coerceAtLeast(0.0),
                futureInstallmentsTotal = futureTotal.coerceAtLeast(0.0),
                futureInstallmentsCount = futureCount.coerceAtLeast(0),
                closingDay = closingDay,
                dueDay = dueDay
            )
            if (existing == null) repo.insertCard(card) else repo.updateCard(card)
        }
    }

    fun payInvoice(card: CreditCardEntity, amount: Double) {
        viewModelScope.launch { runCatching { repo.payCardInvoice(card, amount) } }
    }

    fun deleteCard(card: CreditCardEntity) {
        viewModelScope.launch { repo.deleteCard(card) }
    }
}
