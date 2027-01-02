package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.BillEntity
import com.atlasfinance.app.data.local.entity.CategoryBudgetEntity
import com.atlasfinance.app.data.local.entity.CreditCardEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import kotlin.math.abs

/**
 * Agentes do Atlas (1.5.0): poucos, nomeados e compreensíveis, cada
 * um ligável/desligável nas Configurações. Eles observam os dados que
 * já estão no aparelho e avisam sozinhos — um aviso por vez na tela
 * inicial, linguagem sem culpa, nada de spam.
 */
object Agents {

    const val CHARGES = "charges"
    const val FUTURE = "future"
    const val PATTERN = "pattern"

    val names = mapOf(
        CHARGES to "Vigia de cobranças",
        FUTURE to "Vigia do futuro",
        PATTERN to "Vigia do padrão"
    )

    val descriptions = mapOf(
        CHARGES to "Cobrança duplicada, assinatura esquecida e " +
            "valor que subiu sem você perceber.",
        FUTURE to "Parcelas, boletos e faturas que vão sair nos " +
            "próximos dias, com o total.",
        PATTERN to "Gasto fora do normal e categoria que vai " +
            "estourar antes do fim do mês."
    )

    data class Insight(
        val id: String,
        val agent: String,
        val title: String,
        val body: String,
        val actionLabel: String? = null
    ) {
        val agentName: String get() = names[agent] ?: "Atlas"
    }

    fun insights(
        transactions: List<TransactionEntity>,
        bills: List<BillEntity>,
        cards: List<CreditCardEntity>,
        budgets: List<CategoryBudgetEntity>,
        enabled: Set<String> = names.keys,
        now: Long = System.currentTimeMillis()
    ): List<Insight> {
        val result = mutableListOf<Insight>()
        if (CHARGES in enabled) result += chargeInsights(transactions, now)
        if (FUTURE in enabled) {
            result += futureInsights(transactions, bills, cards, now)
        }
        if (PATTERN in enabled) {
            result += patternInsights(transactions, budgets, now)
        }
        return result
    }

    // --- Vigia de cobranças ---

    private fun chargeInsights(
        transactions: List<TransactionEntity>,
        now: Long
    ): List<Insight> {
        val result = mutableListOf<Insight>()
        val expenses = transactions.filter { it.type == "EXPENSE" }
            .sortedBy { it.date }

        // Duplicada: mesmo valor e descrição parecida em até 7 dias,
        // nos últimos 60 dias.
        val recent = expenses.filter {
            now - it.date <= 60 * FinanceInsights.DAY_MS
        }
        for (i in recent.indices) {
            val a = recent[i]
            val dup = recent.drop(i + 1).firstOrNull { b ->
                Ledger.sameMoney(a.amount, b.amount) &&
                    b.date - a.date in 0..(7 * FinanceInsights.DAY_MS) &&
                    similarDescription(a.description, b.description)
            }
            if (dup != null) {
                result += Insight(
                    id = "dup-${FinanceInsights.normalizeText(a.description)}-" +
                        "${Ledger.cents(a.amount)}-" +
                        FinanceInsights.startOfMonth(now),
                    agent = CHARGES,
                    title = "Cobrança repetida?",
                    body = "\"${a.description}\" de " +
                        "${Money.formatBrl(a.amount)} apareceu duas vezes " +
                        "em poucos dias. Se foi duplicada, vale reclamar " +
                        "com a empresa — dinheiro de volta sem sofrimento.",
                    actionLabel = "Ver movimentações"
                )
                break
            }
        }

        // Assinatura que subiu de preço.
        val byDescription = expenses.groupBy {
            FinanceInsights.normalizeText(it.description)
        }
        for ((_, txs) in byDescription) {
            if (txs.size < 2) continue
            val last = txs.last()
            val previous = txs[txs.size - 2]
            if (now - last.date > 45 * FinanceInsights.DAY_MS) continue
            val monthlyGap = last.date - previous.date in
                (20 * FinanceInsights.DAY_MS)..(45 * FinanceInsights.DAY_MS)
            if (monthlyGap && previous.amount > 0 &&
                last.amount > previous.amount * 1.10 &&
                last.amount - previous.amount >= 2.0
            ) {
                result += Insight(
                    id = "price-${FinanceInsights.normalizeText(last.description)}-" +
                        FinanceInsights.startOfMonth(now),
                    agent = CHARGES,
                    title = "Um preço subiu",
                    body = "\"${last.description}\" foi de " +
                        "${Money.formatBrl(previous.amount)} para " +
                        "${Money.formatBrl(last.amount)}. Se você nem " +
                        "usa tanto, cancelar é economia sem sofrimento.",
                    actionLabel = "Ver movimentações"
                )
                break
            }
        }

        // Assinaturas esquecidas: total mensal detectado.
        val subscriptions = FinanceInsights.detectSubscriptions(
            transactions, now
        )
        if (subscriptions.size >= 2) {
            val total = subscriptions.sumOf { it.amount }
            result += Insight(
                id = "subs-${FinanceInsights.startOfMonth(now)}",
                agent = CHARGES,
                title = "Assinaturas no piloto automático",
                body = "Achei ${subscriptions.size} cobranças que se " +
                    "repetem todo mês, somando ${Money.formatBrl(total)}. " +
                    "Dá uma olhada se todas ainda fazem sentido pra você.",
                actionLabel = "Ver movimentações"
            )
        }
        return result
    }

    private fun similarDescription(a: String, b: String): Boolean {
        val na = FinanceInsights.normalizeText(a)
        val nb = FinanceInsights.normalizeText(b)
        if (na.isBlank() || nb.isBlank()) return false
        if (na.contains(nb) || nb.contains(na)) return true
        val tokensA = na.split(" ").filter { it.length >= 4 }.toSet()
        val tokensB = nb.split(" ").filter { it.length >= 4 }.toSet()
        return tokensA.intersect(tokensB).isNotEmpty()
    }

    // --- Vigia do futuro ---

    private fun futureInsights(
        transactions: List<TransactionEntity>,
        bills: List<BillEntity>,
        cards: List<CreditCardEntity>,
        now: Long
    ): List<Insight> {
        val items = FutureOutlook.items(bills, cards, transactions, now)
        val next14 = items.filter {
            it.date < FinanceInsights.startOfDay(now) +
                14 * FinanceInsights.DAY_MS
        }.sortedBy { it.date }
        if (next14.isEmpty()) return emptyList()
        val total = next14.sumOf { it.amount }
        val first = next14.first()
        val days = ((first.date - FinanceInsights.startOfDay(now)) /
            FinanceInsights.DAY_MS).toInt()
        val whenText = when {
            days < 0 -> "já venceu"
            days == 0 -> "hoje"
            days == 1 -> "amanhã"
            else -> "em $days dias"
        }
        return listOf(
            Insight(
                id = "future-${FinanceInsights.startOfMonth(now)}-" +
                    "${first.date}",
                agent = FUTURE,
                title = "O que vem pela frente",
                body = "Nos próximos 14 dias saem " +
                    "${Money.formatBrl(total)} (${next14.size} " +
                    "compromisso(s)). O primeiro é ${first.label}, " +
                    "${Money.formatBrl(first.amount)}, $whenText. " +
                    "Sem surpresa no fim do mês.",
                actionLabel = "Ver o que vem pela frente"
            )
        )
    }

    // --- Vigia do padrão ---

    private fun patternInsights(
        transactions: List<TransactionEntity>,
        budgets: List<CategoryBudgetEntity>,
        now: Long
    ): List<Insight> {
        val result = mutableListOf<Insight>()

        FinanceInsights.unusualSpending(transactions, now)
            .firstOrNull()?.let { unusual ->
                result += Insight(
                    id = "unusual-${unusual.category}-" +
                        FinanceInsights.startOfMonth(now),
                    agent = PATTERN,
                    title = "Gasto fora do seu padrão",
                    body = "${unusual.category} já soma " +
                        "${Money.formatBrl(unusual.currentMonth)} este " +
                        "mês, bem acima da sua média de " +
                        "${Money.formatBrl(unusual.monthlyAverage)}. " +
                        "Sem culpa: só pra você decidir com os olhos abertos.",
                    actionLabel = "Ver movimentações"
                )
            }

        // Categoria que, no ritmo atual, estoura o orçamento.
        val monthExpenses = FinanceInsights.monthTransactions(
            transactions, now
        ).filter { it.type == "EXPENSE" }
            .groupBy { it.category }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } }
        val day = FinanceInsights.dayOfMonth(now)
        val daysInMonth = FinanceInsights.daysInMonth(now)
        budgets.firstOrNull { budget ->
            val spent = monthExpenses[budget.category] ?: 0.0
            budget.monthlyLimit > 0 && spent > 0 && day >= 5 &&
                spent / day * daysInMonth > budget.monthlyLimit &&
                spent < budget.monthlyLimit
        }?.let { budget ->
            val spent = monthExpenses[budget.category] ?: 0.0
            val projected = spent / day * daysInMonth
            val overflowDay = (budget.monthlyLimit / (spent / day)).toInt()
            result += Insight(
                id = "budget-${budget.category}-" +
                    FinanceInsights.startOfMonth(now),
                agent = PATTERN,
                title = "No ritmo atual, estoura",
                body = "${budget.category}: ${Money.formatBrl(spent)} " +
                    "de ${Money.formatBrl(budget.monthlyLimit)}. " +
                    "Mantendo o ritmo, o teto acaba por volta do dia " +
                    "$overflowDay e o mês fecha em " +
                    "${Money.formatBrl(projected)}. Segurar um pouco " +
                    "agora evita aperto depois.",
                actionLabel = "Ver movimentações"
            )
        }
        return result
    }

    /** Distância em dias, para testes e ordenação. */
    fun daysBetween(a: Long, b: Long): Long =
        abs(a - b) / FinanceInsights.DAY_MS
}
