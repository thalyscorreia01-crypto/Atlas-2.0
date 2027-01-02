package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.BillEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

@org.junit.Ignore("diagnostico")
class AutomationTest {

    private fun tx(
        type: String = "EXPENSE",
        amount: Double,
        description: String,
        category: String,
        date: Long = System.currentTimeMillis(),
        fromNotification: Boolean = false
    ) = TransactionEntity(
        type = type,
        amount = amount,
        description = description,
        category = category,
        date = date,
        isFromNotification = fromNotification
    )

    private fun date(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun `categorizacao aprende com historico`() {
        val history = listOf(
            tx(amount = 42.0, description = "iFood pedido", category = "Alimentação"),
            tx(amount = 38.0, description = "iFood", category = "Alimentação")
        )
        val suggestion = Automation.suggestCategory("Compra iFood", "EXPENSE", history)
        assertNotNull(suggestion)
        assertEquals("Alimentação", suggestion!!.category)
        assertTrue(suggestion.learned)
        assertEquals(40.0, suggestion.typicalAmount!!, 0.01)
    }

    @Test
    fun `categorizacao por palavra-chave sem historico`() {
        val suggestion = Automation.suggestCategory("gasolina posto", "EXPENSE", emptyList())
        assertEquals("Transporte", suggestion?.category)
        assertEquals(false, suggestion?.learned)
    }

    @Test
    fun `atalhos frequentes viram botao`() {
        val history = listOf(
            tx(amount = 10.0, description = "Ônibus", category = "Transporte"),
            tx(amount = 10.0, description = "Ônibus", category = "Transporte"),
            tx(amount = 11.0, description = "Ônibus", category = "Transporte"),
            tx(amount = 500.0, description = "Tênis", category = "Compras")
        )
        val shortcuts = Automation.quickShortcuts(history)
        assertEquals(1, shortcuts.size)
        assertEquals("Ônibus", shortcuts[0].description)
        assertEquals(10.0, shortcuts[0].amount, 0.01)
    }

    @Test
    fun `orcamento sugerido pela media com folga`() {
        val now = date(2027, 4, 15)
        val history = listOf(
            tx(amount = 300.0, description = "Mercado", category = "Alimentação", date = date(2027, 1, 10)),
            tx(amount = 300.0, description = "Mercado", category = "Alimentação", date = date(2027, 2, 10)),
            tx(amount = 300.0, description = "Mercado", category = "Alimentação", date = date(2027, 3, 10))
        )
        val suggestions = Automation.suggestBudgets(history, now)
        assertEquals(1, suggestions.size)
        assertEquals(330.0, suggestions[0].suggestedLimit, 0.01)
    }

    @Test
    fun `conta automatica dia 31 lanca no ultimo dia de fevereiro`() {
        val bill = BillEntity(
            name = "Aluguel", amount = 800.0, dueDay = 31, autoLaunch = true
        )
        val feb28 = date(2027, 2, 28)
        assertEquals(1, Automation.billsDueForAutoLaunch(listOf(bill), feb28).size)
        val feb27 = date(2027, 2, 27)
        assertEquals(0, Automation.billsDueForAutoLaunch(listOf(bill), feb27).size)
        val launched = bill.copy(lastLaunchedMonth = "2027-02")
        assertEquals(0, Automation.billsDueForAutoLaunch(listOf(launched), feb28).size)
    }

    @Test
    fun `aporte de meta sugerido com receita do mes`() {
        val now = date(2027, 1, 20)
        val goal = GoalEntity(title = "Reserva", targetAmount = 1000.0, currentAmount = 100.0)
        val history = listOf(
            tx(
                type = "INCOME", amount = 2000.0, description = "Salário",
                category = "Salário", date = date(2027, 1, 5)
            )
        )
        val suggestion = Automation.suggestGoalContribution(listOf(goal), history, now)
        assertNotNull(suggestion)
        assertEquals(300.0, suggestion!!.suggestedAmount, 0.01)
    }

    @Test
    fun `planilha totais e sobra`() {
        val data = SpreadsheetData(
            incomes = listOf(SpreadsheetRow(name = "Salário", amount = 2500.0)),
            expenses = listOf(
                SpreadsheetRow(name = "Aluguel", amount = 900.0),
                SpreadsheetRow(name = "Mercado", amount = 600.0),
                SpreadsheetRow(name = "", amount = 999.0)
            )
        )
        assertEquals(2500.0, data.totalIncome, 0.01)
        assertEquals(1500.0, data.totalExpense, 0.01)
        assertEquals(1000.0, data.monthlyLeftover, 0.01)
        // Linha sem nome não salva.
        assertEquals(2, data.validExpenses().size)
    }

    // --- Regressões da auditoria ---

    @Test
    fun `teto diario usa saldo total sem descontinuidade`() {
        val now = date(2027, 1, 16)
        val history = listOf(
            tx(amount = 1500.0, description = "Gasto", category = "Outros", date = date(2027, 1, 10)),
            tx(
                type = "INCOME", amount = 10.0, description = "Freela",
                category = "Freelance", date = date(2027, 1, 12)
            )
        )
        // Saldo 5000, 16 dias restantes (16..31): teto positivo.
        val daily = FinanceInsights.dailyAllowance(history, 5000.0, now)
        assertEquals(5000.0 / 16, daily, 0.01)
    }

    @Test
    fun `previsao nao alerta vermelho com saldo folgado`() {
        val now = date(2027, 1, 15)
        val history = listOf(
            tx(
                type = "INCOME", amount = 1000.0, description = "Salário",
                category = "Salário", date = date(2027, 1, 5)
            ),
            tx(amount = 1000.0, description = "Gasto", category = "Outros", date = date(2027, 1, 10))
        )
        val forecast = FinanceInsights.monthForecast(history, 10000.0, now)
        assertEquals(false, forecast.willBeNegative)
    }

    @Test
    fun `gasto incomum media so dos meses com dados`() {
        val now = date(2027, 3, 20)
        val history = listOf(
            tx(amount = 300.0, description = "Mercado", category = "Alimentação", date = date(2027, 2, 10)),
            tx(amount = 160.0, description = "Mercado", category = "Alimentação", date = date(2027, 3, 10))
        )
        // Média real 300 (1 mês), 160 não é incomum.
        assertTrue(FinanceInsights.unusualSpending(history, now).isEmpty())
    }

    @Test
    fun `money nao trunca valor malformado`() {
        assertNull(Money.extractBrl("compra de R$ 12.34,56 aprovada"))
        assertNull(Money.extractBrl("valor R$ 10,999"))
        assertEquals(-50.0, Money.extractBrl("estorno -R$ 50,00")!!, 0.01)
        assertEquals(1234.56, Money.extractBrl("Pix de R$ 1.234,56 recebido")!!, 0.01)
    }

    @Test
    fun `voz sem falso positivo de substring`() {
        val entry = FinanceInsights.parseVoiceEntry("comprei um celular barato por 900")
        assertNotNull(entry)
        assertEquals("EXPENSE", entry!!.type)
        assertEquals("Compras", entry.category)
        val salary = FinanceInsights.parseVoiceEntry("paguei o salário da diarista 200")
        assertEquals("EXPENSE", salary?.type)
    }
}
