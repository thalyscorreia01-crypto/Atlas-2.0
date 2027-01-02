package com.atlasfinance.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@org.junit.Ignore("diagnostico")
class InterviewTest {

    private val sample = InterviewAnswers(
        salary = 3000.0, salaryDay = 5, extraIncome = 500.0,
        housing = 900.0, householdBills = 300.0,
        transport = 250.0, groceries = 700.0,
        deliveryTimesPerWeek = 2.0, deliveryTicket = 50.0,
        snacksMonthly = 100.0,
        smokingMonthly = 200.0, subscriptionsMonthly = 60.0,
        reduceHabits = listOf("cigarro"), reduceDelivery = true,
        hasCard = true, cardInvoice = 800.0, cardLimit = 2000.0, cardDueDay = 10,
        debtTotal = 1200.0, debtMonthlyPayment = 200.0,
        hasGoal = true, goalName = "Moto", goalTarget = 6000.0,
        goalMonths = 12, goalSaved = 1000.0, emergencySaved = 500.0,
        feeling = "apertado"
    )

    @Test
    fun portraitSumsGroupsAndLeftover() {
        val p = InterviewLogic.portrait(sample)
        assertEquals(3500.0, p.income, 0.001)
        assertEquals(2150.0, p.essential, 0.001)
        // delivery: 2 x 50 x 4.33 = 433 + 100 de lanches
        assertEquals(533.0, p.foodOut, 0.01)
        assertEquals(260.0, p.habits, 0.001)
        assertEquals(200.0, p.debtPayment, 0.001)
        assertEquals(3500.0 - (2150.0 + 533.0 + 260.0 + 200.0), p.leftover, 0.01)
        assertTrue(p.dailyAllowance > 0)
    }

    @Test
    fun portraitWithNoIncomeDoesNotDivideByZero() {
        val p = InterviewLogic.portrait(InterviewAnswers(housing = 500.0))
        assertEquals(0.0, p.income, 0.001)
        assertEquals(0.0, p.essentialPercent, 0.001)
        assertEquals(0.0, p.dailyAllowance, 0.001)
    }

    @Test
    fun goalPlanDiscountsAlreadySaved() {
        val plan = InterviewLogic.goalPlan(sample, monthlySaving = 357.0)!!
        assertEquals(5000.0, plan.remaining, 0.001)
        assertEquals(5000.0 / 12, plan.perMonth, 0.01)
        assertEquals(15, plan.monthsAtSaving) // ceil(5000/357)
    }

    @Test
    fun goalPlanNullWithoutGoal() {
        assertNull(InterviewLogic.goalPlan(InterviewAnswers(), 100.0))
        assertNull(
            InterviewLogic.goalPlan(
                InterviewAnswers(hasGoal = true, goalTarget = 0.0), 100.0
            )
        )
    }

    @Test
    fun reductionSavingsUseOnlyMarkedHabits() {
        // 30% de 200 (cigarro); assinaturas não marcadas ficam fora.
        assertEquals(60.0, InterviewLogic.habitReductionSaving(sample), 0.001)
        assertEquals(216.5, InterviewLogic.deliveryReductionSaving(sample), 0.01)
    }

    @Test
    fun spreadsheetConversionFeedsSync() {
        val sheet = InterviewLogic.toSpreadsheet(sample)
        assertEquals(3500.0, sheet.totalIncome, 0.001)
        assertTrue(sheet.validExpenses().any { it.name == "Moradia" })
        assertTrue(sheet.validExpenses().any { it.category == "Alimentação" })
        assertEquals(1, sheet.validCards().size)
        assertEquals(800.0, sheet.validCards().first().amount, 0.001)
        assertEquals(1, sheet.validDebts().size)
        assertEquals(1200.0, sheet.validDebts().first().amount, 0.001)
    }

    @Test
    fun spreadsheetSkipsEmptyAnswers() {
        val sheet = InterviewLogic.toSpreadsheet(InterviewAnswers())
        assertTrue(sheet.validIncomes().isEmpty())
        assertTrue(sheet.validExpenses().isEmpty())
        assertTrue(sheet.validCards().isEmpty())
        assertTrue(sheet.validDebts().isEmpty())
    }

    @Test
    fun suggestedBudgetsRespectReductionChoice() {
        val budgets = InterviewLogic.suggestedBudgets(sample)
        // Alimentação: 700 + 433 + 100 - metade do delivery (216,5)
        assertEquals(1016.5, budgets["Alimentação"]!!, 0.01)
        assertEquals(1200.0, budgets["Moradia"]!!, 0.001)
        assertEquals(60.0, budgets["Assinaturas"]!!, 0.001)
        // Lazer: 200 de cigarro - 30% = 140
        assertEquals(140.0, budgets["Lazer"]!!, 0.001)

        val noReduce = InterviewLogic.suggestedBudgets(
            sample.copy(reduceDelivery = false, reduceHabits = emptyList())
        )
        assertEquals(1233.0, noReduce["Alimentação"]!!, 0.01)
        assertEquals(200.0, noReduce["Lazer"]!!, 0.001)
    }

    @Test
    fun actionPlanMentionsGoalDeliveryAndDebt() {
        val plan = InterviewLogic.actionPlan(sample).joinToString("\n")
        assertTrue(plan.contains("Moto"))
        assertTrue(plan.contains("Delivery"))
        assertTrue(plan.contains("dívida"))
        assertTrue(plan.contains("fatura"))
    }

    @Test
    fun actionPlanWithoutIncomeAsksForIncome() {
        val plan = InterviewLogic.actionPlan(InterviewAnswers())
        assertEquals(1, plan.size)
        assertTrue(plan.first().contains("quanto entra"))
    }

    @Test
    fun emergencyTargetIsThreeMonthsOfEssential() {
        assertEquals(6450.0, InterviewLogic.emergencyTarget(sample), 0.001)
    }

    @Test
    fun incomeSourcesBecomeExpectedIncomesWithDays() {
        val answers = sample.copy(
            foodVoucher = 600.0, foodVoucherDay = 1,
            transportVoucher = 220.0, transportVoucherDay = 2,
            initialBalance = 350.0,
            receivedThisMonth = listOf("Vale alimentação")
        )
        val sheet = InterviewLogic.toSpreadsheet(answers)
        val names = sheet.incomes.map { it.name }
        assertTrue(names.containsAll(listOf(
            "Salário", "Vale alimentação", "Vale transporte")))
        assertEquals(1, sheet.incomes.first { it.name == "Vale alimentação" }.day)
        assertEquals(2, sheet.incomes.first { it.name == "Vale transporte" }.day)
        // Retrato conta os vales como entrada (separados na tela inicial).
        assertEquals(4320.0, InterviewLogic.portrait(answers).income, 0.01)
    }

    @Test
    fun dailyFoodSeparateFromSnacksAndFair() {
        val a = InterviewAnswers(
            salary = 3000.0,
            dailyFoodWhere = "restaurante",
            mealsOutPerWeek = 5.0, mealTicket = 20.0, // 5x20x4,33=433
            fairFrequency = "semanal", fairAmount = 150.0, // 649,50
            deliveryTimesPerWeek = 1.0, deliveryTicket = 40.0,
            snacksMonthly = 60.0
        )
        assertEquals(433.0, InterviewLogic.dailyFoodMonthly(a), 0.01)
        assertEquals(649.5, InterviewLogic.fairMonthly(a), 0.01)
        val p = InterviewLogic.portrait(a)
        assertEquals(433.0, p.dailyFood, 0.01)
        assertEquals(649.5, p.fair, 0.01)
        // lanche+delivery separado da comida de verdade
        assertEquals(40.0 * 4.33 + 60.0, p.snacksDelivery, 0.01)
        // comida diária por dia x 30
        val byDay = a.copy(
            dailyFoodWhere = "misto", dailyFoodCost = 25.0,
            mealsOutPerWeek = 0.0, mealTicket = 0.0
        )
        assertEquals(750.0, InterviewLogic.dailyFoodMonthly(byDay), 0.01)
        // quem cozinha: comida do dia já está na feira, sem duplicar
        val home = byDay.copy(dailyFoodWhere = "casa")
        val homePortrait = InterviewLogic.portrait(home)
        assertEquals(750.0, homePortrait.dailyFood, 0.01)
        assertEquals(
            homePortrait.essential + homePortrait.snacksDelivery,
            homePortrait.totalOut, 0.01
        )
    }

    @Test
    fun fairByFrequencyAndShare() {
        val weekly = InterviewAnswers(
            fairFrequency = "semanal", fairAmount = 100.0
        )
        assertEquals(433.0, InterviewLogic.fairMonthly(weekly), 0.01)
        val shared = weekly.copy(fairWho = "dividimos", fairMyShare = 60.0)
        assertEquals(259.8, InterviewLogic.fairMonthly(shared), 0.01)
        val monthly = InterviewAnswers(
            fairFrequency = "mensal", fairAmount = 800.0
        )
        assertEquals(800.0, InterviewLogic.fairMonthly(monthly), 0.01)
        // "não faço feira" zera; fallback antigo continua valendo
        val noFair = InterviewAnswers(fairFrequency = "nao", groceries = 0.0)
        assertEquals(0.0, InterviewLogic.fairMonthly(noFair), 0.01)
        assertEquals(
            700.0,
            InterviewLogic.fairMonthly(InterviewAnswers(groceries = 700.0)),
            0.01
        )
    }

    @Test
    fun goalPathsFinancingConsortiumAndCash() {
        val base = InterviewAnswers(
            hasGoal = true, goalName = "Moto", goalTarget = 12000.0,
            goalSaved = 2000.0, goalMonthlySaving = 500.0,
            goalMonths = 12
        )
        // À vista: faltam 10.000; guardando 500/mês, 20 meses.
        val cash = InterviewLogic.goalPathPlan(
            base.copy(goalPath = "a_vista")
        )!!
        assertEquals(10000.0, cash.remaining, 0.01)
        assertEquals(20, cash.monthsAtSaving)
        assertEquals(0.0, cash.interestTotal, 0.01)

        // Financiamento sem taxa informada: parcela = financiado/meses.
        val fin = InterviewLogic.goalPathPlan(
            base.copy(
                goalPath = "financiamento",
                goalDownPayment = 4000.0,
                goalInstallmentMonths = 24
            )
        )!!
        assertEquals(2000.0, fin.entryGap, 0.01)
        assertEquals(4, fin.monthsToEntry)
        assertEquals(8000.0 / 24, fin.installment, 0.01)
        assertEquals(0.0, fin.interestTotal, 0.01)

        // Financiamento com taxa estimada de 1% a.m. (Price).
        val finRate = InterviewLogic.goalPathPlan(
            base.copy(
                goalPath = "financiamento",
                goalDownPayment = 2000.0,
                goalInstallmentMonths = 12,
                goalRatePercent = 1.0
            )
        )!!
        // 10.000 em 12x a 1% = 888,49/mês
        assertEquals(888.49, finRate.installment, 0.05)
        assertTrue(finRate.interestTotal > 600.0)
        assertTrue(finRate.summary.contains("estimada"))

        // Consórcio: sem juros; taxa adm total informada entra na conta.
        val cons = InterviewLogic.goalPathPlan(
            base.copy(
                goalPath = "consorcio",
                goalInstallmentMonths = 20,
                goalRatePercent = 10.0
            )
        )!!
        assertEquals(10000.0 * 1.10 / 20, cons.installment, 0.01)
    }

    @Test
    fun lifestyleAndDetailedBillsEnterPortrait() {
        val a = InterviewAnswers(
            salary = 4000.0,
            waterBill = 80.0, energyBill = 150.0,
            internetBill = 100.0, phoneBill = 50.0,
            personalCareMonthly = 70.0, medicineMonthly = 40.0,
            weekendSpend = 100.0, familyHelpMonthly = 200.0,
            clothesTimesPerYear = 4.0, clothesTicket = 300.0,
            unexpectedMonthly = 100.0
        )
        assertEquals(380.0, InterviewLogic.householdBillsMonthly(a), 0.01)
        assertEquals(100.0, InterviewLogic.clothesMonthly(a), 0.01)
        val p = InterviewLogic.portrait(a)
        // 70+40+433+200+100+100 = 943
        assertEquals(943.0, p.lifestyle, 0.01)
        assertTrue(InterviewLogic.mappedPercent(a) > 0)
        val budgets = InterviewLogic.suggestedBudgets(a)
        assertEquals(110.0, budgets["Saúde"]!!, 0.01)
        assertEquals(100.0, budgets["Compras"]!!, 0.01)
    }
}
