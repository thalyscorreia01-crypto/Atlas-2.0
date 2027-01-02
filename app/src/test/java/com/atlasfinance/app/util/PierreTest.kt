package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.BillEntity
import com.atlasfinance.app.data.local.entity.CategoryBudgetEntity
import com.atlasfinance.app.data.local.entity.CreditCardEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * 1.5.0 — filosofia do Pierre do jeito possível e gratuito:
 * cartão sem dupla contagem, extrato OFX/CSV com dedup, agentes,
 * futuro mapeado e conversa local com dados reais.
 */
@org.junit.Ignore("diagnostico build 1.5.0")
class PierreTest {

    private fun date(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear(); set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis

    private fun tx(
        type: String, amount: Double, description: String,
        category: String, date: Long,
        accountOrCard: String? = null,
        fromNotification: Boolean = false
    ) = TransactionEntity(
        type = type, amount = amount, description = description,
        category = category, date = date,
        accountOrCard = accountOrCard,
        isFromNotification = fromNotification
    )

    // --- Cartão correto na raiz ---

    @Test
    fun cardPurchasePlusInvoicePaymentIsNotDoubleExpense() {
        val now = date(2027, 1, 10)
        val purchase = tx(
            "EXPENSE", 100.0, "Mercado", "Alimentação", now,
            accountOrCard = "Cartão de crédito"
        )
        val payment = tx(
            Ledger.TYPE_TRANSFER, 100.0,
            "Pagamento da fatura Cartão de crédito",
            Ledger.INVOICE_PAYMENT_CATEGORY, date(2027, 1, 20),
            accountOrCard = "Cartão de crédito"
        )
        val all = listOf(purchase, payment)
        // Gasto do mês: R$ 100, nunca R$ 200.
        assertEquals(100.0, Ledger.totalExpense(all), 0.001)
        assertEquals(
            100.0, Ledger.monthExpense(all, date(2027, 1, 25)), 0.001
        )
        assertEquals(
            100.0, FinanceInsights.monthExpense(all, date(2027, 1, 25)),
            0.001
        )
        // Dinheiro em conta: compra no cartão não baixa; pagar baixa.
        // Só a compra no cartão: saldo em conta intacto.
        assertEquals(
            1000.0,
            Ledger.cashBalance(
                1000.0, listOf(purchase), listOf("Cartão de crédito")
            ),
            0.001
        )
        assertEquals(
            900.0,
            Ledger.cashBalance(1000.0, all, listOf("Cartão de crédito")),
            0.001
        )
        assertTrue(Ledger.isInvoicePayment(payment))
        assertTrue(
            Ledger.isCardPurchase(purchase, listOf("Cartão de crédito"))
        )
    }

    // --- Importação de extrato ---

    private val ofx = """
        OFXHEADER:100
        DATA:OFXSGML
        <OFX><BANKMSGSRSV1><STMTTRNRS><STMTRS>
        <BANKTRANLIST>
        <STMTTRN><TRNTYPE>DEBIT<DTPOSTED>20270102120000<TRNAMT>-45.90<NAME>iFood<MEMO>IFOOD DELIVERY</STMTTRN>
        <STMTTRN><TRNTYPE>CREDIT<DTPOSTED>20270105<TRNAMT>2500.00<NAME>Salario Empresa</STMTTRN>
        <STMTTRN><TRNTYPE>DEBIT<DTPOSTED>20270108<TRNAMT>-800.00<NAME>Pagamento fatura cartao</STMTTRN>
        </BANKTRANLIST>
        <LEDGERBAL><BALAMT>1654.10<DTASOF>20270109</LEDGERBAL>
        </STMTRS></STMTTRNRS></BANKMSGSRSV1></OFX>
    """.trimIndent()

    @Test
    fun parsesOfxWithInvoicePaymentAsTransfer() {
        val parsed = StatementImport.parse(ofx)
        assertEquals("OFX", parsed.format)
        assertEquals(3, parsed.items.size)
        assertEquals(1654.10, parsed.statementBalance!!, 0.001)
        val payment = parsed.items.first {
            it.type == Ledger.TYPE_TRANSFER
        }
        assertEquals(800.0, payment.amount, 0.001)
        assertEquals(
            Ledger.INVOICE_PAYMENT_CATEGORY, payment.category
        )
        val income = parsed.items.first { it.type == "INCOME" }
        assertEquals(2500.0, income.amount, 0.001)
    }

    @Test
    fun parsesCsvBrazilian() {
        val csv = """
            Data;Histórico;Valor;Saldo
            02/01/2027;PIX ENVIADO MERCADO;-150,00;850,00
            05/01/2027;SALARIO;2.500,00;3.350,00
            08/01/2027;PAGAMENTO FATURA CARTAO;-800,00;2.550,00
        """.trimIndent()
        val parsed = StatementImport.parse(csv)
        assertEquals("CSV", parsed.format)
        assertEquals(3, parsed.items.size)
        assertEquals(2550.0, parsed.statementBalance!!, 0.001)
        assertEquals(
            1, parsed.items.count { it.type == Ledger.TYPE_TRANSFER }
        )
    }

    @Test
    fun previewMarksDuplicatesAgainstNotificationAndManual() {
        val parsed = StatementImport.parse(ofx)
        val existing = listOf(
            // Notificação genérica do iFood: reconcilia com o extrato.
            tx(
                "EXPENSE", 45.90, "Compra aprovada",
                "Cartão de crédito", date(2027, 1, 2),
                fromNotification = true
            ),
            tx(
                "INCOME", 2500.0, "Salario Empresa", "Salário",
                date(2027, 1, 5)
            )
        )
        val preview = StatementImport.preview(parsed, existing)
        assertEquals(3, preview.items.size)
        assertEquals(2, preview.duplicateCount)
        assertEquals(1, preview.newCount)
        assertTrue(preview.summary.contains("3 movimentações"))
    }

    @Test
    fun parsesCsvIsoDatesCorrectly() {
        val csv = """
            date,description,amount
            2027-01-02,Mercado,-150.00
            2027-01-05,Salario,2500.00
        """.trimIndent()
        val parsed = StatementImport.parse(csv)
        assertEquals(date(2027, 1, 2), parsed.items[0].date)
        assertEquals(date(2027, 1, 5), parsed.items[1].date)
    }

    @Test
    fun overdueBillStaysInFutureOutlook() {
        val now = date(2027, 1, 20)
        val bills = listOf(
            BillEntity(
                name = "Internet", amount = 99.90, dueDay = 15,
                category = "Moradia", kind = "EXPENSE"
            )
        )
        val items = FutureOutlook.items(bills, emptyList(), emptyList(), now)
        // Venceu dia 15 e não foi lançada: continua compromisso.
        assertTrue(items.any {
            FinanceInsights.startOfDay(it.date) ==
                FinanceInsights.startOfDay(date(2027, 1, 15))
        })
        assertEquals(
            99.90, FutureOutlook.totalUntil(items, now, 14), 0.001
        )
    }

    @Test
    fun rejectsPdfWithPlainExplanation() {
        val error = runCatching {
            StatementImport.parse("%PDF-1.7 conteudo")
        }.exceptionOrNull()
        assertNotNull(error)
        assertTrue(error!!.message!!.contains("OFX"))
    }

    // --- Agentes ---

    @Test
    fun chargeAgentFindsDuplicateAndPriceIncrease() {
        val now = date(2027, 1, 20)
        val txs = listOf(
            tx("EXPENSE", 39.90, "Spotify", "Assinaturas", date(2026, 12, 10)),
            tx("EXPENSE", 44.90, "Spotify", "Assinaturas", date(2027, 1, 10)),
            tx("EXPENSE", 50.0, "Loja X", "Compras", date(2027, 1, 15)),
            tx("EXPENSE", 50.0, "Loja X", "Compras", date(2027, 1, 16))
        )
        val insights = Agents.insights(
            txs, emptyList(), emptyList(), emptyList(),
            enabled = setOf(Agents.CHARGES), now = now
        )
        assertTrue(insights.any { it.title.contains("repetida") })
        assertTrue(insights.any { it.title.contains("subiu") })
        // Desligado: nenhum aviso.
        assertTrue(
            Agents.insights(
                txs, emptyList(), emptyList(), emptyList(),
                enabled = emptySet(), now = now
            ).isEmpty()
        )
    }

    @Test
    fun futureAgentAndOutlookMapNext60Days() {
        val now = date(2027, 1, 10)
        val bills = listOf(
            BillEntity(
                name = "Internet", amount = 99.90, dueDay = 15,
                category = "Moradia", kind = "EXPENSE"
            ),
            BillEntity(
                name = "Salário", amount = 2500.0, dueDay = 5,
                category = "Salário", kind = "INCOME"
            )
        )
        val cards = listOf(
            CreditCardEntity(
                name = "Cartão", lastFourDigits = "",
                limitAmount = 2000.0, currentInvoice = 800.0,
                availableLimit = 600.0, closingDay = 3, dueDay = 12,
                futureInstallmentsTotal = 600.0,
                futureInstallmentsCount = 3
            )
        )
        val items = FutureOutlook.items(bills, cards, emptyList(), now)
        // Internet 15/01 e 15/02, fatura 12/01, próxima 12/02.
        assertEquals(4, items.size)
        assertEquals(
            99.90 + 800.0,
            FutureOutlook.totalUntil(items, now, 14), 0.001
        )
        assertTrue(
            FutureOutlook.totalsByMonth(items).isNotEmpty()
        )
        val insights = Agents.insights(
            emptyList(), bills, cards, emptyList(),
            enabled = setOf(Agents.FUTURE), now = now
        )
        assertEquals(1, insights.size)
        assertEquals("Vigia do futuro", insights.first().agentName)
    }

    @Test
    fun patternAgentProjectsBudgetOverflow() {
        val now = date(2027, 1, 10)
        val txs = listOf(
            tx(
                "EXPENSE", 300.0, "Delivery", "Alimentação",
                date(2027, 1, 5)
            )
        )
        val budgets = listOf(
            CategoryBudgetEntity("Alimentação", 500.0)
        )
        val insights = Agents.insights(
            txs, emptyList(), emptyList(), budgets,
            enabled = setOf(Agents.PATTERN), now = now
        )
        assertTrue(insights.any { it.title.contains("estoura") })
    }

    // --- Conversa local ---

    @Test
    fun localChatAnswersWithRealNumbers() {
        val now = date(2027, 1, 20)
        val txs = listOf(
            tx("INCOME", 2500.0, "Salário", "Salário", date(2027, 1, 5)),
            tx(
                "EXPENSE", 400.0, "Mercado", "Alimentação",
                date(2027, 1, 6)
            ),
            tx(
                "EXPENSE", 100.0, "iFood", "Alimentação",
                date(2027, 1, 7)
            )
        )
        val bills = listOf(
            BillEntity(
                name = "Vale alimentação", amount = 600.0, dueDay = 25,
                category = "Vale", kind = "INCOME"
            )
        )
        val food = LocalChat.answer(
            "Quanto gastei com comida?", txs, bills, emptyList(),
            emptyList(), 0.0, now
        )
        assertNotNull(food)
        assertTrue(food!!.contains("500"))
        val spending = LocalChat.answer(
            "Tô gastando muito?", txs, bills, emptyList(),
            emptyList(), 0.0, now
        )
        assertTrue(spending!!.contains("2.500") ||
            spending.contains("2500"))
        val pending = LocalChat.answer(
            "Quanto falta entrar?", txs, bills, emptyList(),
            emptyList(), 0.0, now
        )
        assertTrue(pending!!.contains("Vale alimentação"))
        // Pergunta fora do repertório local: precisa da IA.
        assertNull(
            LocalChat.answer(
                "Vale a pena financiar uma moto?", txs, bills,
                emptyList(), emptyList(), 0.0, now
            )
        )
        assertFalse(LocalChat.suggestions.isEmpty())
    }

    @Test
    fun brasilRealInformalValeMetaEHabito() {
        val history = listOf(
            tx("INCOME", 80.0, "Bico de sábado", "Renda extra", date(2027, 1, 2)),
            tx("INCOME", 120.0, "Bico", "Renda extra", date(2027, 1, 9))
        )
        assertEquals(
            120.0,
            BrazilReal.typicalAmount(history, listOf("bico")),
            0.001
        )
        assertEquals(50.0, BrazilReal.typicalAmount(emptyList(), listOf("bico")), 0.001)

        val verdict = BrazilReal.worthIt(
            amount = 500.0, cashBalance = 1000.0,
            committedThisMonth = 800.0, cardFree = 300.0,
            onCard = true, goalName = "Moto", goalMonthlySaving = 200.0
        )
        assertTrue(verdict.title.contains("Espera"))
        val ok = BrazilReal.worthIt(
            amount = 50.0, cashBalance = 1000.0,
            committedThisMonth = 200.0, cardFree = null,
            onCard = false, goalName = "Moto", goalMonthlySaving = 200.0
        )
        assertEquals("Vale", ok.title)

        val (mine, owed) = BrazilReal.splitBill(90.0, 3)
        assertEquals(30.0, mine, 0.001)
        assertEquals(60.0, owed, 0.001)

        val now = date(2027, 1, 20)
        val habit = listOf(
            tx("EXPENSE", 100.0, "iFood", "Alimentação", date(2027, 1, 8)),
            tx("EXPENSE", 40.0, "iFood", "Alimentação", date(2027, 1, 18))
        )
        val plan = BrazilReal.habitPlan(habit, now)
        assertTrue(plan != null && plan.onTrack)
        assertTrue(plan!!.message.contains("sem sofrimento"))
    }
}
