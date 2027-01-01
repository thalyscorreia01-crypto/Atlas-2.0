package com.atlasfinance.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "credit_cards")
data class CreditCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val lastFourDigits: String,
    val limitAmount: Double,
    val currentInvoice: Double = 0.0,
    val availableLimit: Double,
    val closingDay: Int,
    val dueDay: Int,
    val colorHex: String = "#00E676",
    val createdAt: Long = System.currentTimeMillis()
)
