package com.atlasfinance.app.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@org.junit.Ignore("diagnostico")
class ShareTextTest {

    private val answers = InterviewAnswers(
        salary = 2500.0, housing = 900.0, householdBills = 300.0,
        fairFrequency = "mensal", fairAmount = 800.0,
        snacksMonthly = 200.0, hasGoal = true, goalName = "Moto"
    )

    @Test
    fun portraitShareHidesValuesByDefault() {
        val text = ShareText.portraitShare(answers)
        assertFalse(text.contains("2.500"))
        assertFalse(text.contains("900"))
        assertTrue(text.contains("•••"))
        assertTrue(text.contains("%"))
        assertTrue(text.contains("Moto"))
        assertTrue(text.contains("só no meu celular"))
    }

    @Test
    fun portraitShareCanShowValuesWhenChosen() {
        val text = ShareText.portraitShare(answers, hideValues = false)
        assertTrue(text.contains("R$"))
        assertFalse(text.contains("•••"))
    }

    @Test
    fun premiumIsStructureOnly() {
        assertFalse(PremiumPlan.ENABLED)
        assertTrue(PremiumPlan.futureFeatures.isNotEmpty())
    }
}
