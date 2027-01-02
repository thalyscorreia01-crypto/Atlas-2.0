package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.BillEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import java.util.Calendar
import kotlin.math.max
import kotlin.math.round

/**
 * Automação do Atlas (1.2.0): o app aprende com o histórico do próprio
 * usuário para lançar, categorizar e sugerir sozinho — tudo local,
 * sem rede e sem IA. Funções puras, cobertas por testes unitários.
 */
object Automation {

    // --- 1. Categorização automática que aprende com o histórico ---

    data class CategorySuggestion(
        val category: String,
        /** Valor típico (mediana) de lançamentos parecidos, se houver. */
        val typicalAmount: Double?,
        /** true quando veio do histórico do usuário; false = palavra-chave. */
        val learned: Boolean
    )

    private val stopWords = setOf(
        "pix", "enviado", "recebido", "compra", "pagamento", "auto",
        "de", "do", "da", "para", "com", "em", "no", "na", "o", "a",
        "cartao", "credito", "debito", "aprovada", "aprovado", "realizada"
    )

    private fun tokens(text: String): Set<String> =
        FinanceInsights.normalizeText(text)
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(" ")
            .map { it.trim() }
            .filter { it.length >= 3 && it !in stopWords && it.any { c -> c.isLetter() } }
            .toSet()

    /**
     * Sugere categoria para uma descrição: primeiro procura lançamentos
     * anteriores com palavras em comum (aprendizado local); se não achar,
     * usa palavras-chave conhecidas. Retorna null sem pista nenhuma.
     */
    fun suggestCategory(
        description: String,
        type: String,
        history: List<TransactionEntity>
    ): CategorySuggestion? {
        val descTokens = tokens(description)
        if (descTokens.isEmpty()) return null

        val scores = mutableMapOf<String, Int>()
        val amountsByCategory = mutableMapOf<String, MutableList<Double>>()
        for (tx in history) {
            if (tx.type != type) continue
            // Categorias genéricas do listener não ensinam nada.
            if (tx.category in GENERIC_CATEGORIES) continue
            val common = descTokens.intersect(tokens(tx.description)).size
            if (common == 0) continue
            scores[tx.category] = (scores[tx.category] ?: 0) + common
            amountsByCategory.getOrPut(tx.category) { mutableListOf() }.add(tx.amount)
        }
        val best = scores.maxByOrNull { it.value }
        if (best != null && best.value >= 1) {
            val amounts = amountsByCategory[best.key].orEmpty().sorted()
            val median = when {
                amounts.isEmpty() -> null
                amounts.size % 2 == 1 -> amounts[amounts.size / 2]
                else -> (amounts[amounts.size / 2 - 1] + amounts[amounts.size / 2]) / 2
            }
            return CategorySuggestion(best.key, median, learned = true)
        }

        val keywordCategory = FinanceInsights.categoryForKeywords(description, type)
        return keywordCategory?.let { CategorySuggestion(it, null, learned = false) }
    }

    /** Categorias geradas pelo listener, que não servem de aprendizado. */
    val GENERIC_CATEGORIES = setOf(
        "Pix recebido", "Pix enviado", "Cartão de crédito",
        "Débito / Pagamento", "Receita", "Despesa"
    )

    // --- 5. Atalhos de lançamento frequente ---

    data class QuickShortcut(
        val description: String,
        val category: String,
        val amount: Double,
        val count: Int
    )

    /**
     * Despesas que o usuário repete (mesma descrição+categoria, valor
     * parecido) viram botão de um toque na tela inicial.
     */
    fun quickShortcuts(
        history: List<TransactionEntity>,
        limit: Int = 4
    ): List<QuickShortcut> {
        val expenses = history.filter { it.type == "EXPENSE" && !it.isFromNotification }
        return expenses
            .groupBy { FinanceInsights.normalizeText(it.description) to it.category }
            .mapNotNull { (_, txs) ->
                if (txs.size < 2) return@mapNotNull null
                val amounts = txs.map { it.amount }.sorted()
                val median = amounts[amounts.size / 2]
                if (median <= 0) return@mapNotNull null
                // Só vira atalho se o valor costuma ser parecido.
                val similar = amounts.count {
                    kotlin.math.abs(it - median) <= max(5.0, median * 0.35)
                }
                if (similar < 2) return@mapNotNull null
                val last = txs.maxByOrNull { it.date } ?: return@mapNotNull null
                QuickShortcut(last.description, last.category, median, txs.size)
            }
            .sortedByDescending { it.count }
            .take(limit)
    }

    // --- 6. Orçamentos e metas que se ajustam ---

    data class BudgetSuggestion(val category: String, val suggestedLimit: Double)

    /**
     * Sugere limite mensal por categoria: média dos últimos 3 meses
     * completos (ou do mês atual, se ainda não há histórico), arredondado
     * para cima em múltiplos de R$ 10, com folga de 10%.
     */
    fun suggestBudgets(
        history: List<TransactionEntity>,
        now: Long = System.currentTimeMillis()
    ): List<BudgetSuggestion> {
        val expenses = history.filter { it.type == "EXPENSE" }
        val currentStart = FinanceInsights.startOfMonth(now)
        val categories = expenses.map { it.category }
            .filter { it !in GENERIC_CATEGORIES }
            .distinct()
        val result = mutableListOf<BudgetSuggestion>()
        for (category in categories) {
            var total = 0.0
            var months = 0
            for (m in 1..3) {
                val start = FinanceInsights.addMonths(currentStart, -m)
                val end = FinanceInsights.addMonths(start, 1)
                val monthTotal = expenses
                    .filter { it.category == category && it.date in start until end }
                    .sumOf { it.amount }
                if (monthTotal > 0) {
                    total += monthTotal
                    months++
                }
            }
            val base = if (months > 0) {
                total / months
            } else {
                expenses.filter { it.category == category && it.date >= currentStart }
                    .sumOf { it.amount }
            }
            if (base < 30.0) continue
            val suggested = round(base * 1.10 / 10.0) * 10.0
            result.add(BudgetSuggestion(category, max(10.0, suggested)))
        }
        return result.sortedByDescending { it.suggestedLimit }
    }

    data class GoalSuggestion(val goal: GoalEntity, val suggestedAmount: Double)

    /**
     * Quando entra receita no mês e há meta aberta, sugere guardar uma
     * parte (15% da receita do mês, limitado ao que falta para a meta).
     */
    fun suggestGoalContribution(
        goals: List<GoalEntity>,
        history: List<TransactionEntity>,
        now: Long = System.currentTimeMillis()
    ): GoalSuggestion? {
        val income = FinanceInsights.monthIncome(history, now)
        if (income <= 0) return null
        val open = goals.filter { it.currentAmount < it.targetAmount }
        val goal = open.minByOrNull { it.targetAmount - it.currentAmount } ?: return null
        val remaining = goal.targetAmount - goal.currentAmount
        val suggested = FinanceInsights.round2(minOf(income * 0.15, remaining))
        if (suggested < 10.0) return null
        return GoalSuggestion(goal, suggested)
    }

    // --- 2. Lançamentos recorrentes automáticos ---

    fun monthKey(millis: Long): String {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        return "%04d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
    }

    /**
     * Contas que devem ser lançadas sozinhas hoje: autoLaunch ligado,
     * dia do vencimento já chegou neste mês (respeitando meses curtos,
     * ex.: dia 31 em fevereiro lança no último dia) e ainda não lançadas
     * neste mês.
     */
    fun billsDueForAutoLaunch(
        bills: List<BillEntity>,
        now: Long = System.currentTimeMillis()
    ): List<BillEntity> {
        val today = FinanceInsights.dayOfMonth(now)
        val lastDay = FinanceInsights.daysInMonth(now)
        val key = monthKey(now)
        return bills.filter { bill ->
            bill.autoLaunch &&
                bill.amount > 0 &&
                bill.lastLaunchedMonth != key &&
                today >= minOf(bill.dueDay.coerceIn(1, 31), lastDay)
        }
    }

    // --- 7/10. Resumos automáticos (semanal e fechamento de mês) ---

    /** Resumo local dos últimos 7 dias (mesma base do relatório manual). */
    fun weeklySummary(
        history: List<TransactionEntity>,
        totalBalance: Double,
        now: Long = System.currentTimeMillis()
    ): String {
        val weekStart = FinanceInsights.startOfDay(now) - 6 * FinanceInsights.DAY_MS
        val week = history.filter { it.date >= weekStart }
        val income = week.filter { it.type == "INCOME" }.sumOf { it.amount }
        val expense = week.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val top = week.filter { it.type == "EXPENSE" }
            .groupBy { it.category }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } }
            .entries.maxByOrNull { it.value }
        val forecast = FinanceInsights.monthForecast(history, totalBalance, now)
        val daily = FinanceInsights.dailyAllowance(history, totalBalance, now)
        return buildString {
            appendLine("Relatório automático da semana")
            appendLine()
            appendLine("Receitas: ${Money.formatBrl(income)}")
            appendLine("Despesas: ${Money.formatBrl(expense)}")
            appendLine("Saldo da semana: ${Money.formatBrl(income - expense)}")
            if (top != null) {
                appendLine("Maior gasto: ${top.key} (${Money.formatBrl(top.value)})")
            }
            appendLine(
                if (forecast.willBeNegative) {
                    "Atenção: no ritmo atual, o mês fecha apertado/no vermelho."
                } else {
                    "No ritmo atual, o mês fecha no azul."
                }
            )
            append("Teto diário sugerido: ${Money.formatBrl(daily)}.")
        }
    }

    /** Fechamento do mês anterior, com comparativo ao mês retrasado. */
    fun previousMonthSummary(
        history: List<TransactionEntity>,
        now: Long = System.currentTimeMillis()
    ): String {
        val currentStart = FinanceInsights.startOfMonth(now)
        val prevStart = FinanceInsights.addMonths(currentStart, -1)
        val prevPrevStart = FinanceInsights.addMonths(currentStart, -2)
        fun totals(start: Long, end: Long): Pair<Double, Double> {
            val txs = history.filter { it.date in start until end }
            return txs.filter { it.type == "INCOME" }.sumOf { it.amount } to
                txs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        }
        val (income, expense) = totals(prevStart, currentStart)
        val (_, prevExpense) = totals(prevPrevStart, prevStart)
        val top = history
            .filter { it.type == "EXPENSE" && it.date in prevStart until currentStart }
            .groupBy { it.category }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } }
            .entries.sortedByDescending { it.value }
            .take(3)
        val monthName = java.text.SimpleDateFormat("MMMM 'de' yyyy", java.util.Locale("pt", "BR"))
            .format(java.util.Date(prevStart))
        return buildString {
            appendLine("Fechamento de $monthName")
            appendLine()
            appendLine("Receitas: ${Money.formatBrl(income)}")
            appendLine("Despesas: ${Money.formatBrl(expense)}")
            appendLine("Resultado: ${Money.formatBrl(income - expense)}")
            if (prevExpense > 0) {
                val diff = expense - prevExpense
                appendLine(
                    "Comparado ao mês anterior, você gastou " +
                        "${Money.formatBrl(kotlin.math.abs(diff))} " +
                        if (diff > 0) "a mais." else "a menos."
                )
            }
            if (top.isNotEmpty()) {
                appendLine("Onde mais foi o dinheiro:")
                top.forEach { (cat, total) ->
                    appendLine("- $cat: ${Money.formatBrl(total)}")
                }
            }
        }.trim()
    }
}
