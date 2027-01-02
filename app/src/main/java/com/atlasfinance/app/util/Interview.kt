package com.atlasfinance.app.util

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Entrevista inicial inteligente do Atlas: antes da página principal,
 * o app conversa com a pessoa sobre renda, gastos do dia a dia
 * (alimentação fora, hábitos), dívidas, meta e reserva — e transforma
 * as respostas num retrato financeiro + plano de ação, alimentando
 * planilha, recorrentes, orçamentos e meta sem duplicar nada.
 *
 * Tudo aqui é cálculo puro a partir das respostas: nenhum número é
 * inventado. As respostas ficam só no aparelho (DataStore); só vão
 * para a IA se a pessoa usar a IA, no mesmo contexto mínimo do chat.
 */
data class InterviewAnswers(
    // Renda
    val salary: Double = 0.0,
    val salaryDay: Int = 5,
    val extraIncome: Double = 0.0, // bicos, benefícios, outras entradas
    val extraIncomeLabel: String = "Outras entradas",
    val extraIncomeDay: Int = 5,
    /** Vale/auxílio alimentação: dinheiro carimbado para comida. */
    val foodVoucher: Double = 0.0,
    val foodVoucherDay: Int = 1,
    val transportVoucher: Double = 0.0,
    val transportVoucherDay: Int = 1,
    /** Quanto a pessoa tem hoje (conta + dinheiro vivo), estimado. */
    val initialBalance: Double = 0.0,
    /** Fontes que já caíram neste mês (nomes: Salário, Vale alimentação...). */
    val receivedThisMonth: List<String> = emptyList(),
    // Essencial
    val housing: Double = 0.0, // aluguel/moradia
    val householdBills: Double = 0.0, // luz, água, internet, celular
    val transport: Double = 0.0,
    val groceries: Double = 0.0, // mercado / comida em casa
    // Alimentação fora
    val deliveryTimesPerWeek: Double = 0.0,
    val deliveryTicket: Double = 0.0, // valor típico por pedido
    val snacksMonthly: Double = 0.0, // lanche, restaurante, cafezinho
    // Hábitos (sem julgamento: só acompanhar se a pessoa quiser)
    val smokingMonthly: Double = 0.0,
    val alcoholMonthly: Double = 0.0,
    val bettingMonthly: Double = 0.0, // apostas/jogo
    val subscriptionsMonthly: Double = 0.0,
    val impulseMonthly: Double = 0.0, // compras por impulso
    /** Hábitos que a pessoa quer reduzir (chaves de [HABITS]). */
    val reduceHabits: List<String> = emptyList(),
    val reduceDelivery: Boolean = false,
    // Dívidas e cartão
    val hasCard: Boolean = false,
    val cardInvoice: Double = 0.0,
    val cardLimit: Double = 0.0,
    val cardDueDay: Int = 10,
    val cardClosingDay: Int = 3,
    /** Parcelas futuras já comprometidas no cartão (total e nº). */
    val cardFutureInstallmentsTotal: Double = 0.0,
    val cardFutureInstallmentsCount: Int = 0,
    val debtTotal: Double = 0.0,
    val debtMonthlyPayment: Double = 0.0,
    // Meta e reserva
    val hasGoal: Boolean = false,
    val goalName: String = "",
    val goalTarget: Double = 0.0,
    val goalMonths: Int = 6,
    val goalSaved: Double = 0.0, // já guardou quanto para a meta
    val emergencySaved: Double = 0.0, // reserva guardada hoje
    // Contexto da conversa (perguntas condicionais)
    val livesAlone: Boolean = false,
    val works: Boolean = true,
    val incomeSource: String = "", // salário, bicos, benefício, família
    val transportMode: String = "",
    val cooksAtHome: Boolean = true,
    // Como se sente / foco
    val feeling: String = "", // "apertado" | "ok" | "sobrando"
    val improveFocus: String = "" // texto livre ou opção escolhida
) {
    companion object {
        /** Hábitos perguntados, na ordem da entrevista. */
        val HABITS = listOf(
            "cigarro" to "Cigarro / vape",
            "bebida" to "Bebida",
            "apostas" to "Apostas / jogo",
            "assinaturas" to "Assinaturas",
            "impulso" to "Compras por impulso"
        )
    }

    fun habitMonthly(key: String): Double = when (key) {
        "cigarro" -> smokingMonthly
        "bebida" -> alcoholMonthly
        "apostas" -> bettingMonthly
        "assinaturas" -> subscriptionsMonthly
        "impulso" -> impulseMonthly
        else -> 0.0
    }.coerceAtLeast(0.0)
}

/** Retrato financeiro calculado das respostas. */
data class FinancialPortrait(
    val income: Double,
    val essential: Double,
    val foodOut: Double,
    val habits: Double,
    val debtPayment: Double,
    val totalOut: Double,
    val leftover: Double
) {
    fun percentOfIncome(value: Double): Double =
        if (income > 0) value / income * 100.0 else 0.0

    val essentialPercent: Double get() = percentOfIncome(essential)
    val foodOutPercent: Double get() = percentOfIncome(foodOut)
    val habitsPercent: Double get() = percentOfIncome(habits)
    val leftoverPercent: Double get() = percentOfIncome(leftover)
    /** Teto diário estimado a partir da sobra (nunca negativo). */
    val dailyAllowance: Double get() = max(0.0, leftover) / 30.0
}

object InterviewLogic {

    /** Semanas por mês (média) para converter frequência semanal. */
    const val WEEKS_PER_MONTH = 4.33

    fun deliveryMonthly(a: InterviewAnswers): Double =
        max(0.0, a.deliveryTimesPerWeek) * max(0.0, a.deliveryTicket) * WEEKS_PER_MONTH

    fun portrait(a: InterviewAnswers): FinancialPortrait {
        val income = max(0.0, a.salary) + max(0.0, a.extraIncome) +
            max(0.0, a.foodVoucher) + max(0.0, a.transportVoucher)
        val essential = max(0.0, a.housing) + max(0.0, a.householdBills) +
            max(0.0, a.transport) + max(0.0, a.groceries)
        val foodOut = deliveryMonthly(a) + max(0.0, a.snacksMonthly)
        val habits = InterviewAnswers.HABITS.sumOf { (key, _) -> a.habitMonthly(key) }
        val debtPayment = max(0.0, a.debtMonthlyPayment)
        val totalOut = essential + foodOut + habits + debtPayment
        return FinancialPortrait(
            income = income,
            essential = essential,
            foodOut = foodOut,
            habits = habits,
            debtPayment = debtPayment,
            totalOut = totalOut,
            leftover = income - totalOut
        )
    }

    /**
     * Quanto guardar por semana/mês para a meta no prazo escolhido,
     * já descontando o que a pessoa guardou. Null sem meta válida.
     */
    data class GoalPlan(
        val remaining: Double,
        val perMonth: Double,
        val perWeek: Double,
        /** Meses para atingir guardando [monthlySaving] (null se não der). */
        val monthsAtSaving: Int?
    )

    fun goalPlan(a: InterviewAnswers, monthlySaving: Double): GoalPlan? {
        if (!a.hasGoal || a.goalTarget <= 0) return null
        val remaining = max(0.0, a.goalTarget - max(0.0, a.goalSaved))
        val months = max(1, a.goalMonths)
        val perMonth = remaining / months
        return GoalPlan(
            remaining = remaining,
            perMonth = perMonth,
            perWeek = perMonth / WEEKS_PER_MONTH,
            monthsAtSaving = when {
                remaining <= 0 -> 0
                monthlySaving > 0 -> ceil(remaining / monthlySaving).toInt()
                else -> null
            }
        )
    }

    /** Economia mensal se reduzir o delivery pela metade. */
    fun deliveryReductionSaving(a: InterviewAnswers): Double =
        deliveryMonthly(a) / 2.0

    /** Economia mensal estimada cortando 30% dos hábitos marcados. */
    fun habitReductionSaving(a: InterviewAnswers): Double =
        a.reduceHabits.sumOf { a.habitMonthly(it) } * 0.3

    /** Reserva de emergência ideal: 3 meses do essencial. */
    fun emergencyTarget(a: InterviewAnswers): Double =
        portrait(a).essential * 3.0

    /**
     * Plano de ação inicial, priorizado e concreto, só com números
     * das respostas. Frases curtas em pt-BR, sem moralismo.
     */
    fun actionPlan(a: InterviewAnswers): List<String> {
        val p = portrait(a)
        val items = mutableListOf<String>()
        val money = { v: Double -> Money.formatBrl(v) }

        if (p.income <= 0) {
            items += "Me conta quanto entra por mês que eu monto seu plano " +
                "com números de verdade."
            return items
        }

        if (p.leftover < 0) {
            items += "Hoje sai ${money(-p.leftover)} a mais do que entra. " +
                "O primeiro passo é fechar esse buraco — os itens abaixo " +
                "mostram onde dá para respirar."
        } else {
            items += "Sobram ${money(p.leftover)} por mês no seu ritmo atual: " +
                "cerca de ${money(p.dailyAllowance)} por dia de teto " +
                "para gastar sem apertar o mês."
        }

        // Meta
        val savingCapacity = max(0.0, p.leftover)
        goalPlan(a, savingCapacity)?.let { plan ->
            val name = a.goalName.ifBlank { "sua meta" }
            when {
                plan.remaining <= 0 ->
                    items += "Você já juntou o valor de \"$name\". " +
                        "Meta batida — bora escolher a próxima?"
                savingCapacity >= plan.perMonth ->
                    items += "Para \"$name\" (${money(a.goalTarget)}), guardando " +
                        "${money(plan.perWeek)} por semana você chega lá em " +
                        "${max(1, a.goalMonths)} meses — e cabe na sua sobra atual."
                plan.monthsAtSaving != null ->
                    items += "Para \"$name\" faltam ${money(plan.remaining)}. " +
                        "Guardando toda a sua sobra (${money(savingCapacity)}/mês), " +
                        "você atinge em ${plan.monthsAtSaving} meses; " +
                        "no prazo de ${max(1, a.goalMonths)} meses seriam " +
                        "${money(plan.perWeek)} por semana."
                else ->
                    items += "Para \"$name\" faltam ${money(plan.remaining)} " +
                        "(${money(plan.perWeek)} por semana em " +
                        "${max(1, a.goalMonths)} meses). Primeiro precisamos " +
                        "fazer sobrar — veja os cortes abaixo."
            }
        }

        // Delivery
        if (a.reduceDelivery && deliveryMonthly(a) > 0) {
            val saving = deliveryReductionSaving(a)
            items += "Delivery hoje: ${money(deliveryMonthly(a))}/mês. " +
                "Pedindo metade das vezes, libera ${money(saving)}/mês" +
                if (a.hasGoal && a.goalTarget > 0) {
                    " — em um ano são ${money(saving * 12)} para a sua meta."
                } else {
                    " — em um ano são ${money(saving * 12)}."
                }
        }

        // Hábitos que a pessoa quer reduzir
        val habitSaving = habitReductionSaving(a)
        if (habitSaving > 0) {
            val names = a.reduceHabits.mapNotNull { key ->
                InterviewAnswers.HABITS.firstOrNull { it.first == key }?.second
            }.joinToString(", ").lowercase()
            items += "Nos hábitos que você quer reduzir ($names), cortar " +
                "30% libera cerca de ${money(habitSaving)}/mês. " +
                "Sem pressa e sem culpa: o Atlas só acompanha e mostra " +
                "o progresso."
        }

        // Dívida / cartão
        if (a.debtTotal > 0 && a.debtMonthlyPayment > 0) {
            val months = ceil(a.debtTotal / a.debtMonthlyPayment).toInt()
            items += "Sua dívida de ${money(a.debtTotal)}, pagando " +
                "${money(a.debtMonthlyPayment)}/mês, acaba em cerca de " +
                "$months meses (sem contar juros). Quitar dívida cara " +
                "vem antes de guardar para meta."
        }
        if (a.hasCard && (a.cardInvoice > 0 || a.cardLimit > 0)) {
            val committed = a.cardInvoice + a.cardFutureInstallmentsTotal
            val free = a.cardLimit - committed
            items += "Seu cartão: fatura atual de ${money(a.cardInvoice)}" +
                if (a.cardFutureInstallmentsTotal > 0) {
                    " + ${money(a.cardFutureInstallmentsTotal)} em parcelas " +
                        "futuras já comprometidas"
                } else {
                    ""
                } +
                if (a.cardLimit > 0) {
                    ". Do limite de ${money(a.cardLimit)}, sobram " +
                        "${money(maxOf(0.0, free))} livres de verdade. "
                } else {
                    ". "
                } +
                "A fatura vence dia ${a.cardDueDay.coerceIn(1, 31)} e o " +
                "lembrete fica ligado para não pagar juros à toa."
        }

        // Reserva
        val target = emergencyTarget(a)
        if (target > 0 && a.emergencySaved < target) {
            items += "Reserva de emergência ideal para você: " +
                "${money(target)} (3 meses do essencial). Hoje você tem " +
                "${money(max(0.0, a.emergencySaved))} guardado — " +
                "qualquer valor por mês já começa a construir."
        } else if (target > 0) {
            items += "Sua reserva já cobre 3 meses do essencial. " +
                "Isso é uma baita segurança."
        }

        return items
    }

    /** Texto de boas-vindas local (sem IA), a partir do retrato. */
    fun welcomeText(a: InterviewAnswers): String {
        val p = portrait(a)
        if (p.income <= 0) {
            return "Pronto! Conforme você for lançando seus gastos e " +
                "receitas, eu vou montando seu retrato financeiro e " +
                "te ajudando a decidir melhor."
        }
        val feelingLine = when (a.feeling) {
            "apertado" -> "Você disse que está apertado — vamos organizar " +
                "isso passo a passo, sem julgamento."
            "sobrando" -> "Você disse que está sobrando — ótimo momento " +
                "para fazer esse dinheiro trabalhar por você."
            else -> "Vamos deixar seu dinheiro organizado para você " +
                "decidir com calma."
        }
        val balanceLine = if (p.leftover >= 0) {
            "sobram ${Money.formatBrl(p.leftover)}. "
        } else {
            "faltam ${Money.formatBrl(-p.leftover)}. "
        }
        return "Entra ${Money.formatBrl(p.income)} e sai " +
            "${Money.formatBrl(p.totalOut)} por mês no seu ritmo atual: " +
            balanceLine + feelingLine
    }

    /**
     * Converte as respostas na planilha do app: receitas/despesas viram
     * recorrentes automáticas e orçamentos; cartão e dívida entram
     * cadastrados. Reaproveita o sync sem duplicar da 1.2.0.
     */
    fun toSpreadsheet(a: InterviewAnswers): SpreadsheetData {
        val incomes = mutableListOf<SpreadsheetRow>()
        if (a.salary > 0) {
            incomes += SpreadsheetRow(
                name = "Salário", amount = a.salary,
                day = a.salaryDay.coerceIn(1, 31), category = "Salário"
            )
        }
        if (a.extraIncome > 0) {
            incomes += SpreadsheetRow(
                name = a.extraIncomeLabel.ifBlank { "Outras entradas" },
                amount = a.extraIncome,
                day = a.extraIncomeDay.coerceIn(1, 31), category = "Freelance"
            )
        }
        if (a.foodVoucher > 0) {
            incomes += SpreadsheetRow(
                name = "Vale alimentação", amount = a.foodVoucher,
                day = a.foodVoucherDay.coerceIn(1, 31), category = "Alimentação"
            )
        }
        if (a.transportVoucher > 0) {
            incomes += SpreadsheetRow(
                name = "Vale transporte", amount = a.transportVoucher,
                day = a.transportVoucherDay.coerceIn(1, 31), category = "Transporte"
            )
        }

        val expenses = mutableListOf<SpreadsheetRow>()
        fun expense(name: String, amount: Double, day: Int, category: String) {
            if (amount > 0) {
                expenses += SpreadsheetRow(
                    name = name, amount = amount,
                    day = day.coerceIn(1, 31), category = category
                )
            }
        }
        expense("Moradia", a.housing, 10, "Moradia")
        expense("Contas da casa", a.householdBills, 15, "Moradia")
        expense("Transporte", a.transport, 5, "Transporte")
        expense("Mercado", a.groceries, 5, "Alimentação")
        // Alimentação fora e hábitos entram como orçamento (não como
        // conta fixa): viram linhas de despesa para gerar o teto mensal,
        // mas com nome claro para a pessoa reconhecer na planilha.
        expense("Delivery e lanches", deliveryMonthly(a) + max(0.0, a.snacksMonthly), 5, "Alimentação")
        expense("Assinaturas", a.subscriptionsMonthly, 10, "Assinaturas")
        val otherHabits = a.smokingMonthly + a.alcoholMonthly +
            a.bettingMonthly + a.impulseMonthly
        expense("Hábitos", max(0.0, otherHabits), 5, "Lazer")
        expense("Parcela de dívida", a.debtMonthlyPayment, a.cardDueDay, "Outros")

        val cards = if (a.hasCard) {
            listOf(
                SpreadsheetRow(
                    name = "Cartão de crédito", amount = max(0.0, a.cardInvoice),
                    day = a.cardDueDay.coerceIn(1, 31), category = "Cartão de crédito"
                )
            )
        } else {
            emptyList()
        }
        val debts = if (a.debtTotal > 0) {
            listOf(
                SpreadsheetRow(
                    name = "Dívida", amount = a.debtTotal,
                    day = a.cardDueDay.coerceIn(1, 31), category = "Outros"
                )
            )
        } else {
            emptyList()
        }
        return SpreadsheetData(
            incomes = incomes, expenses = expenses, cards = cards, debts = debts
        )
    }

    /**
     * Orçamentos mensais sugeridos a partir das respostas. Delivery e
     * hábitos ganham teto um pouco abaixo do atual só se a pessoa
     * disse que quer reduzir; senão o teto é o gasto atual.
     */
    fun suggestedBudgets(a: InterviewAnswers): Map<String, Double> {
        val budgets = linkedMapOf<String, Double>()
        val food = max(0.0, a.groceries) + deliveryMonthly(a) +
            max(0.0, a.snacksMonthly)
        if (food > 0) {
            val adjusted = if (a.reduceDelivery) {
                food - deliveryReductionSaving(a)
            } else {
                food
            }
            budgets["Alimentação"] = roundMoney(adjusted)
        }
        if (a.transport > 0) budgets["Transporte"] = roundMoney(a.transport)
        val housing = max(0.0, a.housing) + max(0.0, a.householdBills)
        if (housing > 0) budgets["Moradia"] = roundMoney(housing)
        if (a.subscriptionsMonthly > 0) {
            budgets["Assinaturas"] = roundMoney(a.subscriptionsMonthly)
        }
        val habits = max(0.0, a.smokingMonthly) + max(0.0, a.alcoholMonthly) +
            max(0.0, a.bettingMonthly) + max(0.0, a.impulseMonthly)
        if (habits > 0) {
            val adjusted = habits - habitReductionSaving(a)
            budgets["Lazer"] = roundMoney(max(0.0, adjusted))
        }
        return budgets
    }

    /** Prazo da meta em millis a partir de hoje + meses escolhidos. */
    fun goalDeadlineMillis(a: InterviewAnswers, now: Long): Long =
        FinanceInsights.addMonths(now, max(1, a.goalMonths))

    private fun roundMoney(value: Double): Double =
        kotlin.math.round(value * 100) / 100.0

    /** Percentual formatado sem casa decimal (ex.: "42%"). */
    fun percentLabel(percent: Double): String =
        "${min(999.0, max(0.0, percent)).toInt()}%"
}
