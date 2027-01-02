package com.atlasfinance.app.data.local.entity

import androidx.room.ColumnInfo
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
    val createdAt: Long = System.currentTimeMillis(),
    /** Categoria usada no lançamento automático desta conta. */
    @ColumnInfo(defaultValue = "'Outros'") val category: String = "Outros",
    /** Se true, o Atlas lança a despesa sozinho no dia do vencimento. */
    @ColumnInfo(defaultValue = "0") val autoLaunch: Boolean = false,
    /** Último mês (yyyy-MM) em que o lançamento automático foi feito. */
    val lastLaunchedMonth: String? = null,
    /** INCOME (receita recorrente, ex.: salário) ou EXPENSE (conta). */
    @ColumnInfo(defaultValue = "'EXPENSE'") val kind: String = "EXPENSE",
    /** Veio da planilha inicial: edições da planilha atualizam sem duplicar. */
    @ColumnInfo(defaultValue = "0") val fromSpreadsheet: Boolean = false
)
