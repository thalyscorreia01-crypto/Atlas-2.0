package com.atlasfinance.app.util

/**
 * Fluxo da entrevista como lógica pura e testável.
 *
 * Correção da 1.4.1 (feedback real no aparelho): tocar em "Não" só
 * zerava os campos e a conversa não continuava — a pessoa ainda
 * precisava achar o botão "Continuar" no rodapé. Agora "não" é uma
 * resposta completa: zera a categoria E avança para a próxima tela,
 * sem pedir valor e sem confirmação extra (botão ou voz).
 *
 * O avanço é pela IDENTIDADE da tela atual na fila recalculada com
 * as respostas já atualizadas, nunca por índice guardado: quando uma
 * resposta insere/remove telas (meta sim/não, bloco opcional,
 * complemento), o índice antigo apontava para a tela errada.
 */
enum class InterviewStep(val block: String) {
    Welcome("Começando"),
    Objective("Você"),
    Income("Seu dinheiro"),
    Vouchers("Seu dinheiro"),
    ReceivedBalance("Seu dinheiro"),
    Housing("Casa"),
    DailyFood("Comida"),
    Fair("Comida"),
    SnacksDelivery("Comida"),
    Transport("Dia a dia"),
    Habit("Dia a dia"),
    Card("Cartão e dívidas"),
    Debt("Cartão e dívidas"),
    Goal("Sua meta"),
    GoalPath("Sua meta"),
    OptionalGate("Quase lá"),
    BillsDetail("Conhecer melhor"),
    Subscriptions("Conhecer melhor"),
    Weekend("Conhecer melhor"),
    PersonalCare("Conhecer melhor"),
    FamilyChurch("Conhecer melhor"),
    Clothes("Conhecer melhor"),
    KidsPets("Conhecer melhor"),
    WorkUnexpected("Conhecer melhor"),
    Emergency("Conhecer melhor"),
    Portrait("Seu retrato")
}

object InterviewFlow {

    val optionalSteps = listOf(
        InterviewStep.BillsDetail, InterviewStep.Subscriptions,
        InterviewStep.Weekend, InterviewStep.PersonalCare,
        InterviewStep.FamilyChurch, InterviewStep.Clothes,
        InterviewStep.KidsPets, InterviewStep.WorkUnexpected,
        InterviewStep.Emergency
    )

    /**
     * Telas em que "não" é resposta completa: zera a categoria e
     * avança na hora, sem valor e sem confirmação. Vale para o botão
     * e para a voz. Fora daqui (renda, saldo, objetivo...), um "não"
     * falado é ambíguo e a tela pede para usar os botões, em vez de
     * avançar fingindo que entendeu.
     */
    val autoNoSteps: Set<InterviewStep> = setOf(
        InterviewStep.Vouchers, InterviewStep.Housing,
        InterviewStep.DailyFood, InterviewStep.Fair,
        InterviewStep.SnacksDelivery, InterviewStep.Transport,
        InterviewStep.Habit, InterviewStep.Card, InterviewStep.Debt,
        InterviewStep.Goal, InterviewStep.OptionalGate,
        InterviewStep.BillsDetail, InterviewStep.Subscriptions,
        InterviewStep.Weekend, InterviewStep.PersonalCare,
        InterviewStep.FamilyChurch, InterviewStep.Clothes,
        InterviewStep.KidsPets, InterviewStep.WorkUnexpected,
        InterviewStep.Emergency
    )

    fun stepsFor(
        a: InterviewAnswers,
        complement: Boolean,
        optionalAccepted: Boolean
    ): List<InterviewStep> {
        val steps = mutableListOf(InterviewStep.Welcome)
        if (complement) {
            // Só o que faltou na entrevista anterior.
            steps += InterviewStep.DailyFood
            steps += InterviewStep.Fair
            steps += if (a.hasGoal) {
                InterviewStep.GoalPath
            } else {
                InterviewStep.Goal
            }
            if (a.hasGoal) steps += InterviewStep.Objective
        } else {
            // Começa pelo que a pessoa quer; os números vêm depois,
            // conectados a esse objetivo.
            steps += InterviewStep.Objective
            steps += InterviewStep.Income
            steps += InterviewStep.Vouchers
            steps += InterviewStep.ReceivedBalance
            steps += InterviewStep.Housing
            steps += InterviewStep.DailyFood
            steps += InterviewStep.Fair
            steps += InterviewStep.SnacksDelivery
            steps += InterviewStep.Transport
            steps += InterviewStep.Habit
            steps += InterviewStep.Card
            steps += InterviewStep.Debt
            steps += InterviewStep.Goal
            if (a.hasGoal) steps += InterviewStep.GoalPath
        }
        steps += InterviewStep.OptionalGate
        if (optionalAccepted) steps += optionalSteps
        steps += InterviewStep.Portrait
        return steps
    }

    /**
     * Próxima tela depois de [current], com a fila recalculada a
     * partir das respostas JÁ atualizadas ([answersAfter]). Se a tela
     * atual saiu da fila (ex.: complemento sem meta), cai no retrato
     * em vez de travar ou voltar.
     */
    fun nextStep(
        current: InterviewStep,
        answersAfter: InterviewAnswers,
        complement: Boolean,
        optionalAccepted: Boolean
    ): InterviewStep {
        if (current == InterviewStep.Portrait) return InterviewStep.Portrait
        val steps = stepsFor(answersAfter, complement, optionalAccepted)
        val index = steps.indexOf(current)
        if (index < 0) return InterviewStep.Portrait
        return steps.getOrElse(index + 1) { InterviewStep.Portrait }
    }

    /** "Não" nesta tela: categoria zerada como informação válida. */
    fun applyNo(step: InterviewStep, a: InterviewAnswers): InterviewAnswers =
        when (step) {
            InterviewStep.Vouchers -> a.copy(
                foodVoucher = 0.0, transportVoucher = 0.0,
                receivedThisMonth = a.receivedThisMonth -
                    setOf("Vale alimentação", "Vale transporte")
            )
            InterviewStep.Housing -> a.copy(housing = 0.0)
            InterviewStep.DailyFood -> a.copy(
                dailyFoodCost = 0.0, mealsOutPerWeek = 0.0, mealTicket = 0.0
            )
            InterviewStep.Fair -> a.copy(
                fairFrequency = "nao", fairAmount = 0.0,
                fairMyShare = 0.0, groceries = 0.0
            )
            InterviewStep.SnacksDelivery -> a.copy(
                deliveryTimesPerWeek = 0.0, deliveryTicket = 0.0,
                snacksMonthly = 0.0, reduceDelivery = false
            )
            InterviewStep.Transport -> a.copy(
                transportMode = "A pé/bike", transport = 0.0,
                transportPerDay = 0.0, transportDaysPerWeek = 0.0,
                fuelMonthly = 0.0, vehicleMaintenanceMonthly = 0.0
            )
            InterviewStep.Habit -> a.copy(
                smokingMonthly = 0.0, alcoholMonthly = 0.0,
                bettingMonthly = 0.0, impulseMonthly = 0.0,
                reduceHabits = emptyList()
            )
            InterviewStep.Card -> a.copy(
                hasCard = false, cardInvoice = 0.0, cardLimit = 0.0,
                cardFutureInstallmentsTotal = 0.0,
                cardFutureInstallmentsCount = 0
            )
            InterviewStep.Debt -> a.copy(
                debtTotal = 0.0, debtMonthlyPayment = 0.0
            )
            InterviewStep.Goal -> a.copy(hasGoal = false)
            InterviewStep.BillsDetail -> a.copy(
                waterBill = 0.0, energyBill = 0.0,
                internetBill = 0.0, phoneBill = 0.0, householdBills = 0.0
            )
            InterviewStep.Subscriptions -> a.copy(subscriptionsMonthly = 0.0)
            InterviewStep.Weekend -> a.copy(weekendSpend = 0.0)
            InterviewStep.PersonalCare -> a.copy(
                personalCareMonthly = 0.0, medicineMonthly = 0.0
            )
            InterviewStep.FamilyChurch -> a.copy(
                familyHelpMonthly = 0.0, churchMonthly = 0.0
            )
            InterviewStep.Clothes -> a.copy(
                clothesTimesPerYear = 0.0, clothesTicket = 0.0
            )
            InterviewStep.KidsPets -> a.copy(
                kidsMonthly = 0.0, petsMonthly = 0.0
            )
            InterviewStep.WorkUnexpected -> a.copy(
                workCostsMonthly = 0.0, unexpectedMonthly = 0.0
            )
            InterviewStep.Emergency -> a.copy(emergencySaved = 0.0)
            else -> a
        }

    /**
     * Aplica uma resposta falada já interpretada. "Não" usa o mesmo
     * [applyNo] do botão — um caminho só, sem divergência.
     */
    fun applySpoken(
        step: InterviewStep,
        a: InterviewAnswers,
        heard: SpokenAnswer
    ): InterviewAnswers {
        if (heard.yes == false) return applyNo(step, a)
        val amount = heard.amount ?: 0.0
        return when (step) {
            InterviewStep.Income -> if (amount > 0) {
                if (a.works) a.copy(salary = amount)
                else a.copy(extraIncome = amount)
            } else a
            InterviewStep.Vouchers -> if (amount > 0) {
                a.copy(foodVoucher = amount)
            } else a
            InterviewStep.ReceivedBalance -> if (amount > 0) {
                a.copy(initialBalance = amount)
            } else a
            InterviewStep.Housing -> a.copy(
                livesAlone = heard.livesAlone ?: a.livesAlone,
                housing = if (amount > 0) amount else a.housing
            )
            InterviewStep.DailyFood -> if (amount > 0) {
                a.copy(dailyFoodCost = amount)
            } else a
            InterviewStep.Fair -> if (amount > 0) {
                a.copy(
                    fairAmount = amount,
                    fairFrequency = a.fairFrequency
                        .takeIf { it.isNotBlank() && it != "nao" }
                        ?: "semanal"
                )
            } else a
            InterviewStep.SnacksDelivery -> if (amount > 0) {
                a.copy(snacksMonthly = amount)
            } else a
            InterviewStep.Transport -> if (amount > 0) {
                a.copy(transport = amount)
            } else a
            InterviewStep.Card -> a.copy(
                hasCard = true,
                cardInvoice = if (amount > 0) amount else a.cardInvoice
            )
            InterviewStep.Debt -> if (amount > 0) {
                a.copy(debtTotal = amount)
            } else a
            InterviewStep.Goal -> a.copy(
                hasGoal = true,
                goalTarget = if (amount > 0) amount else a.goalTarget
            )
            InterviewStep.GoalPath -> if (amount > 0) {
                a.copy(goalMonthlySaving = amount)
            } else a
            InterviewStep.Subscriptions -> if (amount > 0) {
                a.copy(subscriptionsMonthly = amount)
            } else a
            InterviewStep.Weekend -> if (amount > 0) {
                a.copy(weekendSpend = amount)
            } else a
            InterviewStep.PersonalCare -> if (amount > 0) {
                a.copy(personalCareMonthly = amount)
            } else a
            InterviewStep.FamilyChurch -> if (amount > 0) {
                a.copy(familyHelpMonthly = amount)
            } else a
            InterviewStep.Clothes -> if (amount > 0) {
                a.copy(clothesTicket = amount)
            } else a
            InterviewStep.WorkUnexpected -> if (amount > 0) {
                a.copy(workCostsMonthly = amount)
            } else a
            InterviewStep.Emergency -> if (amount > 0) {
                a.copy(emergencySaved = amount)
            } else a
            else -> a
        }
    }

    /** Renda mensal total das respostas (para percentuais na hora). */
    fun incomeTotal(a: InterviewAnswers): Double =
        maxOf(0.0, a.salary) + maxOf(0.0, a.extraIncome) +
            maxOf(0.0, a.foodVoucher) + maxOf(0.0, a.transportVoucher)

    /** "Isso é uns 18% do que entra." — recompensa imediata da resposta. */
    fun incomeShareHint(amount: Double, a: InterviewAnswers): String {
        val income = incomeTotal(a)
        if (amount <= 0 || income <= 0) return ""
        val percent = (amount / income * 100).toInt()
        if (percent <= 0) return ""
        return " Isso é uns $percent% do que entra no mês."
    }

    /**
     * Micro-comentário de consultor reagindo ao que já foi respondido,
     * mostrado no topo da tela e lido junto com a pergunta. Só usa
     * números das respostas; vazio quando ainda não há o que comentar.
     */
    fun reactionFor(step: InterviewStep, a: InterviewAnswers): String {
        val money = { v: Double -> Money.formatBrl(v) }
        return when (step) {
            InterviewStep.Income -> when {
                a.improveFocus.isNotBlank() ->
                    "Você quer ${a.improveFocus.lowercase()}. " +
                        "Então vamos ver quanto entra pra montar esse caminho."
                else -> ""
            }
            InterviewStep.Vouchers -> {
                val income = maxOf(0.0, a.salary) + maxOf(0.0, a.extraIncome)
                if (income > 0) {
                    "Beleza: entram cerca de ${money(income)} por mês. " +
                        "Junto disso vem algum dinheiro carimbado?"
                } else ""
            }
            InterviewStep.ReceivedBalance -> when {
                a.foodVoucher > 0 && a.salary > 0 ->
                    "Entendi: tem salário e vale alimentação, " +
                        "chegando em dias diferentes. " +
                        "Me conta o que já caiu pra eu não contar duas vezes."
                incomeTotal(a) > 0 ->
                    "Agora a parte que muda tudo: o que desse dinheiro " +
                        "já está na sua mão?"
                else -> ""
            }
            InterviewStep.Housing -> when {
                a.receivedThisMonth.isNotEmpty() ->
                    "Boa, já caiu ${a.receivedThisMonth.joinToString(" e ")} " +
                        "e falta o resto. Vamos ao seu maior custo fixo: a casa."
                a.initialBalance > 0 ->
                    "Você tem cerca de ${money(a.initialBalance)} hoje. " +
                        "Vamos ao seu maior custo fixo: a casa."
                else -> ""
            }
            InterviewStep.DailyFood -> when {
                a.housing > 0 && a.livesAlone ->
                    "Morando sozinho, ${money(a.housing)} de aluguel. " +
                        "E pra comer no dia a dia, como você se vira?"
                a.housing > 0 ->
                    "Sua parte da casa é ${money(a.housing)}. " +
                        "E pra comer no dia a dia, como você se vira?"
                else ->
                    "Sem aluguel pesando já ajuda muito. " +
                        "E pra comer no dia a dia, como você se vira?"
            }
            InterviewStep.Fair -> when (a.dailyFoodWhere) {
                "casa", "marmita" ->
                    "Cozinhando em casa, a feira é onde sua comida " +
                        "nasce. Vamos a ela."
                "restaurante", "trabalho" ->
                    "Comendo fora no dia a dia, a feira costuma ser " +
                        "menor. Mesmo assim, você faz?"
                else -> ""
            }
            InterviewStep.SnacksDelivery -> {
                val fair = InterviewLogic.fairMonthly(a)
                if (fair > 0) {
                    "Feira de uns ${money(fair)} por mês, anotado. " +
                        "Agora o outro lado da comida: o lanche."
                } else {
                    "Agora o outro lado da comida: o lanche."
                }
            }
            InterviewStep.Transport -> {
                val snacks = InterviewLogic.deliveryMonthly(a) +
                    maxOf(0.0, a.snacksMonthly)
                when {
                    snacks > 0 ->
                        "Lanche e delivery somam uns ${money(snacks)} " +
                            "por mês — guarda esse número. E pra se " +
                            "locomover, como você faz?"
                    a.fairFrequency == "nao" || snacks == 0.0 ->
                        "Sem lanche pesando, ponto pra você. " +
                            "E pra se locomover, como você faz?"
                    else -> ""
                }
            }
            InterviewStep.Habit -> {
                val transport = InterviewLogic.transportMonthly(a)
                if (transport > 0) {
                    "Transporte de uns ${money(transport)} por mês. " +
                        "Agora uma pergunta sem julgamento, prometo."
                } else {
                    "Agora uma pergunta sem julgamento, prometo."
                }
            }
            InterviewStep.Card -> {
                val habits = a.smokingMonthly + a.alcoholMonthly +
                    a.bettingMonthly + a.impulseMonthly
                if (habits > 0) {
                    "Anotado, sem culpa: uns ${money(habits)} por mês " +
                        "nisso. Mudando de assunto: cartão."
                } else {
                    "Sem hábito pesando no bolso, ótimo. " +
                        "Mudando de assunto: cartão."
                }
            }
            InterviewStep.Debt -> when {
                a.hasCard && a.cardLimit > 0 -> {
                    val free = maxOf(
                        0.0,
                        a.cardLimit - a.cardInvoice -
                            a.cardFutureInstallmentsTotal
                    )
                    "Do cartão, sobram ${money(free)} livres de " +
                        "verdade. E fora dele, você deve pra alguém?"
                }
                a.hasCard ->
                    "Cartão anotado. E fora dele, você deve pra alguém?"
                else ->
                    "Sem cartão, uma preocupação a menos. " +
                        "E dívida de outro tipo, você tem?"
            }
            InterviewStep.Goal -> when {
                a.debtTotal > 0 ->
                    "Dívida de ${money(a.debtTotal)} no radar — a " +
                        "gente monta a saída dela. Mas me conta: " +
                        "tem alguma coisa que você quer conquistar?"
                a.improveFocus.isNotBlank() ->
                    "Você falou que quer ${a.improveFocus.lowercase()}. " +
                        "Tem alguma conquista concreta por trás disso?"
                else ->
                    "Agora a parte boa: tem alguma coisa que você " +
                        "quer conquistar?"
            }
            InterviewStep.GoalPath -> when {
                a.goalName.isNotBlank() && a.goalTarget > 0 ->
                    "${a.goalName} por ${money(a.goalTarget)}" +
                        (if (a.goalSaved > 0) {
                            ", e já tem ${money(a.goalSaved)} guardado. "
                        } else {
                            ". "
                        }) +
                        "Como você imagina chegar lá?"
                else -> ""
            }
            InterviewStep.OptionalGate ->
                "Pronto, o essencial eu já entendi: já mapeamos " +
                    "${InterviewLogic.mappedPercent(a)}% dos seus gastos."
            InterviewStep.Subscriptions ->
                "Contas da casa anotadas. E aqueles débitos " +
                    "automáticos que a gente esquece?"
            InterviewStep.Weekend ->
                "E quando chega o fim de semana, o bolso sente?"
            InterviewStep.Emergency ->
                "Última do bloco: se der um imprevisto amanhã, " +
                    "você tem com o que se segurar?"
            else -> ""
        }
    }
}
