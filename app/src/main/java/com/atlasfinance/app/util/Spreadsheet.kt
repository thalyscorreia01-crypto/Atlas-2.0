package com.atlasfinance.app.util

import java.util.UUID

/**
 * Planilha inicial do Atlas ("Minha planilha"): a pessoa monta receitas,
 * despesas fixas, cartões e dívidas numa tela só, antes da parte
 * principal. Ao salvar, as linhas viram contas recorrentes automáticas,
 * orçamentos por categoria, cartões e dívidas de verdade — sem digitar
 * tudo de novo depois.
 */
data class SpreadsheetRow(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val amount: Double = 0.0,
    /** Dia do mês (recebimento/vencimento), 1..31. */
    val day: Int = 5,
    val category: String = "Outros"
)

data class SpreadsheetData(
    val incomes: List<SpreadsheetRow> = emptyList(),
    val expenses: List<SpreadsheetRow> = emptyList(),
    val cards: List<SpreadsheetRow> = emptyList(),
    val debts: List<SpreadsheetRow> = emptyList()
) {
    val totalIncome: Double get() = incomes.sumOf { it.amount.coerceAtLeast(0.0) }
    val totalExpense: Double get() = expenses.sumOf { it.amount.coerceAtLeast(0.0) }
    /** Sobra mensal prevista (receitas - despesas fixas). */
    val monthlyLeftover: Double get() = totalIncome - totalExpense

    /** Linhas válidas para salvar (nome preenchido e valor > 0). */
    fun validIncomes() = incomes.filter { it.name.isNotBlank() && it.amount > 0 }
    fun validExpenses() = expenses.filter { it.name.isNotBlank() && it.amount > 0 }
    fun validCards() = cards.filter { it.name.isNotBlank() && it.amount >= 0 }
    fun validDebts() = debts.filter { it.name.isNotBlank() && it.amount > 0 }

    companion object {
        /** Modelo inicial com as linhas mais comuns, valores em branco. */
        fun template(): SpreadsheetData = SpreadsheetData(
            incomes = listOf(
                SpreadsheetRow(name = "Salário", day = 5, category = "Salário")
            ),
            expenses = listOf(
                SpreadsheetRow(name = "Aluguel", day = 10, category = "Moradia"),
                SpreadsheetRow(name = "Mercado", day = 5, category = "Alimentação"),
                SpreadsheetRow(name = "Transporte", day = 5, category = "Transporte"),
                SpreadsheetRow(name = "Internet", day = 15, category = "Moradia"),
                SpreadsheetRow(name = "Luz e água", day = 20, category = "Moradia"),
                SpreadsheetRow(name = "Assinaturas", day = 10, category = "Assinaturas")
            )
        )
    }
}
