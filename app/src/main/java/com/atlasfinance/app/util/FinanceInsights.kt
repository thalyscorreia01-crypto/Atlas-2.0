package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.ChallengeEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import java.text.Normalizer
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

/**
 * Cálculos locais do Atlas: teto diário, previsão de fim de mês,
 * gasto incomum, assinaturas, metas, desafios e calculadoras.
 * Tudo roda no aparelho, sem IA e sem rede.
 */
object FinanceInsights {

    const val DAY_MS = 24L * 60 * 60 * 1000

    fun startOfDay(millis: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun startOfMonth(millis: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = startOfDay(millis)
        c.set(Calendar.DAY_OF_MONTH, 1)
        return c.timeInMillis
    }

    fun addMonths(millis: Long, months: Int): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        c.add(Calendar.MONTH, months)
        return c.timeInMillis
    }

    fun daysInMonth(millis: Long): Int {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun dayOfMonth(millis: Long): Int {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        return c.get(Calendar.DAY_OF_MONTH)
    }

    /** Lançamentos do mês de [now]. */
    fun monthTransactions(
        transactions: List<TransactionEntity>,
        now: Long = System.currentTimeMillis()
    ): List<TransactionEntity> {
        val start = startOfMonth(now)
        val end = addMonths(start, 1)
        return transactions.filter { it.date in start until end }
    }

    fun monthIncome(transactions: List<TransactionEntity>, now: Long = System.currentTimeMillis()): Double =
        monthTransactions(transactions, now).filter { it.type == "INCOME" }.sumOf { it.amount }

    fun monthExpense(transactions: List<TransactionEntity>, now: Long = System.currentTimeMillis()): Double =
        monthTransactions(transactions, now).filter { it.type == "EXPENSE" }.sumOf { it.amount }

    /**
     * Teto diário: quanto ainda pode gastar por dia até o fim do mês.
     * Base: receitas do mês menos despesas do mês. Se ainda não houve
     * receita lançada no mês, usa o saldo total como base.
     */
    fun dailyAllowance(
        transactions: List<TransactionEntity>,
        totalBalance: Double,
        now: Long = System.currentTimeMillis()
    ): Double {
        val income = monthIncome(transactions, now)
        val expense = monthExpense(transactions, now)
        val remaining = if (income > 0) income - expense else totalBalance
        val daysLeft = max(1, daysInMonth(now) - dayOfMonth(now) + 1)
        return remaining / daysLeft
    }

    data class MonthForecast(
        val projectedExpense: Double,
        val projectedBalance: Double,
        val dailyPace: Double,
        val willBeNegative: Boolean
    )

    /** Previsão de fim de mês pelo ritmo de gasto até hoje. */
    fun monthForecast(
        transactions: List<TransactionEntity>,
        totalBalance: Double,
        now: Long = System.currentTimeMillis()
    ): MonthForecast {
        val expense = monthExpense(transactions, now)
        val income = monthIncome(transactions, now)
        val elapsed = max(1, dayOfMonth(now))
        val pace = expense / elapsed
        val projectedExpense = pace * daysInMonth(now)
        // Saldo projetado: saldo atual menos o gasto que ainda vem no ritmo.
        val remainingExpense = max(0.0, projectedExpense - expense)
        val projectedBalance = totalBalance - remainingExpense
        val negative = if (income > 0) projectedExpense > income else projectedBalance < 0
        return MonthForecast(projectedExpense, projectedBalance, pace, negative)
    }

    data class UnusualSpending(
        val category: String,
        val currentMonth: Double,
        val monthlyAverage: Double,
        val ratio: Double
    )

    /**
     * Gasto incomum: categoria em que o mês atual já passou de
     * [thresholdRatio] x a média dos 3 meses anteriores (mínimo de
     * R$ 50 de média e R$ 100 no mês, para não alertar por trocado).
     */
    fun unusualSpending(
        transactions: List<TransactionEntity>,
        now: Long = System.currentTimeMillis(),
        thresholdRatio: Double = 1.5
    ): List<UnusualSpending> {
        val expenses = transactions.filter { it.type == "EXPENSE" }
        val currentStart = startOfMonth(now)
        val current = expenses.filter { it.date >= currentStart }
            .groupBy { it.category }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } }
        val result = mutableListOf<UnusualSpending>()
        for ((category, currentTotal) in current) {
            if (currentTotal < 100.0) continue
            var previousTotal = 0.0
            var monthsWithData = 0
            for (m in 1..3) {
                val start = addMonths(currentStart, -m)
                val end = addMonths(start, 1)
                val total = expenses
                    .filter { it.category == category && it.date in start until end }
                    .sumOf { it.amount }
                if (total > 0) monthsWithData++
                previousTotal += total
            }
            if (monthsWithData == 0) continue
            val average = previousTotal / 3.0
            if (average < 50.0) continue
            val ratio = currentTotal / average
            if (ratio >= thresholdRatio) {
                result.add(UnusualSpending(category, currentTotal, average, ratio))
            }
        }
        return result.sortedByDescending { it.ratio }
    }

    data class Subscription(
        val description: String,
        val category: String,
        val amount: Double,
        val occurrences: Int,
        val lastDate: Long
    )

    /**
     * Assinaturas prováveis: despesas com descrição parecida e valor
     * parecido (até 10% de diferença) repetidas em meses diferentes,
     * ou categoria "Assinaturas".
     */
    fun detectSubscriptions(transactions: List<TransactionEntity>): List<Subscription> {
        val expenses = transactions.filter { it.type == "EXPENSE" }
        val groups = expenses.groupBy { normalizeText(it.description) }
        val result = mutableListOf<Subscription>()
        for ((_, txs) in groups) {
            if (txs.isEmpty()) continue
            val months = txs.map { startOfMonth(it.date) }.toSet()
            val amounts = txs.map { it.amount }
            val avg = amounts.average()
            val similarAmounts = avg > 0 && amounts.all { kotlin.math.abs(it - avg) <= avg * 0.10 }
            val isSubscriptionCategory = txs.any { it.category.equals("Assinaturas", ignoreCase = true) }
            if ((months.size >= 2 && similarAmounts) || (isSubscriptionCategory && txs.size >= 1)) {
                val last = txs.maxByOrNull { it.date } ?: continue
                result.add(
                    Subscription(
                        description = last.description,
                        category = last.category,
                        amount = last.amount,
                        occurrences = txs.size,
                        lastDate = last.date
                    )
                )
            }
        }
        return result.sortedByDescending { it.amount }
    }

    data class GoalForecast(
        val remaining: Double,
        val weeksLeft: Int?,
        val perWeek: Double?,
        val perMonth: Double?,
        val pacePerWeek: Double,
        val onTrack: Boolean?
    )

    /** Previsão da meta: quanto guardar por semana e ritmo atual. */
    fun goalForecast(goal: GoalEntity, now: Long = System.currentTimeMillis()): GoalForecast {
        val remaining = max(0.0, goal.targetAmount - goal.currentAmount)
        val weeksElapsed = max(1.0, (now - goal.createdAt).toDouble() / (7 * DAY_MS))
        val pace = goal.currentAmount / weeksElapsed
        val deadline = goal.deadline
        if (deadline == null || deadline <= now) {
            return GoalForecast(remaining, null, null, null, pace, null)
        }
        val weeksLeft = max(1, ceil((deadline - now).toDouble() / (7 * DAY_MS)).toInt())
        val perWeek = remaining / weeksLeft
        val monthsLeft = max(1.0, (deadline - now).toDouble() / (30.0 * DAY_MS))
        return GoalForecast(
            remaining = remaining,
            weeksLeft = weeksLeft,
            perWeek = perWeek,
            perMonth = remaining / monthsLeft,
            pacePerWeek = pace,
            onTrack = remaining <= 0 || pace >= perWeek
        )
    }

    data class ChallengeProgress(
        val daysElapsed: Int,
        val daysTotal: Int,
        val brokenDays: Int,
        val cleanDays: Int,
        val finished: Boolean,
        val succeeded: Boolean
    )

    /**
     * Progresso do desafio: conta dias desde o início e quantos dias
     * tiveram gasto na categoria do desafio (dia "quebrado").
     */
    fun challengeProgress(
        challenge: ChallengeEntity,
        transactions: List<TransactionEntity>,
        now: Long = System.currentTimeMillis()
    ): ChallengeProgress {
        val start = startOfDay(challenge.startDate)
        val end = start + challenge.days * DAY_MS
        val elapsed = min(
            challenge.days,
            max(0, ((startOfDay(now) - start) / DAY_MS).toInt() + 1)
        )
        val broken = transactions
            .filter {
                it.type == "EXPENSE" &&
                    it.category.equals(challenge.category, ignoreCase = true) &&
                    it.date in start until min(end, now + DAY_MS)
            }
            .map { startOfDay(it.date) }
            .toSet()
            .size
        val finished = now >= end
        return ChallengeProgress(
            daysElapsed = elapsed,
            daysTotal = challenge.days,
            brokenDays = broken,
            cleanDays = max(0, elapsed - broken),
            finished = finished,
            succeeded = finished && broken == 0
        )
    }

    // --- Calculadoras ---

    data class CostPerUse(val perUse: Double, val perMonth: Double, val usesPerYear: Double)

    fun costPerUse(price: Double, usesPerWeek: Double): CostPerUse? {
        if (price <= 0 || usesPerWeek <= 0) return null
        val usesPerYear = usesPerWeek * 52
        return CostPerUse(
            perUse = price / usesPerYear,
            perMonth = price / 12,
            usesPerYear = usesPerYear
        )
    }

    data class InstallmentComparison(
        val cashTotal: Double,
        val installmentTotal: Double,
        val installmentValue: Double,
        val difference: Double,
        val cashIsCheaper: Boolean
    )

    fun compareInstallments(
        price: Double,
        cashDiscountPercent: Double,
        installments: Int,
        monthlyInterestPercent: Double = 0.0
    ): InstallmentComparison? {
        if (price <= 0 || installments <= 0) return null
        val cashTotal = price * (1 - cashDiscountPercent.coerceIn(0.0, 100.0) / 100.0)
        val rate = monthlyInterestPercent / 100.0
        val installmentValue = if (rate <= 0) {
            price / installments
        } else {
            price * rate / (1 - (1 + rate).pow(-installments.toDouble()))
        }
        val installmentTotal = installmentValue * installments
        return InstallmentComparison(
            cashTotal = cashTotal,
            installmentTotal = installmentTotal,
            installmentValue = installmentValue,
            difference = kotlin.math.abs(installmentTotal - cashTotal),
            cashIsCheaper = cashTotal <= installmentTotal
        )
    }

    /** Simulador "e se": guardar [monthly] por mês com rendimento mensal %. */
    fun simulateSavings(monthly: Double, months: Int, monthlyYieldPercent: Double): Double {
        if (monthly <= 0 || months <= 0) return 0.0
        val rate = monthlyYieldPercent / 100.0
        var total = 0.0
        repeat(months) {
            total = total * (1 + rate) + monthly
        }
        return total
    }

    // --- Lançamento por voz ---

    data class VoiceEntry(
        val type: String,
        val amount: Double,
        val category: String,
        val description: String
    )

    private val categoryKeywords: List<Pair<String, List<String>>> = listOf(
        "Alimentação" to listOf(
            "mercado", "supermercado", "comida", "almoco", "janta", "lanche",
            "restaurante", "delivery", "ifood", "padaria", "feira", "pizza", "acai"
        ),
        "Transporte" to listOf(
            "uber", "onibus", "gasolina", "combustivel", "transporte",
            "passagem", "moto", "carro", "99"
        ),
        "Moradia" to listOf("aluguel", "luz", "agua", "internet", "condominio", "energia"),
        "Saúde" to listOf("farmacia", "remedio", "medico", "dentista", "exame"),
        "Lazer" to listOf("cinema", "jogo", "show", "festa", "bar", "cerveja", "praia"),
        "Educação" to listOf("curso", "livro", "escola", "faculdade", "ingles"),
        "Compras" to listOf("roupa", "tenis", "celular", "loja", "shopping", "presente"),
        "Assinaturas" to listOf("spotify", "netflix", "assinatura", "youtube", "prime"),
        "Salário" to listOf("salario", "pagamento do trabalho"),
        "Freelance" to listOf("freela", "freelance", "bico")
    )

    private val incomeWords = listOf(
        "recebi", "ganhei", "entrou", "salario", "freela", "freelance", "vendi"
    )

    /**
     * Interpreta frases como "gastei 30 no mercado", "paguei 45,90 de
     * gasolina", "recebi 1500 de salário". Retorna null sem valor.
     */
    fun parseVoiceEntry(phrase: String): VoiceEntry? {
        val normalized = normalizeText(phrase)
        val amount = extractSpokenAmount(normalized) ?: return null
        if (amount <= 0) return null
        val isIncome = incomeWords.any { normalized.contains(it) }
        val category = categoryKeywords.firstOrNull { (_, words) ->
            words.any { normalized.contains(it) }
        }?.first ?: if (isIncome) "Salário" else "Outros"
        val description = phrase.trim().replaceFirstChar { it.uppercase() }
        return VoiceEntry(
            type = if (isIncome) "INCOME" else "EXPENSE",
            amount = amount,
            category = category,
            description = description
        )
    }

    private fun extractSpokenAmount(normalized: String): Double? {
        // "30 reais", "45,90", "1.500", "30 conto"
        val regex = Regex("""(\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)""")
        val match = regex.find(normalized) ?: return null
        return Money.parseBrl(match.groupValues[1])
    }

    fun normalizeText(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{Mn}+"), "").trim()
    }

    /** Saúde do mês de 0 (apertado) a 1 (folga), para o tema reativo. */
    fun monthHealth(
        transactions: List<TransactionEntity>,
        totalBalance: Double,
        now: Long = System.currentTimeMillis()
    ): Double {
        val income = monthIncome(transactions, now)
        val expense = monthExpense(transactions, now)
        if (income <= 0) return if (totalBalance >= 0) 0.6 else 0.1
        val usedRatio = expense / income
        val expectedRatio = dayOfMonth(now).toDouble() / daysInMonth(now)
        // Gastando abaixo do ritmo esperado = saudável.
        val score = 1.0 - (usedRatio - expectedRatio).coerceIn(-0.5, 1.0)
        return score.coerceIn(0.0, 1.0)
    }

    fun round2(value: Double): Double = round(value * 100) / 100
}
