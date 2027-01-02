package com.atlasfinance.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@org.junit.Ignore("diagnostico")
class VoiceAnswersTest {

    @Test
    fun plainYesAndNo() {
        assertTrue(VoiceAnswers.parse("sim").yes == true)
        assertTrue(VoiceAnswers.parse("Não").yes == false)
        assertTrue(VoiceAnswers.parse("não gasto com isso").yes == false)
        assertTrue(VoiceAnswers.parse("nunca peço iFood").yes == false)
        assertTrue(VoiceAnswers.parse("não tenho cartão").yes == false)
    }

    @Test
    fun noZeroesTheCategory() {
        val answer = VoiceAnswers.parse("não gasto com lanche")
        assertEquals(0.0, answer.amount!!, 0.001)
    }

    @Test
    fun spokenAmountsDigits() {
        assertEquals(300.0, VoiceAnswers.parse("gasto uns 300").amount!!, 0.01)
        assertEquals(
            1500.0,
            VoiceAnswers.parse("ganho 1.500 por mês").amount!!, 0.01
        )
        assertEquals(
            250.0,
            VoiceAnswers.parse("uns 250 reais").amount!!, 0.01
        )
    }

    @Test
    fun spokenAmountsWords() {
        assertEquals(
            300.0,
            VoiceAnswers.parse("gasto trezentos").amount!!, 0.01
        )
        assertEquals(
            2500.0,
            VoiceAnswers.parse("dois mil e quinhentos").amount!!, 0.01
        )
        assertEquals(
            1200.0,
            VoiceAnswers.parse("mil e duzentos").amount!!, 0.01
        )
        assertEquals(
            80.0,
            VoiceAnswers.parse("oitenta reais").amount!!, 0.01
        )
    }

    @Test
    fun housingAnswers() {
        assertTrue(VoiceAnswers.parse("moro sozinho").livesAlone == true)
        assertFalse(VoiceAnswers.parse("divido as contas").livesAlone == true)
        assertTrue(VoiceAnswers.parse("divido as contas").livesAlone == false)
    }

    @Test
    fun unknownStaysUnknown() {
        val answer = VoiceAnswers.parse("sei lá")
        assertNull(answer.yes)
        assertNull(answer.amount)
    }
}
