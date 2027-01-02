package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.TransactionEntity
import kotlin.math.abs
import kotlin.math.round

/**
 * Regra central do cartão (1.5.0), corrigindo o erro apontado no
 * teste real: compra no cartão É o gasto, no momento da compra e na
 * categoria certa. Pagar a fatura NÃO é gasto novo — é uma
 * transferência (TRANSFER) que baixa o dinheiro da conta e libera
 * limite, sem entrar em nenhum total de despesa, orçamento, retrato,
 * teto diário ou previsão. Compra de R$ 100 + pagamento de R$ 100 =
 * R$ 100 de gasto no mês, nunca R$ 200.
 */
object Ledger {

    const val TYPE_TRANSFER = "TRANSFER"
    const val INVOICE_PAYMENT_CATEGORY = "Pagamento de fatura"

    /** Compra no crédito: conta/cartão é um cartão conhecido ou a
     * categoria genérica do listener de notificações. */
    fun isCardPurchase(
        tx: TransactionEntity,
        cardNames: Collection<String> = emptyList()
    ): Boolean {
        if (tx.type != "EXPENSE") return false
        if (tx.category == "Cartão de crédito") return true
        val account = tx.accountOrCard ?: return false
        return cardNames.any { it.equals(account, ignoreCase = true) }
    }

    fun isInvoicePayment(tx: TransactionEntity): Boolean =
        tx.type == TYPE_TRANSFER &&
            tx.category == INVOICE_PAYMENT_CATEGORY

    /** Quanto este lançamento conta como gasto (0 para transferência). */
    fun expenseAmount(tx: TransactionEntity): Double =
        if (tx.type == "EXPENSE") tx.amount else 0.0

    /**
     * Efeito no dinheiro em conta: receita entra; despesa fora do
     * cartão sai; compra no cartão NÃO sai da conta agora (sai quando
     * a fatura for paga); pagamento de fatura sai da conta.
     */
    fun cashEffect(
        tx: TransactionEntity,
        cardNames: Collection<String> = emptyList()
    ): Double = when (tx.type) {
        "INCOME" -> tx.amount
        TYPE_TRANSFER -> -tx.amount
        "EXPENSE" -> if (isCardPurchase(tx, cardNames)) 0.0 else -tx.amount
        else -> 0.0
    }

    fun totalExpense(transactions: List<TransactionEntity>): Double =
        transactions.sumOf { expenseAmount(it) }

    fun totalIncome(transactions: List<TransactionEntity>): Double =
        transactions.filter { it.type == "INCOME" }.sumOf { it.amount }

    /** Saldo em dinheiro a partir de um saldo inicial conhecido. */
    fun cashBalance(
        initialBalance: Double,
        transactions: List<TransactionEntity>,
        cardNames: Collection<String> = emptyList()
    ): Double = initialBalance +
        transactions.sumOf { cashEffect(it, cardNames) }

    /** Gasto de um mês (só EXPENSE; fatura paga não entra). */
    fun monthExpense(
        transactions: List<TransactionEntity>,
        now: Long = System.currentTimeMillis()
    ): Double = FinanceInsights.monthTransactions(transactions, now)
        .sumOf { expenseAmount(it) }

    fun cents(amount: Double): Long = round(amount * 100).toLong()

    fun sameMoney(a: Double, b: Double): Boolean =
        cents(a) == cents(b) || abs(a - b) < 0.005
}
