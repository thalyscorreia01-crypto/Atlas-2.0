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
    val improveFocus: String = "", // texto livre ou opção escolhida
    // --- 1.4.0: comida de verdade x lanche, feira, dia a dia, meta ---
    /** Onde come a comida de verdade: casa|marmita|restaurante|trabalho|misto. */
    val dailyFoodWhere: String = "",
    /** Comida de verdade por dia (sem lanche/delivery), em R$/dia. */
    val dailyFoodCost: Double = 0.0,
    /** Refeições de verdade fora de casa por semana e valor típico. */
    val mealsOutPerWeek: Double = 0.0,
    val mealTicket: Double = 0.0,
    /** Feira/mercado: frequência (semanal|quinzenal|mensal|nao), valor por vez. */
    val fairFrequency: String = "",
    val fairAmount: Double = 0.0,
    val fairWhere: String = "", // feira livre|mercado|atacadão|misto
    val fairWho: String = "", // eu|dividimos|outra pessoa
    /** Quanto sai do bolso da pessoa na feira, quando divide. */
    val fairMyShare: Double = 0.0,
    // Transporte detalhado
    val transportPerDay: Double = 0.0,
    val transportDaysPerWeek: Double = 0.0,
    val fuelMonthly: Double = 0.0,
    val vehicleMaintenanceMonthly: Double = 0.0,
    // Contas da casa detalhadas (fallback: householdBills)
    val waterBill: Double = 0.0,
    val energyBill: Double = 0.0,
    val internetBill: Double = 0.0,
    val phoneBill: Double = 0.0,
    // Dia a dia / estilo de vida
    val personalCareMonthly: Double = 0.0, // barbeiro, higiene
    val medicineMonthly: Double = 0.0,
    /** Quanto sai num fim de semana típico (sem bebida/apostas já contadas). */
    val weekendSpend: Double = 0.0,
    val familyHelpMonthly: Double = 0.0, // ajuda à família / presentes
    val churchMonthly: Double = 0.0, // dízimo/oferta (opcional)
    val clothesTimesPerYear: Double = 0.0,
    val clothesTicket: Double = 0.0,
    val kidsMonthly: Double = 0.0,
    val petsMonthly: Double = 0.0,
    val workCostsMonthly: Double = 0.0, // uniforme, ferramentas, lanche no trabalho
    val unexpectedMonthly: Double = 0.0, // imprevistos frequentes (média)
    // Meta: como pretende conseguir
    /** a_vista|financiamento|consorcio|cartao|vender|renda_extra|nao_sei */
    val goalPath: String = "",
    /** Quanto consegue guardar por mês para a meta. */
    val goalMonthlySaving: Double = 0.0,
    /** Entrada que quer dar (financiamento), além do já guardado. */
    val goalDownPayment: Double = 0.0,
    /** Prazo do financiamento/consórcio/parcelas do cartão, em meses. */
    val goalInstallmentMonths: Int = 0,
    /**
     * Taxa estimada editável: % ao mês no financiamento; % total de
     * taxa administrativa no consórcio. 0 = sem juros/taxa. É sempre
     * estimativa ajustável, nunca taxa inventada pelo app.
     */
    val goalRatePercent: Double = 0.0,
    /** Versão da entrevista respondida (2 = perguntas da 1.4.0). */
    val interviewVersion: Int = 0,
    /** Como a pessoa quer ser chamada (opcional, produto p/ todos). */
    val preferredName: String = "",
    /** Renda varia mês a mês (autônomo/MEI/bicos): usar média prudente. */
    val incomeVaries: Boolean = false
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
    val leftover: Double,
    /** Comida de verdade no mês (diária x 30 ou refeições fora). */
    val dailyFood: Double = 0.0,
    /** Feira/mercado no mês (já dentro do essencial). */
    val fair: Double = 0.0,
    /** Lanche + delivery no mês (separado da comida de verdade). */
    val snacksDelivery: Double = 0.0,
    /** Dia a dia: cuidados, lazer de fim de semana, família etc. */
    val lifestyle: Double = 0.0
) {
    fun percentOfIncome(value: Double): Double =
        if (income > 0) value / income * 100.0 else 0.0

    val essentialPercent: Double get() = percentOfIncome(essential)
    val foodOutPercent: Double get() = percentOfIncome(foodOut)
    val habitsPercent: Double get() = percentOfIncome(habits)
    val dailyFoodPercent: Double get() = percentOfIncome(dailyFood)
    val fairPercent: Double get() = percentOfIncome(fair)
    val snacksDeliveryPercent: Double get() = percentOfIncome(snacksDelivery)
    val lifestylePercent: Double get() = percentOfIncome(lifestyle)
    val leftoverPercent: Double get() = percentOfIncome(leftover)
    /** Teto diário estimado a partir da sobra (nunca negativo). */
    val dailyAllowance: Double get() = max(0.0, leftover) / 30.0
}

object InterviewLogic {

    /** Semanas por mês (média) para converter frequência semanal. */
    const val WEEKS_PER_MONTH = 4.33

    fun deliveryMonthly(a: InterviewAnswers): Double =
        max(0.0, a.deliveryTimesPerWeek) * max(0.0, a.deliveryTicket) * WEEKS_PER_MONTH

    /**
     * Comida de verdade no mês, separada de lanche/delivery: custo
     * diário x 30 ou, para quem come fora, refeições/semana x valor
     * típico. O valor diário explícito tem prioridade.
     */
    fun dailyFoodMonthly(a: InterviewAnswers): Double = when {
        a.dailyFoodCost > 0 -> a.dailyFoodCost * 30.0
        a.mealsOutPerWeek > 0 && a.mealTicket > 0 ->
            a.mealsOutPerWeek * a.mealTicket * WEEKS_PER_MONTH
        else -> 0.0
    }

    /** Feira/mercado no mês a partir da frequência; fallback: groceries. */
    fun fairMonthly(a: InterviewAnswers): Double {
        val perTime = when {
            a.fairWho.isNotBlank() && a.fairWho != "eu" && a.fairMyShare > 0 ->
                a.fairMyShare
            else -> max(0.0, a.fairAmount)
        }
        val times = when (a.fairFrequency) {
            "semanal" -> WEEKS_PER_MONTH
            "quinzenal" -> WEEKS_PER_MONTH / 2.0
            "mensal" -> 1.0
            else -> 0.0
        }
        val fromFair = perTime * times
        return if (fromFair > 0) fromFair else max(0.0, a.groceries)
    }

    /** Contas da casa: soma detalhada quando houver, senão o total antigo. */
    fun householdBillsMonthly(a: InterviewAnswers): Double {
        val detailed = max(0.0, a.waterBill) + max(0.0, a.energyBill) +
            max(0.0, a.internetBill) + max(0.0, a.phoneBill)
        return if (detailed > 0) detailed else max(0.0, a.householdBills)
    }

    /** Transporte no mês: detalhe (dia x dias ou combustível) ou total antigo. */
    fun transportMonthly(a: InterviewAnswers): Double {
        val byDay = max(0.0, a.transportPerDay) *
            max(0.0, a.transportDaysPerWeek) * WEEKS_PER_MONTH
        val vehicle = max(0.0, a.fuelMonthly) +
            max(0.0, a.vehicleMaintenanceMonthly)
        return when {
            byDay > 0 -> byDay
            vehicle > 0 -> vehicle
            else -> max(0.0, a.transport)
        }
    }

    /** Roupas/calçados no mês a partir de frequência anual x valor. */
    fun clothesMonthly(a: InterviewAnswers): Double =
        max(0.0, a.clothesTimesPerYear) * max(0.0, a.clothesTicket) / 12.0

    /** Lazer de fim de semana no mês (fim de semana típico x 4,33). */
    fun weekendMonthly(a: InterviewAnswers): Double =
        max(0.0, a.weekendSpend) * WEEKS_PER_MONTH

    /** Gastos do dia a dia mapeados na 1.4.0 (fora essencial/hábitos). */
    fun lifestyleMonthly(a: InterviewAnswers): Double =
        max(0.0, a.personalCareMonthly) + max(0.0, a.medicineMonthly) +
            weekendMonthly(a) + max(0.0, a.familyHelpMonthly) +
            max(0.0, a.churchMonthly) + clothesMonthly(a) +
            max(0.0, a.kidsMonthly) + max(0.0, a.petsMonthly) +
            max(0.0, a.workCostsMonthly) + max(0.0, a.unexpectedMonthly)

    fun portrait(a: InterviewAnswers): FinancialPortrait {
        val income = max(0.0, a.salary) + max(0.0, a.extraIncome) +
            max(0.0, a.foodVoucher) + max(0.0, a.transportVoucher)
        val fair = fairMonthly(a)
        val essential = max(0.0, a.housing) + householdBillsMonthly(a) +
            transportMonthly(a) + fair
        val dailyFood = dailyFoodMonthly(a)
        // Quem cozinha/marmita já paga a comida do dia dentro da feira:
        // mostrar separado, mas não contar duas vezes no total.
        val dailyFoodCounted =
            if (a.dailyFoodWhere == "casa" || a.dailyFoodWhere == "marmita") {
                0.0
            } else {
                dailyFood
            }
        val snacksDelivery = deliveryMonthly(a) + max(0.0, a.snacksMonthly)
        val foodOut = dailyFoodCounted + snacksDelivery
        val habits = InterviewAnswers.HABITS.sumOf { (key, _) -> a.habitMonthly(key) }
        val lifestyle = lifestyleMonthly(a)
        val debtPayment = max(0.0, a.debtMonthlyPayment)
        val totalOut = essential + foodOut + habits + lifestyle + debtPayment
        return FinancialPortrait(
            income = income,
            essential = essential,
            foodOut = foodOut,
            habits = habits,
            debtPayment = debtPayment,
            totalOut = totalOut,
            leftover = income - totalOut,
            dailyFood = dailyFood,
            fair = fair,
            snacksDelivery = snacksDelivery,
            lifestyle = lifestyle
        )
    }

    /**
     * Quanto do orçamento já foi mapeado pela entrevista (0..100),
     * para mostrar progresso: "já entendemos X% dos seus gastos".
     * Mede cobertura das áreas perguntadas, não precisão dos valores.
     */
    fun mappedPercent(a: InterviewAnswers): Int {
        val checks = listOf(
            a.salary > 0 || a.extraIncome > 0,
            a.housing > 0,
            householdBillsMonthly(a) > 0,
            transportMonthly(a) > 0 || a.transportMode == "A pé/bike",
            fairMonthly(a) > 0,
            dailyFoodMonthly(a) > 0,
            deliveryMonthly(a) > 0 || a.snacksMonthly > 0 ||
                a.deliveryTimesPerWeek == 0.0 && a.dailyFoodWhere.isNotBlank(),
            a.subscriptionsMonthly > 0 || a.habitsAnswered(),
            lifestyleMonthly(a) > 0,
            a.hasCard || a.cardLimit > 0 || a.interviewVersion >= 2,
            a.hasGoal || a.interviewVersion >= 2
        )
        return (checks.count { it } * 100 / checks.size).coerceIn(0, 100)
    }

    private fun InterviewAnswers.habitsAnswered(): Boolean =
        smokingMonthly > 0 || alcoholMonthly > 0 || bettingMonthly > 0 ||
            impulseMonthly > 0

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

    /**
     * Caminho escolhido para a meta: à vista, financiamento,
     * consórcio, cartão, vender algo, renda extra ou não sabe ainda.
     * Taxa só entra se a pessoa informar (estimativa editável).
     */
    data class GoalPathPlan(
        val path: String,
        val remaining: Double,
        /** Parcela estimada (financiamento/consórcio/cartão), se houver. */
        val installment: Double,
        val installmentMonths: Int,
        /** Total pago ao fim (entrada + parcelas ou valor à vista). */
        val totalPaid: Double,
        /** Juros/taxa estimados no total (0 sem taxa informada). */
        val interestTotal: Double,
        /** Quanto ainda falta juntar de entrada. */
        val entryGap: Double,
        /** Meses para juntar a entrada guardando o que consegue/mês. */
        val monthsToEntry: Int?,
        /** Meses para atingir à vista guardando o que consegue/mês. */
        val monthsAtSaving: Int?,
        /** Frase pronta explicando o caminho, com os números. */
        val summary: String
    )

    fun goalPathPlan(a: InterviewAnswers): GoalPathPlan? {
        if (!a.hasGoal || a.goalTarget <= 0) return null
        val money = { v: Double -> Money.formatBrl(v) }
        val name = a.goalName.ifBlank { "sua meta" }
        val saved = max(0.0, a.goalSaved)
        val remaining = max(0.0, a.goalTarget - saved)
        val saving = max(0.0, a.goalMonthlySaving)
        val monthsAtSaving = when {
            remaining <= 0 -> 0
            saving > 0 -> ceil(remaining / saving).toInt()
            else -> null
        }
        val path = a.goalPath.ifBlank { "a_vista" }
        return when (path) {
            "financiamento", "consorcio", "cartao" -> {
                val months = max(1, when {
                    a.goalInstallmentMonths > 0 -> a.goalInstallmentMonths
                    else -> a.goalMonths
                })
                val entryWanted = max(saved, max(0.0, a.goalDownPayment))
                val entryGap = max(0.0, entryWanted - saved)
                val financed = max(0.0, a.goalTarget - entryWanted)
                val rate = max(0.0, a.goalRatePercent)
                val installment = when {
                    financed <= 0 -> 0.0
                    path == "consorcio" ->
                        // Sem juros; taxa = % total de administração informada.
                        financed * (1.0 + rate / 100.0) / months
                    rate > 0 -> {
                        // Tabela Price com a taxa estimada informada.
                        val i = rate / 100.0
                        val factor = Math.pow(1.0 + i, months.toDouble())
                        financed * i * factor / (factor - 1.0)
                    }
                    else -> financed / months
                }
                val totalPaid = entryWanted + installment * months
                val interest = max(0.0, totalPaid - a.goalTarget)
                val pathLabel = when (path) {
                    "financiamento" -> "financiamento"
                    "consorcio" -> "consórcio"
                    else -> "parcelado no cartão"
                }
                val summary = buildString {
                    append("Caminho: $pathLabel para \"$name\" ")
                    append("(${money(a.goalTarget)}). ")
                    if (entryWanted > 0) {
                        append("Entrada de ${money(entryWanted)}")
                        if (entryGap > 0) {
                            append(" — faltam ${money(entryGap)} para ela")
                            if (saving > 0) {
                                append(
                                    ", cerca de " +
                                        "${ceil(entryGap / saving).toInt()} " +
                                        "meses guardando ${money(saving)}/mês"
                                )
                            }
                        } else {
                            append(" (você já tem guardado)")
                        }
                        append(". ")
                    }
                    append(
                        "Parcela estimada de ${money(installment)} " +
                            "em ${months}x"
                    )
                    if (rate > 0 && path == "financiamento") {
                        append(
                            " com a taxa estimada de " +
                                "${formatPlainRate(rate)}% ao mês que você " +
                                "informou (ajustável)"
                        )
                    } else if (rate > 0 && path == "consorcio") {
                        append(
                            " já com a taxa de administração estimada de " +
                                "${formatPlainRate(rate)}% que você informou"
                        )
                    } else if (path != "cartao") {
                        append(" sem juros na conta (informe uma taxa " +
                            "estimada para ver o custo real)")
                    }
                    append(". Total pago: ${money(totalPaid)}")
                    if (interest > 0) {
                        append(
                            " — ${money(interest)} a mais que o preço " +
                                "à vista"
                        )
                    }
                    append(
                        ". Essa parcela precisa caber no mês sem " +
                            "apertar o essencial."
                    )
                }
                GoalPathPlan(
                    path = path,
                    remaining = remaining,
                    installment = installment,
                    installmentMonths = months,
                    totalPaid = totalPaid,
                    interestTotal = interest,
                    entryGap = entryGap,
                    monthsToEntry = when {
                        entryGap <= 0 -> 0
                        saving > 0 -> ceil(entryGap / saving).toInt()
                        else -> null
                    },
                    monthsAtSaving = monthsAtSaving,
                    summary = summary
                )
            }
            else -> {
                val perMonth = remaining / max(1, a.goalMonths)
                val how = when (path) {
                    "vender" -> "vendendo algo para ajudar"
                    "renda_extra" -> "com renda extra"
                    "nao_sei" -> "do jeito que couber no seu mês"
                    else -> "juntando à vista"
                }
                val summary = buildString {
                    append("Caminho: $how para \"$name\" ")
                    append("(${money(a.goalTarget)}). ")
                    if (remaining <= 0) {
                        append("Você já juntou o valor todo. Meta batida!")
                    } else {
                        append("Faltam ${money(remaining)}")
                        if (saved > 0) {
                            append(" (já guardou ${money(saved)})")
                        }
                        append(
                            ". No prazo de ${max(1, a.goalMonths)} meses, " +
                                "são ${money(perMonth)}/mês"
                        )
                        if (saving > 0 && monthsAtSaving != null) {
                            append(
                                "; guardando ${money(saving)}/mês, " +
                                    "você chega em $monthsAtSaving meses"
                            )
                        }
                        append(
                            ". À vista você não paga juros — o preço " +
                                "final é o preço da meta."
                        )
                    }
                }
                GoalPathPlan(
                    path = path,
                    remaining = remaining,
                    installment = 0.0,
                    installmentMonths = 0,
                    totalPaid = a.goalTarget,
                    interestTotal = 0.0,
                    entryGap = 0.0,
                    monthsToEntry = 0,
                    monthsAtSaving = monthsAtSaving,
                    summary = summary
                )
            }
        }
    }

    private fun formatPlainRate(rate: Double): String =
        if (rate == rate.toLong().toDouble()) {
            rate.toLong().toString()
        } else {
            "%.2f".format(rate).replace('.', ',')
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

        if (a.incomeVaries) {
            items += "Sua renda varia: para o teto diário, pense no " +
                "mês mais fraco, não na média boa. Nos meses bons, a " +
                "diferença vira reserva ou meta."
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

        // Meta pelo caminho escolhido (à vista/financiamento/etc.)
        goalPathPlan(a)?.let { plan ->
            items += plan.summary
            if (plan.installment > 0 && p.leftover > 0 &&
                plan.installment > p.leftover
            ) {
                items += "Atenção: a parcela estimada " +
                    "(${money(plan.installment)}) é maior que sua sobra " +
                    "atual (${money(p.leftover)}/mês). Vale aumentar a " +
                    "entrada, alongar o prazo ou reduzir o valor da meta " +
                    "antes de fechar qualquer contrato."
            }
        }

        // Comida de verdade x lanche x feira (separados, sem duplicar)
        if (p.dailyFood > 0 || p.fair > 0 || p.snacksDelivery > 0) {
            items += "Sua comida no mês: comida de verdade " +
                "${money(p.dailyFood)}, feira/mercado ${money(p.fair)} e " +
                "lanche+delivery ${money(p.snacksDelivery)}. Separar " +
                "assim mostra onde dá para economizar sem passar fome: " +
                "geralmente é no lanche, não na comida."
        }
        if (p.lifestyle > 0) {
            items += "Gastos do dia a dia mapeados (cuidados, fim de " +
                "semana, família, roupas, imprevistos...): " +
                "${money(p.lifestyle)}/mês. É aqui que costuma morar " +
                "o vazamento invisível."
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
        val foodLine = if (p.dailyFood > 0 || p.snacksDelivery > 0) {
            " De comida de verdade são ${Money.formatBrl(p.dailyFood)}/mês" +
                " e de lanche+delivery ${Money.formatBrl(p.snacksDelivery)}/mês."
        } else {
            ""
        }
        return "Entra ${Money.formatBrl(p.income)} e sai " +
            "${Money.formatBrl(p.totalOut)} por mês no seu ritmo atual: " +
            balanceLine + feelingLine + foodLine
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
        expense("Contas da casa", householdBillsMonthly(a), 15, "Moradia")
        expense("Transporte", transportMonthly(a), 5, "Transporte")
        expense("Feira e mercado", fairMonthly(a), 5, "Alimentação")
        // Alimentação fora e hábitos entram como orçamento (não como
        // conta fixa): viram linhas de despesa para gerar o teto mensal,
        // mas com nome claro para a pessoa reconhecer na planilha.
        // Comida de verdade fora de casa vira linha própria; em casa
        // ela já está dentro da feira (não duplicar).
        if (a.dailyFoodWhere != "casa" && a.dailyFoodWhere != "marmita") {
            expense("Comida do dia a dia", dailyFoodMonthly(a), 5, "Alimentação")
        }
        expense("Delivery e lanches", deliveryMonthly(a) + max(0.0, a.snacksMonthly), 5, "Alimentação")
        expense("Cuidados pessoais", a.personalCareMonthly, 10, "Saúde")
        expense("Remédios", a.medicineMonthly, 10, "Saúde")
        expense("Lazer de fim de semana", weekendMonthly(a), 5, "Lazer")
        expense("Ajuda à família", a.familyHelpMonthly, 10, "Outros")
        expense("Igreja / dízimo", a.churchMonthly, 10, "Outros")
        expense("Roupas e calçados", clothesMonthly(a), 10, "Compras")
        expense("Filhos", a.kidsMonthly, 10, "Outros")
        expense("Pets", a.petsMonthly, 10, "Outros")
        expense("Custos para trabalhar", a.workCostsMonthly, 5, "Outros")
        expense("Imprevistos", a.unexpectedMonthly, 15, "Outros")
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
        val p = portrait(a)
        val food = p.fair +
            (if (a.dailyFoodWhere == "casa" || a.dailyFoodWhere == "marmita") {
                0.0
            } else {
                p.dailyFood
            }) + p.snacksDelivery
        if (food > 0) {
            val adjusted = if (a.reduceDelivery) {
                food - deliveryReductionSaving(a)
            } else {
                food
            }
            budgets["Alimentação"] = roundMoney(adjusted)
        }
        val transport = transportMonthly(a)
        if (transport > 0) budgets["Transporte"] = roundMoney(transport)
        val housing = max(0.0, a.housing) + householdBillsMonthly(a)
        if (housing > 0) budgets["Moradia"] = roundMoney(housing)
        if (a.subscriptionsMonthly > 0) {
            budgets["Assinaturas"] = roundMoney(a.subscriptionsMonthly)
        }
        val habits = max(0.0, a.smokingMonthly) + max(0.0, a.alcoholMonthly) +
            max(0.0, a.bettingMonthly) + max(0.0, a.impulseMonthly)
        val leisure = habits + weekendMonthly(a)
        if (leisure > 0) {
            val adjusted = leisure - habitReductionSaving(a)
            budgets["Lazer"] = roundMoney(max(0.0, adjusted))
        }
        val health = max(0.0, a.personalCareMonthly) +
            max(0.0, a.medicineMonthly)
        if (health > 0) budgets["Saúde"] = roundMoney(health)
        val clothes = clothesMonthly(a)
        if (clothes > 0) budgets["Compras"] = roundMoney(clothes)
        val other = max(0.0, a.familyHelpMonthly) +
            max(0.0, a.churchMonthly) + max(0.0, a.kidsMonthly) +
            max(0.0, a.petsMonthly) + max(0.0, a.workCostsMonthly) +
            max(0.0, a.unexpectedMonthly)
        if (other > 0) budgets["Outros"] = roundMoney(other)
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
