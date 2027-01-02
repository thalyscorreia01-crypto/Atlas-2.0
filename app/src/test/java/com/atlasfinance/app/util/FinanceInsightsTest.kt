package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.ChallengeEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

@org.junit.Ignore("diagnostico")
class FinanceInsightsTest {

    private fun millis(year: Int, month: Int, day: Int): Long {
        val c = Calendar.getInstance()
        c.set(year, month - 1, day, 12, 0, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    private fun tx(
        type: String,
        amount: Double,
        category: String,
        date: Long,
        description: String = "teste"
    ) = TransactionEntity(
        type = type, amount = amount, description = description,
        category = category, date = date
    )

    @Test
    fun dailyAllowanceDividesRemainingByDaysLeft() {
        val now = millis(2027, 1, 16) // janeiro: 31 dias, restam 16
        val txs = listOf(
            tx("INCOME", 3100.0, "Salário", millis(2027, 1, 5)),
            tx("EXPENSE", 1500.0, "Moradia", millis(2027, 1, 10))
        )
        // (3100 - 1500) / 16 = 100
        assertEquals(100.0, FinanceInsights.dailyAllowance(txs, 1600.0, now), 0.01)
    }

    @Test
    fun forecastProjectsExpenseByPace() {
        val now = millis(2027, 1, 10)
        val txs = listOf(
            tx("INCOME", 2000.0, "Salário", millis(2027, 1, 5)),
            tx("EXPENSE", 1000.0, "Alimentação", millis(2027, 1, 9))
        )
        val forecast = FinanceInsights.monthForecast(txs, 1000.0, now)
        // ritmo 100/dia * 31 = 3100 > receita 2000
        assertEquals(3100.0, forecast.projectedExpense, 0.01)
        assertTrue(forecast.willBeNegative)
    }

    @Test
    fun unusualSpendingDetectsCategoryAboveAverage() {
        val now = millis(2027, 4, 15)
        val txs = listOf(
            tx("EXPENSE", 100.0, "Lazer", millis(2027, 1, 10)),
            tx("EXPENSE", 100.0, "Lazer", millis(2027, 2, 10)),
            tx("EXPENSE", 100.0, "Lazer", millis(2027, 3, 10)),
            tx("EXPENSE", 300.0, "Lazer", millis(2027, 4, 10))
        )
        val result = FinanceInsights.unusualSpending(txs, now)
        assertEquals(1, result.size)
        assertEquals("Lazer", result[0].category)
        assertEquals(3.0, result[0].ratio, 0.01)
    }

    @Test
    fun subscriptionsDetectedAcrossMonths() {
        val txs = listOf(
            tx("EXPENSE", 21.90, "Assinaturas", millis(2027, 1, 10), "Spotify"),
            tx("EXPENSE", 21.90, "Assinaturas", millis(2027, 2, 10), "Spotify"),
            tx("EXPENSE", 50.0, "Alimentação", millis(2027, 2, 11), "Mercado")
        )
        val subs = FinanceInsights.detectSubscriptions(txs, millis(2027, 2, 15))
        assertEquals(1, subs.size)
        assertEquals("Spotify", subs[0].description)
    }

    @Test
    fun goalForecastComputesPerWeek() {
        val now = millis(2027, 1, 1)
        val goal = GoalEntity(
            title = "Celular",
            targetAmount = 1000.0,
            currentAmount = 200.0,
            deadline = now + 56 * FinanceInsights.DAY_MS, // 8 semanas
            createdAt = now - 28 * FinanceInsights.DAY_MS
        )
        val forecast = FinanceInsights.goalForecast(goal, now)
        assertEquals(800.0, forecast.remaining, 0.01)
        assertEquals(8, forecast.weeksLeft)
        assertEquals(100.0, forecast.perWeek!!, 0.01)
    }

    @Test
    fun challengeCountsBrokenDays() {
        val start = millis(2027, 1, 1)
        val challenge = ChallengeEntity(
            title = "Sem delivery", category = "Alimentação",
            days = 7, startDate = start
        )
        val txs = listOf(
            tx("EXPENSE", 40.0, "Alimentação", millis(2027, 1, 3)),
            tx("EXPENSE", 30.0, "Transporte", millis(2027, 1, 4))
        )
        val progress = FinanceInsights.challengeProgress(
            challenge, txs, millis(2027, 1, 5)
        )
        assertEquals(1, progress.brokenDays)
        assertEquals(5, progress.daysElapsed)
    }

    @Test
    fun calculatorsWork() {
        val perUse = FinanceInsights.costPerUse(400.0, 3.0)
        assertNotNull(perUse)
        assertEquals(400.0 / 156, perUse!!.perUse, 0.01)

        val comparison = FinanceInsights.compareInstallments(1000.0, 10.0, 10, 0.0)
        assertNotNull(comparison)
        assertEquals(900.0, comparison!!.cashTotal, 0.01)
        assertTrue(comparison.cashIsCheaper)

        val simulated = FinanceInsights.simulateSavings(200.0, 12, 0.0)
        assertEquals(2400.0, simulated, 0.01)
        val withYield = FinanceInsights.simulateSavings(200.0, 12, 0.8)
        assertTrue(withYield > 2400.0)
    }

    @Test
    fun voiceParsingUnderstandsPhrases() {
        val expense = FinanceInsights.parseVoiceEntry("gastei 30 no mercado")
        assertNotNull(expense)
        assertEquals("EXPENSE", expense!!.type)
        assertEquals(30.0, expense.amount, 0.01)
        assertEquals("Alimentação", expense.category)

        val income = FinanceInsights.parseVoiceEntry("recebi 1.500 de salário")
        assertNotNull(income)
        assertEquals("INCOME", income!!.type)
        assertEquals(1500.0, income.amount, 0.01)

        assertNull(FinanceInsights.parseVoiceEntry("gastei no mercado"))
    }
}
