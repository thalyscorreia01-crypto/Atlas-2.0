package com.atlasfinance.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Limite mensal de gasto por categoria (orçamento). */
@Entity(tableName = "category_budgets")
data class CategoryBudgetEntity(
    @PrimaryKey val category: String,
    val monthlyLimit: Double,
    val updatedAt: Long = System.currentTimeMillis()
)

/** Desafio de economia, ex.: "7 dias sem delivery" (categoria Lazer/Alimentação). */
@Entity(tableName = "challenges")
data class ChallengeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val days: Int,
    val startDate: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

/** Conta recorrente com dia de vencimento (calendário de vencimentos). */
@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Double,
    val dueDay: Int,
    val createdAt: Long = System.currentTimeMillis()
)
