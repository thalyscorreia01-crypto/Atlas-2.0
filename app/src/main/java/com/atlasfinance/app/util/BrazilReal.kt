package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.TransactionEntity
import kotlin.math.max

/** Brasil real: informal, vale, meta e hábito — sem culpa e sem sermão. */
object BrazilReal {
    const val PRIVACY_LINE = "Seus dados nunca saem do seu celular."

    /** Valor típico aprendido do histórico para lançamento de um toque. */
    fun typicalAmount(transactions: List<TransactionEntity>, keywords: List<String>, fallback: Double = 50.0): Double {
        val amounts = transactions.filter { tx ->
            val text = FinanceInsights.normalizeText(tx.description + " " + tx.category)
            keywords.any { it in text }
        }.map { it.amount }.sorted()
        if (amounts.isEmpty()) return fallback
        return amounts[amounts.size / 2]
    }

    data class Verdict(val title: String, val reason: String)

    /** "Vale a pena comprar?" antes do gasto, com os números reais. */
    fun worthIt(
        amount: Double,
        cashBalance: Double,
        committedThisMonth: Double,
        cardFree: Double?,
        onCard: Boolean,
        goalName: String?,
        goalMonthlySaving: Double
    ): Verdict {
        if (amount <= 0.0) return Verdict("Me diz o valor", "Com o preço eu consigo te responder com número, não com chute.")
        val freeCash = cashBalance - committedThisMonth
        if (onCard && cardFree != null && amount > cardFree) {
            return Verdict(
                "Espera um pouco",
                "No cartão só tem ${Money.formatBrl(cardFree)} livres de verdade — essa compra não cabe sem apertar a próxima fatura."
            )
        }
        if (!onCard && amount > freeCash) {
            return Verdict(
                "Agora não vale",
                "Depois das contas que já vêm aí, sobram ${Money.formatBrl(max(0.0, freeCash))} livres. Essa compra passa disso."
            )
        }
        if (goalName != null && goalMonthlySaving > 0.0 && amount > goalMonthlySaving) {
            return Verdict(
                "Vale, se for importante",
                "Cabe no mês, mas é mais que o que você guarda por mês para $goalName (${Money.formatBrl(goalMonthlySaving)}). Se comprar, a meta anda um mês mais devagar."
            )
        }
        return Verdict(
            "Vale",
            "Cabe no que sobra depois das contas (${Money.formatBrl(max(0.0, freeCash))} livres) sem mexer na sua meta."
        )
    }

    data class HabitPlan(
        val category: String,
        val lastWeek: Double,
        val thisWeek: Double,
        val weeklyTarget: Double
    ) {
        val onTrack: Boolean get() = thisWeek <= weeklyTarget
        val message: String
            get() = if (onTrack) {
                "Você está dentro da meta leve de $category essa semana. É assim, sem sofrimento. 🎉"
            } else {
                "Em $category já foram ${Money.formatBrl(thisWeek)} essa semana. A meta leve é ${Money.formatBrl(weeklyTarget)} — um pedido a menos já resolve, sem culpa."
            }
    }

    /** Plano de redução pequeno: 10% a menos que a semana passada, no hábito que mais pesa. */
    fun habitPlan(transactions: List<TransactionEntity>, now: Long = System.currentTimeMillis()): HabitPlan? {
        val day = 24L * 60 * 60 * 1000
        val habitWords = listOf("ifood", "delivery", "lanche", "fast", "bebida", "cerveja", "cigarro", "vape", "jogo", "aposta")
        val habit = transactions.filter { tx ->
            tx.type == "EXPENSE" && habitWords.any {
                it in FinanceInsights.normalizeText(tx.description + " " + tx.category)
            }
        }
        if (habit.size < 2) return null
        val lastWeek = habit.filter { it.date >= now - 14 * day && it.date < now - 7 * day }.sumOf { it.amount }
        val thisWeek = habit.filter { it.date > now - 7 * day }.sumOf { it.amount }
        if (lastWeek <= 0.0) return null
        return HabitPlan(
            category = "delivery e hábitos",
            lastWeek = lastWeek,
            thisWeek = thisWeek,
            weeklyTarget = lastWeek * 0.9
        )
    }

    /** Dividir conta: minha parte e quanto cada um me deve. Sem conta de ninguém. */
    fun splitBill(total: Double, people: Int): Pair<Double, Double> {
        if (total <= 0.0 || people < 2) return total to 0.0
        val each = total / people
        return each to each * (people - 1)
    }
}
