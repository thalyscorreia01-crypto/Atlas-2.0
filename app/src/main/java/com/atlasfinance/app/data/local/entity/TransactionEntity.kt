package com.atlasfinance.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // INCOME, EXPENSE
    val amount: Double,
    val description: String,
    val category: String,
    val date: Long, // epoch millis
    val accountOrCard: String? = null,
    val isFromNotification: Boolean = false,
    /** Lançamento automático aguardando revisão rápida (false = pendente). */
    @ColumnInfo(defaultValue = "1") val reviewed: Boolean = true,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
