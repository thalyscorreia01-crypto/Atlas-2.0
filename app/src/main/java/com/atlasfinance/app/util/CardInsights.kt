package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.CreditCardEntity
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min

/**
 * Inteligência de cartões: situação real do limite (fatura atual +
 * parcelas futuras já comprometidas), próxima fatura, dias até
 * fechar/vencer e alertas. Resolve o "meu cartão já está todo gasto
 * e não consigo informar isso no app".
 */
object CardInsights {

    /** Total já comprometido: fatura atual + parcelas futuras. */
    fun committed(card: CreditCardEntity): Double =
        max(0.0, card.currentInvoice) + max(0.0, card.futureInstallmentsTotal)

    /**
     * Limite realmente livre. Com limite conhecido, é limite menos o
     * comprometido; sem limite cadastrado, usa o disponível salvo.
     */
    fun realAvailable(card: CreditCardEntity): Double =
        if (card.limitAmount > 0) {
            card.limitAmount - committed(card)
        } else {
            card.availableLimit
        }

    /** Percentual do limite já usado (0..100+; pode passar de 100). */
    fun usagePercent(card: CreditCardEntity): Double =
        if (card.limitAmount > 0) committed(card) / card.limitAmount * 100.0 else 0.0

    /** Estimativa da próxima fatura: parcela mensal futura média. */
    fun nextInvoiceEstimate(card: CreditCardEntity): Double =
        if (card.futureInstallmentsCount > 0 && card.futureInstallmentsTotal > 0) {
            card.futureInstallmentsTotal / card.futureInstallmentsCount
        } else {
            0.0
        }

    /** Dias até o próximo dia [day] do mês (0 = hoje). */
    fun daysUntil(day: Int, now: Long = System.currentTimeMillis()): Int {
        val target = day.coerceIn(1, 31)
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val effective = min(target, daysInMonth)
        return if (effective >= today) {
            effective - today
        } else {
            (daysInMonth - today) + min(target, 28)
        }
    }

    fun daysUntilClosing(card: CreditCardEntity, now: Long = System.currentTimeMillis()): Int =
        daysUntil(card.closingDay, now)

    fun daysUntilDue(card: CreditCardEntity, now: Long = System.currentTimeMillis()): Int =
        daysUntil(card.dueDay, now)

    /** Alertas claros sobre o cartão, sem alarmismo. */
    fun alerts(
        card: CreditCardEntity,
        now: Long = System.currentTimeMillis()
    ): List<String> {
        val alerts = mutableListOf<String>()
        val usage = usagePercent(card)
        val available = realAvailable(card)
        when {
            card.limitAmount > 0 && available < 0 ->
                alerts += "Limite estourado em ${Money.formatBrl(-available)}."
            usage >= 90 ->
                alerts += "Cartão quase no limite: ${usage.toInt()}% usado, " +
                    "sobram ${Money.formatBrl(max(0.0, available))} livres."
            usage >= 70 ->
                alerts += "Uso alto do limite: ${usage.toInt()}% " +
                    "(${Money.formatBrl(max(0.0, available))} livres)."
        }
        if (card.currentInvoice > 0 && daysUntilDue(card, now) <= 3) {
            alerts += "Fatura de ${Money.formatBrl(card.currentInvoice)} " +
                "vence em ${daysUntilDue(card, now)} dia(s) " +
                "(dia ${card.dueDay})."
        }
        if (daysUntilClosing(card, now) <= 2 && card.currentInvoice > 0) {
            alerts += "A fatura fecha em ${daysUntilClosing(card, now)} " +
                "dia(s): compra agora ainda cai nesta fatura."
        }
        if (card.futureInstallmentsTotal > 0) {
            alerts += "Parcelas futuras já comprometidas: " +
                "${Money.formatBrl(card.futureInstallmentsTotal)}" +
                if (card.futureInstallmentsCount > 0) {
                    " em ${card.futureInstallmentsCount}x " +
                        "(~${Money.formatBrl(nextInvoiceEstimate(card))}/mês)."
                } else {
                    "."
                }
        }
        return alerts
    }
}
