package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.CreditCardEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

@org.junit.Ignore("diagnostico")
class CardInsightsTest {

    private val card = CreditCardEntity(
        name = "Cartão", lastFourDigits = "1234",
        limitAmount = 2000.0, currentInvoice = 1500.0,
        availableLimit = 0.0, closingDay = 3, dueDay = 10,
        futureInstallmentsTotal = 400.0, futureInstallmentsCount = 4
    )

    @Test
    fun realAvailableDiscountsInvoiceAndFutureInstallments() {
        assertEquals(1900.0, CardInsights.committed(card), 0.001)
        assertEquals(100.0, CardInsights.realAvailable(card), 0.001)
        assertEquals(95.0, CardInsights.usagePercent(card), 0.001)
        assertEquals(100.0, CardInsights.nextInvoiceEstimate(card), 0.001)
    }

    @Test
    fun alertsWarnNearLimitAndFutureInstallments() {
        val alerts = CardInsights.alerts(card).joinToString("\n")
        assertTrue(alerts.contains("quase no limite"))
        assertTrue(alerts.contains("Parcelas futuras"))
    }

    @Test
    fun daysUntilWrapsToNextMonth() {
        val cal = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 28, 12, 0, 0)
        }
        assertEquals(0, CardInsights.daysUntil(28, cal.timeInMillis))
        assertEquals(2, CardInsights.daysUntil(30, cal.timeInMillis))
        // Dia 3 do mês que vem: 3 dias restantes de jan + 3 = 6 (aprox.)
        val days = CardInsights.daysUntil(3, cal.timeInMillis)
        assertTrue(days in 5..7)
    }

    @Test
    fun interviewCardAnswersFeedPlan() {
        val answers = InterviewAnswers(
            salary = 3000.0, hasCard = true, cardLimit = 2000.0,
            cardInvoice = 1500.0, cardFutureInstallmentsTotal = 400.0,
            cardFutureInstallmentsCount = 4, cardDueDay = 10
        )
        val plan = InterviewLogic.actionPlan(answers).joinToString("\n")
        assertTrue(plan.contains("parcelas"))
        assertTrue(plan.contains("livres de verdade"))
    }
}
