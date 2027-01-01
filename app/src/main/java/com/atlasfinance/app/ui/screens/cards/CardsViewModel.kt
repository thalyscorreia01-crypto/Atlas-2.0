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

    fun addCard(name: String, lastFour: String, limit: Double, closingDay: Int, dueDay: Int) {
        viewModelScope.launch {
            repo.insertCard(
                CreditCardEntity(
                    name = name,
                    lastFourDigits = lastFour,
                    limitAmount = limit,
                    availableLimit = limit,
                    currentInvoice = 0.0,
                    closingDay = closingDay,
                    dueDay = dueDay
                )
            )
        }
    }

    fun deleteCard(card: CreditCardEntity) {
        viewModelScope.launch { repo.deleteCard(card) }
    }
}
