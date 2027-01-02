package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.CategoryBudgetEntity
import com.atlasfinance.app.data.local.entity.DebtEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@org.junit.Ignore("diagnostico")
class MoneyCoachTest {

    private val now = FinanceInsights.startOfDay(1_800_000_000_000L)
    private val day = 24L * 60 * 60 * 1000

    private fun expense(amount: Double, desc: String, daysAgo: Int, cat: String = "Alimentação") =
        TransactionEntity(
            type = "EXPENSE", amount = amount, description = desc,
            category = cat, date = now - daysAgo * day
        )

    @Test
    fun leakDetectorFindsSmallFrequentSpending() {
        val txs = (0 until 20).map { expense(15.0, "Lanche", it * 3) } +
            listOf(expense(900.0, "Aluguel", 5, "Moradia"))
        val leaks = MoneyCoach.detectLeaks(txs, now)
        assertEquals(1, leaks.size)
        assertEquals("Lanche", leaks.first().label)
        // 20 x 15 = 300 em 60 dias -> 150/mês
        assertEquals(150.0, leaks.first().monthlyTotal, 0.01)
        assertEquals(75.0, leaks.first().savingIfHalved, 0.01)
    }

    @Test
    fun leakDetectorIgnoresRareOrBigSpending() {
        val txs = listOf(expense(15.0, "Lanche", 1), expense(15.0, "Lanche", 2))
        assertTrue(MoneyCoach.detectLeaks(txs, now).isEmpty())
    }

    @Test
    fun avalanchePaysHighestInterestFirstAndSaves() {
        val debts = listOf(
            DebtEntity(id = 1, name = "Cartão", totalAmount = 2000.0,
                remainingAmount = 2000.0, interestRate = 10.0),
            DebtEntity(id = 2, name = "Empréstimo", totalAmount = 500.0,
                remainingAmount = 500.0, interestRate = 1.0)
        )
        val plan = MoneyCoach.debtAvalanchePlan(debts, monthlyBudget = 400.0)!!
        assertEquals("Cartão", plan.order.first().name)
        assertNotNull(plan.monthsToFree)
        assertTrue(plan.savedVsSmallestFirst >= 0)
        assertTrue(plan.totalInterest > 0)
    }

    @Test
    fun avalancheNullWithoutDebtsOrBudget() {
        assertNull(MoneyCoach.debtAvalanchePlan(emptyList(), 400.0))
        val debt = DebtEntity(id = 1, name = "X", totalAmount = 100.0,
            remainingAmount = 100.0)
        assertNull(MoneyCoach.debtAvalanchePlan(listOf(debt), 0.0))
    }

    @Test
    fun monthCheckInSummarizesPreviousMonth() {
        val currentStart = FinanceInsights.startOfMonth(now)
        val previous = FinanceInsights.addMonths(currentStart, -1) + 5 * day
        val txs = listOf(
            TransactionEntity(type = "INCOME", amount = 3000.0,
                description = "Salário", category = "Salário", date = previous),
            TransactionEntity(type = "EXPENSE", amount = 700.0,
                description = "Mercado", category = "Alimentação", date = previous),
            TransactionEntity(type = "EXPENSE", amount = 200.0,
                description = "Ônibus", category = "Transporte", date = previous)
        )
        val checkIn = MoneyCoach.monthCheckIn(txs, now)
        assertEquals(3000.0, checkIn.previousIncome, 0.001)
        assertEquals(900.0, checkIn.previousExpense, 0.001)
        assertEquals(2100.0, checkIn.previousLeftover, 0.001)
        assertEquals("Alimentação", checkIn.topCategory)
    }

    @Test
    fun extraSplitRespectsGoalAndDebt() {
        val both = MoneyCoach.splitExtraIncome(1000.0, hasGoal = true, hasDebt = true)
        assertEquals(500.0, both.goal, 0.001)
        assertEquals(300.0, both.debt, 0.001)
        assertEquals(200.0, both.free, 0.001)
        val none = MoneyCoach.splitExtraIncome(1000.0, hasGoal = false, hasDebt = false)
        assertEquals(1000.0, none.free, 0.001)
    }

    @Test
    fun budgetProjectionFindsRunOutDay() {
        val dayOfMonth = FinanceInsights.dayOfMonth(now)
        val budgets = listOf(CategoryBudgetEntity("Alimentação", 600.0))
        val txs = listOf(expense(30.0 * dayOfMonth, "Mercado", 0))
        val projection = MoneyCoach.budgetProjections(budgets, txs, now).first()
        // Gastando 30/dia, 600 acaba no dia 20.
        assertEquals(20, projection.runsOutDay)
    }

    @Test
    fun blueStreakCountsDaysWithinAllowance() {
        val txs = listOf(
            expense(10.0, "Café", 0), expense(10.0, "Café", 1),
            expense(500.0, "Compra", 2, "Compras")
        )
        val streak = MoneyCoach.blueStreak(txs, dailyAllowance = 50.0, now = now)
        assertEquals(2, streak.current)
        assertTrue(streak.record >= 2)
    }

    @Test
    fun futureLetterUsesRealNumbers() {
        val goal = GoalEntity(title = "Moto", targetAmount = 6000.0,
            currentAmount = 1000.0)
        val letter = MoneyCoach.futureLetter(500.0, goal, debtTotal = 0.0)
        assertTrue(letter.contains("Moto"))
        assertTrue(letter.contains("10 meses"))
    }
}
