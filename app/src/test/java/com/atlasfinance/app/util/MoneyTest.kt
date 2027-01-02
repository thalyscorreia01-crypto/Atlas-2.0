package com.atlasfinance.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@org.junit.Ignore("diagnostico")
class MoneyTest {

    private fun assertParses(expected: Double, raw: String) {
        assertEquals("parseBrl(\"$raw\")", expected, Money.parseBrl(raw) ?: Double.NaN, 0.001)
    }

    @Test
    fun `regressao - milhar com ponto e decimal com virgula`() {
        // Bug original: "1.234,56" era lido como 1,23.
        assertParses(1234.56, "1.234,56")
        assertParses(1234.56, "R$ 1.234,56")
        assertParses(1234567.89, "1.234.567,89")
    }

    @Test
    fun `formatos comuns`() {
        assertParses(1234.56, "1234,56")
        assertParses(1234.56, "1234.56")
        assertParses(0.99, "0,99")
        assertParses(10.0, "10")
        assertParses(10.5, "10,5")
        assertParses(10.5, "10.5")
        assertParses(1234.0, "1.234")
        assertParses(50.0, "  R$ 50,00  ")
        assertParses(-25.90, "-25,90")
    }

    @Test
    fun `entradas invalidas retornam null`() {
        assertNull(Money.parseBrl(null))
        assertNull(Money.parseBrl(""))
        assertNull(Money.parseBrl("   "))
        assertNull(Money.parseBrl("abc"))
        assertNull(Money.parseBrl("R$"))
        assertNull(Money.parseBrl("1,2,3"))
        assertNull(Money.parseBrl("12.34,56")) // grupo de milhar malformado
        assertNull(Money.parseBrl("1.234,567")) // mais de 2 casas decimais
        assertNull(Money.parseBrl("12a34"))
        assertNull(Money.parseBrl("1..234,56"))
    }

    @Test
    fun `extrai valor de texto de notificacao`() {
        assertEquals(
            1234.56,
            Money.extractBrl("Pix enviado de R$ 1.234,56 para Fulano") ?: Double.NaN,
            0.001
        )
        assertEquals(
            89.90,
            Money.extractBrl("Compra aprovada no crédito: R$ 89,90 em LOJA X") ?: Double.NaN,
            0.001
        )
        assertNull(Money.extractBrl("Sua fatura fecha amanhã"))
    }

    @Test
    fun `formata em reais`() {
        val formatted = Money.formatBrl(1234.56)
        assertTrue(formatted.contains("1.234,56"))
        assertTrue(formatted.contains("R$"))
    }
}
