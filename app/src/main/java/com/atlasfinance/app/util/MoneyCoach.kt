package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.CategoryBudgetEntity
import com.atlasfinance.app.data.local.entity.DebtEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Funções de "coach" do Atlas (1.3.0): detector de vazamento, plano
 * para sair das dívidas (avalanche), check-in mensal, divisão de
 * receita extra, projeção de orçamento, sequência no azul e carta
 * do eu do futuro. Tudo cálculo puro sobre dados reais do app.
 */
object MoneyCoach {

    private const val DAY_MS = 24L * 60 * 60 * 1000

    // --- 1. Detector de vazamento ---

    data class Leak(
        val label: String,
        val category: String,
        val timesPerMonth: Double,
        val averageAmount: Double,
        val monthlyTotal: Double,
        /** Economia mensal cortando metade das vezes. */
        val savingIfHalved: Double
    )

    /**
     * Os gastos pequenos e frequentes que mais somam no mês.
     * Agrupa despesas de até [smallLimit] por descrição normalizada
     * (ou categoria, se a descrição for genérica) nos últimos
     * [windowDays] dias e projeta o total mensal.
     */
    fun detectLeaks(
        transactions: List<TransactionEntity>,
        now: Long = System.currentTimeMillis(),
        windowDays: Int = 60,
        smallLimit: Double = 80.0,
        top: Int = 3
    ): List<Leak> {
        val since = now - windowDays * DAY_MS
        val small = transactions.filter {
            it.type == "EXPENSE" && it.amount in 0.01..smallLimit &&
                it.date in since..now
        }
        if (small.isEmpty()) return emptyList()
        val months = windowDays / 30.0
        return small
            .groupBy { FinanceInsights.normalizeText(it.description) }
            .mapNotNull { (_, group) ->
                if (group.size < 3) return@mapNotNull null
                val total = group.sumOf { it.amount }
                val monthly = total / months
                Leak(
                    label = group.first().description.trim()
                        .ifBlank { group.first().category },
                    category = group.first().category,
                    timesPerMonth = group.size / months,
                    averageAmount = total / group.size,
                    monthlyTotal = monthly,
                    savingIfHalved = monthly / 2.0
                )
            }
            .sortedByDescending { it.monthlyTotal }
            .take(top)
    }

    // --- 2. Plano para sair das dívidas (avalanche) ---

    data class DebtPlan(
        /** Ordem de pagamento recomendada (maior juros primeiro). */
        val order: List<DebtEntity>,
        val monthsToFree: Int?,
        val totalInterest: Double,
        /** Juros economizados vs. pagar a menor dívida primeiro. */
        val savedVsSmallestFirst: Double,
        val monthlyBudget: Double
    )

    /**
     * Simula quitar as dívidas com [monthlyBudget] por mês: paga o
     * mínimo de 2% do saldo (ou R$ 25) de cada uma e joga o resto na
     * de maior juros (avalanche). Compara com a ordem "menor primeiro".
     * Juros: [DebtEntity.interestRate] é % ao mês; sem juros informado,
     * assume 0 (a ordem vira a de maior saldo).
     */
    fun debtAvalanchePlan(
        debts: List<DebtEntity>,
        monthlyBudget: Double
    ): DebtPlan? {
        val open = debts.filter { it.remainingAmount > 0 }
        if (open.isEmpty() || monthlyBudget <= 0) return null
        val avalancheOrder = open.sortedWith(
            compareByDescending<DebtEntity> { it.interestRate }
                .thenByDescending { it.remainingAmount }
        )
        val smallestOrder = open.sortedBy { it.remainingAmount }
        val avalanche = simulate(open, avalancheOrder, monthlyBudget)
        val smallest = simulate(open, smallestOrder, monthlyBudget)
        return DebtPlan(
            order = avalancheOrder,
            monthsToFree = avalanche.first,
            totalInterest = avalanche.second,
            savedVsSmallestFirst = max(0.0, smallest.second - avalanche.second),
            monthlyBudget = monthlyBudget
        )
    }

    /** Retorna (meses até quitar ou null, juros totais pagos). */
    private fun simulate(
        debts: List<DebtEntity>,
        priority: List<DebtEntity>,
        monthlyBudget: Double
    ): Pair<Int?, Double> {
        val balances = debts.associate { it.id to it.remainingAmount }
            .toMutableMap()
        val rates = debts.associate { it.id to max(0.0, it.interestRate) / 100.0 }
        var totalInterest = 0.0
        var month = 0
        while (balances.values.any { it > 0.005 } && month < 600) {
            month++
            // Juros do mês sobre o saldo.
            for (id in balances.keys.toList()) {
                val balance = balances[id] ?: 0.0
                if (balance > 0) {
                    val interest = balance * (rates[id] ?: 0.0)
                    balances[id] = balance + interest
                    totalInterest += interest
                }
            }
            var available = monthlyBudget
            // Mínimos primeiro.
            for (debt in debts) {
                val balance = balances[debt.id] ?: 0.0
                if (balance <= 0 || available <= 0) continue
                val minimum = min(balance, max(25.0, balance * 0.02))
                val paid = min(minimum, available)
                balances[debt.id] = balance - paid
                available -= paid
            }
            // Resto na ordem de prioridade.
            for (debt in priority) {
                val balance = balances[debt.id] ?: 0.0
                if (balance <= 0 || available <= 0) continue
                val paid = min(balance, available)
                balances[debt.id] = balance - paid
                available -= paid
            }
            // Orçamento não cobre nem os juros: não quita.
            if (month > 12 && balances.values.sum() >=
                debts.sumOf { it.remainingAmount } * 2
            ) {
                return null to totalInterest
            }
        }
        val free = if (balances.values.all { it <= 0.005 }) month else null
        return free to totalInterest
    }

    // --- 3. Check-in mensal ---

    data class MonthCheckIn(
        val previousIncome: Double,
        val previousExpense: Double,
        val previousLeftover: Double,
        val topCategory: String?,
        val topCategoryAmount: Double,
        val currentIncomeSoFar: Double,
        val currentExpenseSoFar: Double
    )

    /** Como foi o mês anterior, para o check-in do início do mês. */
    fun monthCheckIn(
        transactions: List<TransactionEntity>,
        now: Long = System.currentTimeMillis()
    ): MonthCheckIn {
        val currentStart = FinanceInsights.startOfMonth(now)
        val previousStart = FinanceInsights.addMonths(currentStart, -1)
        val previous = transactions.filter { it.date in previousStart until currentStart }
        val current = transactions.filter { it.date >= currentStart }
        val top = previous.filter { it.type == "EXPENSE" }
            .groupBy { it.category }
            .maxByOrNull { (_, group) -> group.sumOf { it.amount } }
        return MonthCheckIn(
            previousIncome = previous.filter { it.type == "INCOME" }
                .sumOf { it.amount },
            previousExpense = previous.filter { it.type == "EXPENSE" }
                .sumOf { it.amount },
            previousLeftover = previous.filter { it.type == "INCOME" }
                .sumOf { it.amount } -
                previous.filter { it.type == "EXPENSE" }.sumOf { it.amount },
            topCategory = top?.key,
            topCategoryAmount = top?.value?.sumOf { it.amount } ?: 0.0,
            currentIncomeSoFar = current.filter { it.type == "INCOME" }
                .sumOf { it.amount },
            currentExpenseSoFar = current.filter { it.type == "EXPENSE" }
                .sumOf { it.amount }
        )
    }

    // --- 4. Modo "sobrou dinheiro" ---

    data class ExtraSplit(val goal: Double, val debt: Double, val free: Double)

    /**
     * Sugestão de divisão de uma receita extra: com dívida e meta,
     * 50% meta / 30% dívida / 20% livre; sem dívida, 70/0/30;
     * sem meta, 0/70/30; sem nenhum, tudo livre.
     */
    fun splitExtraIncome(
        amount: Double,
        hasGoal: Boolean,
        hasDebt: Boolean
    ): ExtraSplit {
        val value = max(0.0, amount)
        val (goalPct, debtPct) = when {
            hasGoal && hasDebt -> 0.5 to 0.3
            hasGoal -> 0.7 to 0.0
            hasDebt -> 0.0 to 0.7
            else -> 0.0 to 0.0
        }
        val goal = round2(value * goalPct)
        val debt = round2(value * debtPct)
        return ExtraSplit(goal, debt, round2(value - goal - debt))
    }

    // --- 5. Projeção de estouro de orçamento ---

    data class BudgetProjection(
        val category: String,
        val limit: Double,
        val spent: Double,
        /** Dia do mês em que acaba no ritmo atual (null = não estoura). */
        val runsOutDay: Int?
    )

    fun budgetProjections(
        budgets: List<CategoryBudgetEntity>,
        transactions: List<TransactionEntity>,
        now: Long = System.currentTimeMillis()
    ): List<BudgetProjection> {
        val monthStart = FinanceInsights.startOfMonth(now)
        val day = max(1, FinanceInsights.dayOfMonth(now))
        val daysInMonth = FinanceInsights.daysInMonth(now)
        return budgets.map { budget ->
            val spent = transactions
                .filter {
                    it.type == "EXPENSE" && it.category == budget.category &&
                        it.date >= monthStart
                }
                .sumOf { it.amount }
            val dailyRate = spent / day
            val runsOut = when {
                budget.monthlyLimit <= 0 -> null
                spent >= budget.monthlyLimit -> day
                dailyRate <= 0 -> null
                else -> {
                    val projectedDay = ceil(budget.monthlyLimit / dailyRate).toInt()
                    if (projectedDay <= daysInMonth) projectedDay else null
                }
            }
            BudgetProjection(budget.category, budget.monthlyLimit, spent, runsOut)
        }.sortedBy { it.runsOutDay ?: Int.MAX_VALUE }
    }

    // --- 7. Simulador de renda extra ---

    /** Meses para a meta com e sem um extra mensal guardado. */
    fun extraIncomeEffect(
        goal: GoalEntity,
        currentMonthlySaving: Double,
        extraMonthly: Double
    ): Pair<Int?, Int?> {
        val remaining = max(0.0, goal.targetAmount - goal.currentAmount)
        fun months(saving: Double): Int? = when {
            remaining <= 0 -> 0
            saving > 0 -> ceil(remaining / saving).toInt()
            else -> null
        }
        return months(currentMonthlySaving) to
            months(currentMonthlySaving + max(0.0, extraMonthly))
    }

    // --- 10. Sequência de dias no azul ---

    data class BlueStreak(val current: Int, val record: Int)

    /**
     * Dias seguidos gastando até o teto diário (dias sem gasto contam).
     * Conta de hoje para trás; recorde nos últimos 90 dias.
     */
    fun blueStreak(
        transactions: List<TransactionEntity>,
        dailyAllowance: Double,
        now: Long = System.currentTimeMillis()
    ): BlueStreak {
        if (dailyAllowance <= 0) return BlueStreak(0, 0)
        val today = FinanceInsights.startOfDay(now)
        val spentByDay = transactions
            .filter { it.type == "EXPENSE" }
            .groupBy { FinanceInsights.startOfDay(it.date) }
            .mapValues { (_, group) -> group.sumOf { it.amount } }
        fun isBlue(dayStart: Long): Boolean =
            (spentByDay[dayStart] ?: 0.0) <= dailyAllowance

        var current = 0
        var day = today
        // Hoje ainda pode estar em andamento: se já estourou, conta
        // a partir de ontem sem zerar a sequência à toa.
        if (!isBlue(day)) day -= DAY_MS
        while (isBlue(day) && current < 365) {
            current++
            day -= DAY_MS
        }
        var record = current
        var run = 0
        for (offset in 89 downTo 0) {
            val d = today - offset * DAY_MS
            if (isBlue(d)) {
                run++
                if (run > record) record = run
            } else {
                run = 0
            }
        }
        return BlueStreak(current, record)
    }

    // --- 12. Carta do eu do futuro (local, sem IA) ---

    fun futureLetter(
        monthlyLeftover: Double,
        goal: GoalEntity?,
        debtTotal: Double
    ): String {
        val money = { v: Double -> Money.formatBrl(v) }
        val yearSaving = monthlyLeftover * 12
        val sb = StringBuilder()
        sb.append("Oi, eu daqui a um ano. ")
        if (monthlyLeftover > 0) {
            sb.append(
                "No seu ritmo de hoje, sobrando ${money(monthlyLeftover)} " +
                    "por mês, em 12 meses você junta ${money(yearSaving)} " +
                    "sem mudar nada. "
            )
        } else if (monthlyLeftover < 0) {
            sb.append(
                "No ritmo de hoje, faltando ${money(-monthlyLeftover)} " +
                    "por mês, em 12 meses o buraco chega a " +
                    "${money(-yearSaving)} — mas é exatamente para isso " +
                    "que o plano existe. "
            )
        } else {
            sb.append("Hoje o mês fecha no zero a zero. ")
        }
        if (goal != null && goal.targetAmount > goal.currentAmount) {
            val remaining = goal.targetAmount - goal.currentAmount
            sb.append(
                "Para \"${goal.title}\" faltam ${money(remaining)}: " +
                    if (monthlyLeftover > 0) {
                        "guardando a sobra, você chega lá em cerca de " +
                            "${ceil(remaining / monthlyLeftover).toInt()} meses. "
                    } else {
                        "com o plano de cortes, ela sai do papel. "
                    }
            )
        }
        if (debtTotal > 0) {
            sb.append(
                "E aquela dívida de ${money(debtTotal)}? Seguindo a " +
                    "ordem do plano, ela deixa de ser um peso e vira " +
                    "só uma lembrança. "
            )
        }
        sb.append("Cuida de mim aí: um dia de cada vez, dentro do teto.")
        return sb.toString()
    }

    private fun round2(value: Double): Double =
        kotlin.math.round(value * 100) / 100.0
}
