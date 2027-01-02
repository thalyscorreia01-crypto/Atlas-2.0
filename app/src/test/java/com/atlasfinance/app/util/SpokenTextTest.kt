package com.atlasfinance.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@org.junit.Ignore("diagnostico")
class SpokenTextTest {

    @Test
    fun numbersInWords() {
        assertEquals("zero", SpokenText.numberToWords(0))
        assertEquals("quinze", SpokenText.numberToWords(15))
        assertEquals("quarenta e dois", SpokenText.numberToWords(42))
        assertEquals("cem", SpokenText.numberToWords(100))
        assertEquals("cento e vinte", SpokenText.numberToWords(120))
        assertEquals("mil", SpokenText.numberToWords(1000))
        assertEquals(
            "mil e quinhentos", SpokenText.numberToWords(1500)
        )
        assertEquals(
            "dois mil e quinhentos", SpokenText.numberToWords(2500)
        )
        assertEquals(
            "doze mil", SpokenText.numberToWords(12000)
        )
        assertEquals(
            "um milhão", SpokenText.numberToWords(1_000_000)
        )
    }

    @Test
    fun moneyInWords() {
        assertEquals(
            "mil e quinhentos reais", SpokenText.moneyToWords(1500.0)
        )
        assertEquals("um real", SpokenText.moneyToWords(1.0))
        assertEquals(
            "dois reais e cinquenta centavos",
            SpokenText.moneyToWords(2.5)
        )
        assertEquals("zero reais", SpokenText.moneyToWords(0.0))
        assertEquals(
            "cinquenta centavos", SpokenText.moneyToWords(0.5)
        )
    }

    @Test
    fun speakableReplacesDigitsAndSymbols() {
        val spoken = SpokenText.speakable(
            "Sobram R$ 1.500,00 por mês, uns 18% do que entra, " +
                "em 3x sem juros 👋"
        )
        assertTrue(spoken.contains("mil e quinhentos reais"))
        assertTrue(spoken.contains("dezoito por cento"))
        assertTrue(spoken.contains("três vezes"))
        assertFalse(spoken.contains("R$"))
        assertFalse(spoken.any { it.isDigit() })
    }

    @Test
    fun chunksPauseBetweenSentences() {
        val chunks = SpokenText.chunks(
            "Oi, eu sou o Atlas. Vou te fazer poucas perguntas, " +
                "uma de cada vez. Pode responder tocando ou falando."
        )
        assertEquals(3, chunks.size)
        assertTrue(chunks.all { it.length <= 110 })
        // Frase longa quebra nas vírgulas.
        val long = SpokenText.chunks(
            "Se tem cartão, me conta a situação real, quanto da " +
                "fatura já foi gasto, quanto tem de parcela futura " +
                "comprometida, e qual é o dia que a fatura vence, " +
                "pra eu saber seu limite livre de verdade."
        )
        assertTrue(long.size > 1)
        assertTrue(long.all { it.length <= 110 })
    }

    @Test
    fun voiceScorePrefersQualityAndNetwork() {
        val networkHigh = SpokenText.voiceScore(
            quality = 500, latency = 200,
            networkRequired = true, localeMatch = 2
        )
        val localLow = SpokenText.voiceScore(
            quality = 100, latency = 100,
            networkRequired = false, localeMatch = 2
        )
        val wrongLocale = SpokenText.voiceScore(
            quality = 500, latency = 100,
            networkRequired = true, localeMatch = 0
        )
        assertTrue(networkHigh > localLow)
        assertTrue(localLow > wrongLocale)
    }

    @Test
    fun friendlyVoiceName() {
        assertEquals(
            "afs", SpokenText.friendlyVoiceName("pt-br-x-afs#female_1-local")
        )
        assertEquals(
            "ana", SpokenText.friendlyVoiceName("pt-BR-Ana-network")
        )
    }
}
