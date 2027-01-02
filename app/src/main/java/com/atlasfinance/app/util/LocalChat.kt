package com.atlasfinance.app.util

import com.atlasfinance.app.data.local.entity.BillEntity
import com.atlasfinance.app.data.local.entity.CategoryBudgetEntity
import com.atlasfinance.app.data.local.entity.CreditCardEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity

/**
 * Conversa simples com dados reais (1.5.0), sem IA e sem rede:
 * responde as perguntas mais comuns ("tô gastando muito?", "quanto
 * gastei com comida?", "o que vai sair da minha conta?") só com os
 * números que estão no aparelho, sem inventar nada. Com a chave da
 * pessoa, a IA responde o resto; sem chave, isto aqui já resolve.
 */
object LocalChat {

    val suggestions = listOf(
        "Tô gastando muito?",
        "Quanto gastei com comida?",
        "O que vai sair da minha conta esse mês?",
        "Quanto eu tenho agora?",
        "Quanto falta entrar?",
        "Como está meu cartão?"
    )

    /** Resposta local, ou null se a pergunta precisa da IA. */
    fun answer(
        question: String,
        transactions: List<TransactionEntity>,
        bills: List<BillEntity>,
        cards: List<CreditCardEntity>,
        budgets: List<CategoryBudgetEntity>,
        initialBalance: Double,
        now: Long = System.currentTimeMillis()
    ): String? {
        val q = FinanceInsights.normalizeText(question)
        val cardNames = cards.map { it.name }
        val monthIncome = FinanceInsights.monthIncome(transactions, now)
        val monthExpense = Ledger.monthExpense(transactions, now)
        val cash = Ledger.cashBalance(initialBalance, transactions, cardNames)

        return when {
            containsAny(q, "gastando muito", "gastei muito", "como esta meu mes", "como ta meu mes", "situacao") -> {
                if (monthIncome <= 0 && monthExpense <= 0) {
                    "Ainda não tenho movimentações deste mês para " +
                        "julgar. Importe o extrato do banco ou lance " +
                        "um gasto que eu passo a enxergar seu mês."
                } else {
                    val ratio = if (monthIncome > 0) {
                        (monthExpense / monthIncome * 100).toInt()
                    } else {
                        0
                    }
                    val top = topCategory(transactions, now)
                    buildString {
                        append(
                            "Este mês entrou ${Money.formatBrl(monthIncome)} " +
                                "e saiu ${Money.formatBrl(monthExpense)}"
                        )
                        if (monthIncome > 0) {
                            append(" — $ratio% do que entrou")
                        }
                        append(". ")
                        append(
                            when {
                                monthIncome > 0 && ratio < 70 ->
                                    "Você está no azul, com folga. "
                                monthIncome > 0 && ratio <= 100 ->
                                    "Está apertado, mas dentro do que entrou. "
                                monthIncome > 0 ->
                                    "Saiu mais do que entrou este mês. " +
                                        "Sem pânico: dá pra ajustar. "
                                else -> ""
                            }
                        )
                        if (top != null) {
                            append(
                                "Onde mais saiu: ${top.first}, " +
                                    "${Money.formatBrl(top.second)}."
                            )
                        }
                    }
                }
            }

            containsAny(q, "comida", "alimentacao", "mercado", "delivery", "lanche", "ifood") &&
                containsAny(q, "quanto", "gastei", "gasto") -> {
                val food = categoryTotal(
                    transactions, now,
                    listOf("alimentacao", "mercado", "delivery", "lanche", "ifood", "restaurante")
                )
                if (food <= 0) {
                    "Não achei gasto de comida lançado este mês. " +
                        "Se você comeu (provavelmente sim), falta " +
                        "lançar ou importar o extrato pra eu enxergar."
                } else {
                    "Com comida foram ${Money.formatBrl(food)} este mês" +
                        shareText(food, monthExpense) + "."
                }
            }

            containsAny(q, "vai sair", "vem pela frente", "proximos dias", "o que falta pagar", "compromissos") -> {
                val items = FutureOutlook.items(
                    bills, cards, transactions, now
                )
                if (items.isEmpty()) {
                    "Não vejo compromissos mapeados nos próximos " +
                        "60 dias. Cadastre contas recorrentes e o " +
                        "cartão que eu passo a vigiar o futuro pra você."
                } else {
                    val total30 = FutureOutlook.totalUntil(items, now, 30)
                    val next30 = items.filter {
                        it.date < FinanceInsights.startOfDay(now) +
                            30 * FinanceInsights.DAY_MS
                    }
                    val lines = next30.take(5).joinToString("\n") {
                        "• ${it.label}: ${Money.formatBrl(it.amount)}"
                    }
                    "Nos próximos 30 dias saem " +
                        "${Money.formatBrl(total30)}:\n$lines" +
                        if (next30.size > 5) {
                            "\n…e mais ${next30.size - 5} compromisso(s) " +
                                "na tela \"O que vem pela frente\"."
                        } else {
                            ""
                        }
                }
            }

            containsAny(q, "quanto eu tenho", "meu saldo", "saldo agora", "quanto tenho") ->
                "Seu saldo estimado agora é ${Money.formatBrl(cash)}. " +
                    "É estimativa: fica exato quando você importa o " +
                    "extrato do banco ou corrige o saldo nas " +
                    "Configurações. Compra no cartão não baixa esse " +
                    "saldo — só quando a fatura é paga."

            containsAny(q, "falta entrar", "vai cair", "a receber", "salario") -> {
                val monthKey = Automation.monthKey(now)
                val pending = bills.filter {
                    it.kind == "INCOME" && it.lastLaunchedMonth != monthKey
                }
                if (pending.isEmpty()) {
                    "Não vejo renda pendente mapeada para este mês. " +
                        "Se falta cair alguma coisa, cadastre a fonte " +
                        "de renda que eu acompanho pra você."
                } else {
                    "Ainda falta entrar: " + pending.joinToString(", ") {
                        "${it.name} ${Money.formatBrl(it.amount)} " +
                            "(previsto dia ${it.dueDay})"
                    } + ". Quando cair, toque em \"Recebi\" na tela " +
                        "inicial que eu não conto duas vezes."
                }
            }

            containsAny(q, "cartao", "fatura", "limite") -> {
                if (cards.isEmpty()) {
                    "Você não tem cartão cadastrado aqui. Cadastre " +
                        "com limite e quanto já está gasto que eu " +
                        "mostro seu limite livre de verdade."
                } else {
                    cards.joinToString("\n") { card ->
                        val free = CardInsights.realAvailable(card)
                        "${card.name}: fatura atual " +
                            "${Money.formatBrl(card.currentInvoice)} " +
                            "(vence dia ${card.dueDay}), limite livre " +
                            "de verdade ${Money.formatBrl(free)}. " +
                            "Lembrando: a compra já contou como gasto " +
                            "quando você comprou; pagar a fatura não " +
                            "conta de novo."
                    }
                }
            }

            containsAny(q, "onde estou gastando", "onde gasto", "maior gasto", "gastando demais") -> {
                val top = topCategory(transactions, now)
                if (top == null) {
                    "Ainda não tenho gastos deste mês para apontar " +
                        "onde está saindo mais."
                } else {
                    "Onde mais saiu este mês: ${top.first}, " +
                        "${Money.formatBrl(top.second)}" +
                        shareText(top.second, monthExpense) +
                        ". É aí que um corte pequeno vira economia " +
                        "sem sofrimento."
                }
            }

            else -> categoryQuestion(q, transactions, now, monthExpense)
        }
    }

    private fun categoryQuestion(
        q: String,
        transactions: List<TransactionEntity>,
        now: Long,
        monthExpense: Double
    ): String? {
        if (!containsAny(q, "quanto gastei", "quanto foi", "gasto com", "gastei com")) {
            return null
        }
        val categories = FinanceInsights.monthTransactions(transactions, now)
            .filter { it.type == "EXPENSE" }
            .map { it.category }
            .distinct()
        val match = categories.firstOrNull { category ->
            FinanceInsights.normalizeText(category) in q
        } ?: return null
        val total = FinanceInsights.monthTransactions(transactions, now)
            .filter { it.type == "EXPENSE" && it.category == match }
            .sumOf { it.amount }
        return "Com $match foram ${Money.formatBrl(total)} este mês" +
            shareText(total, monthExpense) + "."
    }

    private fun topCategory(
        transactions: List<TransactionEntity>,
        now: Long
    ): Pair<String, Double>? =
        FinanceInsights.monthTransactions(transactions, now)
            .filter { it.type == "EXPENSE" }
            .groupBy { it.category }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } }
            .maxByOrNull { it.value }
            ?.let { it.key to it.value }

    private fun categoryTotal(
        transactions: List<TransactionEntity>,
        now: Long,
        keywords: List<String>
    ): Double = FinanceInsights.monthTransactions(transactions, now)
        .filter { tx ->
            tx.type == "EXPENSE" && keywords.any { keyword ->
                keyword in FinanceInsights.normalizeText(tx.category) ||
                    keyword in FinanceInsights.normalizeText(tx.description)
            }
        }
        .sumOf { it.amount }

    private fun shareText(part: Double, total: Double): String =
        if (total > 0 && part > 0) {
            " (${(part / total * 100).toInt()}% dos gastos do mês)"
        } else {
            ""
        }

    private fun containsAny(text: String, vararg needles: String): Boolean =
        needles.any { it in text }
}
