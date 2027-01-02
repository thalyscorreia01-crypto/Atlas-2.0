package com.atlasfinance.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regressão da 1.4.1: "colocar não e continuar a conversa não ta
 * funcionando". Para cada pergunta com Sim/Não, responder "não"
 * (botão ou voz) zera a categoria e avança para a próxima tela —
 * sem travar, sem voltar e sem pular o retrato.
 */
class InterviewFlowTest {

    private fun filled() = InterviewAnswers(
        salary = 2500.0, foodVoucher = 600.0, transportVoucher = 200.0,
        receivedThisMonth = listOf("Salário", "Vale alimentação"),
        housing = 900.0, householdBills = 300.0,
        dailyFoodWhere = "restaurante", dailyFoodCost = 25.0,
        mealsOutPerWeek = 5.0, mealTicket = 20.0,
        fairFrequency = "semanal", fairAmount = 250.0,
        fairMyShare = 125.0, groceries = 1000.0,
        deliveryTimesPerWeek = 2.0, deliveryTicket = 45.0,
        snacksMonthly = 150.0, reduceDelivery = true,
        transportMode = "Ônibus", transport = 300.0,
        transportPerDay = 10.0, transportDaysPerWeek = 5.0,
        fuelMonthly = 400.0, vehicleMaintenanceMonthly = 80.0,
        smokingMonthly = 200.0, alcoholMonthly = 150.0,
        bettingMonthly = 100.0, impulseMonthly = 120.0,
        reduceHabits = listOf("cigarro"),
        hasCard = true, cardInvoice = 800.0, cardLimit = 2000.0,
        cardFutureInstallmentsTotal = 600.0,
        cardFutureInstallmentsCount = 3,
        debtTotal = 3000.0, debtMonthlyPayment = 250.0,
        hasGoal = true, goalName = "Moto", goalTarget = 12000.0,
        waterBill = 60.0, energyBill = 120.0, internetBill = 90.0,
        phoneBill = 50.0, subscriptionsMonthly = 70.0,
        weekendSpend = 120.0, personalCareMonthly = 80.0,
        medicineMonthly = 60.0, familyHelpMonthly = 200.0,
        churchMonthly = 100.0, clothesTimesPerYear = 4.0,
        clothesTicket = 150.0, kidsMonthly = 500.0, petsMonthly = 90.0,
        workCostsMonthly = 70.0, unexpectedMonthly = 100.0,
        emergencySaved = 1000.0
    )

    @Test
    fun noZeroesCategoryAndAdvancesEverywhere() {
        val a = filled()
        for (step in InterviewFlow.autoNoSteps) {
            if (step == InterviewStep.OptionalGate) continue
            val after = InterviewFlow.applyNo(step, a)
            val next = InterviewFlow.nextStep(
                step, after, complement = false, optionalAccepted = true
            )
            assertNotEquals("não em $step não avançou", step, next)
        }
        // Categorias zeradas de verdade.
        assertEquals(
            0.0,
            InterviewFlow.applyNo(InterviewStep.SnacksDelivery, a)
                .snacksMonthly, 0.001
        )
        assertEquals(
            0.0,
            InterviewFlow.applyNo(InterviewStep.SnacksDelivery, a)
                .deliveryTimesPerWeek, 0.001
        )
        assertFalse(
            InterviewFlow.applyNo(InterviewStep.Card, a).hasCard
        )
        assertEquals(
            0.0,
            InterviewFlow.applyNo(InterviewStep.Card, a).cardInvoice, 0.001
        )
        assertFalse(
            InterviewFlow.applyNo(InterviewStep.Goal, a).hasGoal
        )
        assertEquals(
            "nao",
            InterviewFlow.applyNo(InterviewStep.Fair, a).fairFrequency
        )
        assertEquals(
            0.0,
            InterviewFlow.applyNo(InterviewStep.Habit, a).smokingMonthly,
            0.001
        )
        assertEquals(
            0.0,
            InterviewFlow.applyNo(InterviewStep.Emergency, a)
                .emergencySaved, 0.001
        )
        // "Não recebo vale" também tira o vale do "já caiu".
        val noVoucher = InterviewFlow.applyNo(InterviewStep.Vouchers, a)
        assertFalse("Vale alimentação" in noVoucher.receivedThisMonth)
        assertTrue("Salário" in noVoucher.receivedThisMonth)
    }

    @Test
    fun noOnGoalSkipsGoalPathButReachesPortrait() {
        val after = InterviewFlow.applyNo(InterviewStep.Goal, filled())
        val next = InterviewFlow.nextStep(
            InterviewStep.Goal, after,
            complement = false, optionalAccepted = false
        )
        assertEquals(InterviewStep.OptionalGate, next)
        val steps = InterviewFlow.stepsFor(after, false, false)
        assertFalse(InterviewStep.GoalPath in steps)
        assertEquals(InterviewStep.Portrait, steps.last())
    }

    @Test
    fun optionalGateNoGoesStraightToPortrait() {
        val next = InterviewFlow.nextStep(
            InterviewStep.OptionalGate, filled(),
            complement = false, optionalAccepted = false
        )
        assertEquals(InterviewStep.Portrait, next)
        val yes = InterviewFlow.nextStep(
            InterviewStep.OptionalGate, filled(),
            complement = false, optionalAccepted = true
        )
        assertEquals(InterviewStep.BillsDetail, yes)
    }

    @Test
    fun answeringNoToEverythingWalksToPortraitWithoutLooping() {
        var answers = filled()
        var step = InterviewStep.Welcome
        val visited = mutableListOf<InterviewStep>()
        repeat(60) {
            if (step == InterviewStep.Portrait) return@repeat
            visited += step
            answers = if (step in InterviewFlow.autoNoSteps &&
                step != InterviewStep.OptionalGate
            ) {
                InterviewFlow.applyNo(step, answers)
            } else {
                answers
            }
            val optional = step == InterviewStep.OptionalGate
            step = InterviewFlow.nextStep(
                step, answers, complement = false,
                optionalAccepted = optional ||
                    step in InterviewFlow.optionalSteps
            )
        }
        assertEquals(InterviewStep.Portrait, step)
        assertEquals("tela repetida: $visited", visited.size, visited.toSet().size)
        // Sem meta, o caminho da meta não aparece; retrato aparece.
        assertFalse(InterviewStep.GoalPath in visited)
    }

    @Test
    fun complementNoAlsoAdvances() {
        val a = filled()
        assertEquals(
            InterviewStep.Fair,
            InterviewFlow.nextStep(
                InterviewStep.DailyFood,
                InterviewFlow.applyNo(InterviewStep.DailyFood, a),
                complement = true, optionalAccepted = false
            )
        )
        // Complemento com meta: caminho da meta -> objetivo.
        assertEquals(
            InterviewStep.Objective,
            InterviewFlow.nextStep(
                InterviewStep.GoalPath, a,
                complement = true, optionalAccepted = false
            )
        )
        // Complemento sem meta: "não" na meta -> gate -> retrato.
        val noGoal = InterviewFlow.applyNo(
            InterviewStep.Goal, a.copy(hasGoal = false)
        )
        assertEquals(
            InterviewStep.OptionalGate,
            InterviewFlow.nextStep(
                InterviewStep.Goal, noGoal,
                complement = true, optionalAccepted = false
            )
        )
    }

    @Test
    fun spokenNoUsesSamePathAsButton() {
        val a = filled()
        val heard = VoiceAnswers.parse("não gasto com iFood")
        val after = InterviewFlow.applySpoken(
            InterviewStep.SnacksDelivery, a, heard
        )
        assertEquals(
            InterviewFlow.applyNo(InterviewStep.SnacksDelivery, a), after
        )
        assertEquals(
            InterviewStep.Transport,
            InterviewFlow.nextStep(
                InterviewStep.SnacksDelivery, after,
                complement = false, optionalAccepted = false
            )
        )
        // "Não tenho cartão" falado também avança.
        val noCard = InterviewFlow.applySpoken(
            InterviewStep.Card, a, VoiceAnswers.parse("não tenho cartão")
        )
        assertFalse(noCard.hasCard)
        assertEquals(
            InterviewStep.Debt,
            InterviewFlow.nextStep(
                InterviewStep.Card, noCard,
                complement = false, optionalAccepted = false
            )
        )
    }

    @Test
    fun spokenYesWithoutAmountDoesNotZeroExistingValues() {
        val a = filled()
        val after = InterviewFlow.applySpoken(
            InterviewStep.Subscriptions, a, VoiceAnswers.parse("sim")
        )
        assertEquals(a.subscriptionsMonthly, after.subscriptionsMonthly, 0.001)
        val goal = InterviewFlow.applySpoken(
            InterviewStep.Goal, a.copy(hasGoal = false),
            VoiceAnswers.parse("tenho sim")
        )
        assertTrue(goal.hasGoal)
        // Sim na meta insere o caminho da meta como próxima tela.
        assertEquals(
            InterviewStep.GoalPath,
            InterviewFlow.nextStep(
                InterviewStep.Goal, goal,
                complement = false, optionalAccepted = false
            )
        )
    }

    @Test
    fun interviewStartsWithObjectiveAndStaysLean() {
        val steps = InterviewFlow.stepsFor(
            InterviewAnswers(), complement = false, optionalAccepted = false
        )
        assertEquals(InterviewStep.Welcome, steps.first())
        assertEquals(InterviewStep.Objective, steps[1])
        assertEquals(InterviewStep.Portrait, steps.last())
        // Enxuta: boas-vindas + perguntas + gate + retrato.
        assertTrue("telas demais: ${steps.size}", steps.size <= 17)
    }

    @Test
    fun reactionUsesPreviousAnswers() {
        val a = filled().copy(
            improveFocus = "Sair das dívidas",
            receivedThisMonth = listOf("Vale alimentação")
        )
        assertTrue(
            InterviewFlow.reactionFor(InterviewStep.Income, a)
                .contains("sair das dívidas")
        )
        assertTrue(
            InterviewFlow.reactionFor(InterviewStep.Housing, a)
                .contains("Vale alimentação")
        )
        assertTrue(
            InterviewFlow.reactionFor(InterviewStep.Card, a)
                .contains("sem culpa")
        )
    }
}
