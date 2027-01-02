package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.BillEntity
import com.atlasfinance.app.data.local.entity.CreditCardEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.min

/**
 * "O que vem pela frente" (1.5.0): parcelas, assinaturas, boletos e
 * faturas dos próximos 60 dias, com total por mês. É a versão local
 * do "ele sabe o que vai sair da conta" — sem conectar no banco.
 */
object FutureOutlook {

    data class Item(
        val date: Long,
        val label: String,
        val amount: Double,
        /** fatura, conta, assinatura, parcela */
        val kind: String
    )

    fun items(
        bills: List<BillEntity>,
        cards: List<CreditCardEntity>,
        transactions: List<TransactionEntity>,
        now: Long = System.currentTimeMillis(),
        days: Int = 60
    ): List<Item> {
        val start = FinanceInsights.startOfDay(now)
        val end = start + days * FinanceInsights.DAY_MS
        val result = mutableListOf<Item>()

        // Contas recorrentes (boletos, assinaturas cadastradas, etc.).
        bills.filter { it.kind == "EXPENSE" && it.amount > 0 }
            .forEach { bill ->
                occurrences(bill.dueDay, start, end).forEach { date ->
                    // Já lançada neste mês: não é mais futuro.
                    val launched = bill.lastLaunchedMonth ==
                        Automation.monthKey(date)
                    if (!launched) {
                        result += Item(
                            date, bill.name, bill.amount,
                            if (bill.category == "Assinaturas") {
                                "assinatura"
                            } else {
                                "conta"
                            }
                        )
                    }
                }
            }

        // Fatura atual no vencimento + próxima (parcelas) um mês depois.
        // Fatura é compromisso de caixa, não gasto novo: as compras já
        // contaram quando aconteceram (ver Ledger).
        cards.forEach { card ->
            if (card.currentInvoice > 0) {
                thisMonthDate(card.dueDay, start).let { date ->
                    if (date < end) {
                        result += Item(
                            date, "Fatura ${card.name}",
                            card.currentInvoice, "fatura"
                        )
                        val next = CardInsights.nextInvoiceEstimate(card)
                        if (next > 0) {
                            val nextDate = FinanceInsights.addMonths(date, 1)
                            if (nextDate < end) {
                                result += Item(
                                    nextDate,
                                    "Próxima fatura ${card.name} (parcelas)",
                                    next, "parcela"
                                )
                            }
                        }
                    }
                }
            } else {
                val next = CardInsights.nextInvoiceEstimate(card)
                if (next > 0) {
                    thisMonthDate(card.dueDay, start).let { date ->
                        if (date < end) {
                            result += Item(
                                date,
                                "Fatura ${card.name} (parcelas)",
                                next, "parcela"
                            )
                        }
                    }
                }
            }
        }

        // Assinaturas detectadas no histórico que ainda não viraram
        // conta recorrente: próxima cobrança estimada em ~30 dias da
        // última, se cair na janela.
        val billTokens = bills.map { bill ->
            FinanceInsights.normalizeText(bill.name)
                .split(" ").filter { it.length >= 4 }.toSet()
        }
        val cardNames = cards.map { it.name }
        FinanceInsights.detectSubscriptions(transactions, now)
            .filter { sub ->
                val tokens = FinanceInsights
                    .normalizeText(sub.description)
                    .split(" ").filter { it.length >= 4 }.toSet()
                val alreadyBill = billTokens.any {
                    it.intersect(tokens).isNotEmpty()
                }
                // Assinatura paga no cartão já está dentro da fatura.
                val lastTx = transactions
                    .filter {
                        FinanceInsights.normalizeText(it.description) ==
                            FinanceInsights.normalizeText(sub.description)
                    }
                    .maxByOrNull { it.date }
                val onCard = lastTx != null &&
                    Ledger.isCardPurchase(lastTx, cardNames)
                !alreadyBill && !onCard
            }
            .forEach { sub ->
                val next = sub.lastDate + 30 * FinanceInsights.DAY_MS
                if (next in start until end) {
                    result += Item(
                        FinanceInsights.startOfDay(next),
                        sub.description, sub.amount, "assinatura"
                    )
                }
            }

        return result.sortedBy { it.date }
    }

    fun totalUntil(
        items: List<Item>,
        now: Long = System.currentTimeMillis(),
        days: Int = 30
    ): Double {
        val start = FinanceInsights.startOfDay(now)
        val end = start + days * FinanceInsights.DAY_MS
        // Inclui vencidos ainda não pagos: eles saem primeiro.
        return items.filter { it.date < end }
            .sumOf { it.amount }
    }

    /** Totais agrupados por mês ("janeiro de 2027" -> total). */
    fun totalsByMonth(items: List<Item>): List<Pair<String, Double>> {
        val format = SimpleDateFormat("MMMM 'de' yyyy", Locale("pt", "BR"))
        return items.groupBy { format.format(it.date) }
            .map { (month, monthItems) ->
                month.replaceFirstChar { it.uppercase() } to
                    monthItems.sumOf { it.amount }
            }
    }

    private fun occurrences(day: Int, start: Long, end: Long): List<Long> {
        val result = mutableListOf<Long>()
        // Ocorrência deste mês, mesmo já vencida: boleto atrasado e
        // não lançado continua sendo compromisso, não some para o
        // mês que vem.
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        var cursor = Calendar.getInstance().apply {
            timeInMillis = start
            set(Calendar.DAY_OF_MONTH, min(day.coerceIn(1, 31), daysInMonth))
        }.timeInMillis
        while (cursor < end) {
            result += cursor
            cursor = FinanceInsights.addMonths(cursor, 1)
        }
        return result
    }

    /** Data deste mês com este dia (pode já ter vencido). */
    private fun thisMonthDate(day: Int, from: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = FinanceInsights.startOfDay(from)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return Calendar.getInstance().apply {
            timeInMillis = cal.timeInMillis
            set(Calendar.DAY_OF_MONTH, min(day.coerceIn(1, 31), daysInMonth))
        }.timeInMillis
    }

    /** Próxima data (hoje ou depois) com este dia do mês. */
    fun nextDate(day: Int, from: Long): Long? {
        val cal = Calendar.getInstance().apply {
            timeInMillis = FinanceInsights.startOfDay(from)
        }
        repeat(3) {
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val candidate = Calendar.getInstance().apply {
                timeInMillis = cal.timeInMillis
                set(Calendar.DAY_OF_MONTH, min(day.coerceIn(1, 31), daysInMonth))
            }.timeInMillis
            if (candidate >= FinanceInsights.startOfDay(from)) {
                return candidate
            }
            cal.add(Calendar.MONTH, 1)
            cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        return null
    }
}
