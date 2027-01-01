package com.atlasfinance.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val totalAmount: Double,
    val remainingAmount: Double,
    val interestRate: Double = 0.0,
    val dueDay: Int? = null,
    val creditor: String? = null,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
