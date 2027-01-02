package com.atlasfinance.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.data.local.entity.TransactionEntity
import com.atlasfinance.app.util.Automation
import com.atlasfinance.app.util.Money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

/**
 * Escuta notificações de apps bancários/fintechs para registrar
 * automaticamente Pix e compras, sem o usuário precisar lançar à mão.
 *
 * LIMITAÇÕES IMPORTANTES (seja transparente com o usuário):
 * - Só funciona se o usuário habilitar o acesso em
 *   Configurações > Notificações > Acesso a notificações, E ativar o
 *   monitoramento dentro do ATLAS.
 * - Só captura o texto que o banco coloca na notificação. Se o banco
 *   não notificar, ocultar o valor ou mudar o texto, nada é registrado.
 * - A classificação é heurística (palavras-chave). Pode falhar ou gerar
 *   falsos positivos; o usuário deve revisar os lançamentos automáticos.
 * - NÃO acessa contas bancárias, senhas ou telas de outros apps, e NÃO
 *   realiza nenhuma operação financeira.
 * - O texto completo da notificação nunca é gravado em log.
 */
class AtlasNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Deduplicação em memória: chave -> instante do último registro.
    // Evita registrar a mesma notificação repostada pelo sistema.
    private val recentKeys = mutableMapOf<String, Long>()

    private enum class Kind(val type: String, val category: String) {
        PIX_IN("INCOME", "Pix recebido"),
        PIX_OUT("EXPENSE", "Pix enviado"),
        CREDIT_PURCHASE("EXPENSE", "Cartão de crédito"),
        DEBIT_PAYMENT("EXPENSE", "Débito / Pagamento"),
        INCOME("INCOME", "Receita"),
        EXPENSE("EXPENSE", "Despesa")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val packageName = sbn.packageName ?: return

        // Só apps bancários/fintechs conhecidos. Notificação de qualquer
        // outro app é ignorada, mesmo que mencione dinheiro.
        if (packageName !in BANK_PACKAGES) return

        // Resumo de grupo duplicaria as notificações filhas.
        if ((sbn.notification?.flags ?: 0) and Notification.FLAG_GROUP_SUMMARY != 0) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString(" ") { it.toString() } ?: ""
        val fullText = "$title $text $bigText $textLines"
        val normalized = normalize(fullText)

        val kind = classify(normalized) ?: return
        val amount = Money.extractBrl(fullText) ?: extractAmountFallback(normalized) ?: return
        if (amount <= 0.0) return

        // Descrição com loja/remetente (fica no texto, não no título).
        val description = listOf(title, text, bigText)
            .firstOrNull { it.isNotBlank() }?.trim()?.take(120)
            ?.ifBlank { kind.category } ?: kind.category
        val dedupKey = "${kind.name}|$amount|${normalize(fullText).take(160)}"
        val now = if (sbn.postTime > 0) sbn.postTime else System.currentTimeMillis()

        synchronized(recentKeys) {
            recentKeys.entries.removeAll { now - it.value > DEDUP_WINDOW_MS }
            if (recentKeys.containsKey(dedupKey)) return
        }

        scope.launch {
            try {
                val app = applicationContext as? AtlasApplication ?: return@launch
                // Respeita o interruptor do usuário dentro do app.
                val enabled = app.settingsRepository.notificationMonitoringEnabled.first()
                if (!enabled) return@launch
                synchronized(recentKeys) {
                    if (recentKeys.containsKey(dedupKey)) return@launch
                    recentKeys[dedupKey] = now
                }

                // Segunda camada de dedup: mesmo lançamento automático
                // já gravado nos últimos minutos (ex.: serviço reiniciou).
                val duplicate = app.financeRepository.hasRecentNotificationDuplicate(
                    type = kind.type,
                    amount = amount,
                    description = "[Auto] $description",
                    sinceMillis = now - DEDUP_WINDOW_MS
                )
                if (duplicate) return@launch

                // Categorização automática: aprende com o histórico do
                // usuário (ex.: "iFood" já foi Alimentação antes). Sem
                // pista, mantém a categoria genérica do tipo.
                val autoCategorize = runCatching {
                    app.settingsRepository.autoCategorizeEnabled.first()
                }.getOrDefault(true)
                val learnedCategory = if (autoCategorize) {
                    val history = app.financeRepository.getAllTransactions().first()
                    Automation.suggestCategory(description, kind.type, history)
                        ?.category
                } else {
                    null
                }

                val cardName = if (kind == Kind.CREDIT_PURCHASE) {
                    val cards = app.financeRepository.getAllCards().first()
                    if (cards.size == 1) cards.first().name else null
                } else {
                    null
                }
                app.financeRepository.insertTransaction(
                    TransactionEntity(
                        type = kind.type,
                        amount = amount,
                        description = "[Auto] $description",
                        category = learnedCategory ?: kind.category,
                        accountOrCard = cardName,
                        date = now,
                        isFromNotification = true,
                        // Entra na fila de revisão rápida da tela inicial.
                        reviewed = false,
                        notes = "Origem: notificação de $packageName"
                    )
                )
                // Log sem valor, sem texto da notificação: só a classe.
                Log.d(TAG, "Lançamento automático registrado: ${kind.name}")
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao processar notificação bancária", e)
            }
        }
    }

    /**
     * Classifica a notificação. Retorna null para avisos que não são
     * movimentação (fatura fechou, limite, promoção, vencimento...).
     * A ordem importa: compra no crédito contém "credito", mas é despesa.
     */
    private fun classify(t: String): Kind? {
        // 1) Nunca é movimentação: negada, agendada, limite, fatura...
        val deny = listOf(
            "negada", "negado", "recusada", "recusado", "cancelada",
            "cancelado", "agendado", "agendada", "limite", "fatura",
            "vencimento", "promocao", "oferta", "cashback disponivel",
            "pontos", "emprestimo pre", "cai amanha", "sera creditado",
            "saldo disponivel", "extrato"
        )
        if (deny.any { t.contains(it) }) return null

        val isPix = t.contains("pix")
        val received = listOf(
            "recebido", "recebeu", "voce recebeu", "transferencia recebida",
            "deposito recebido", "entrada de", "creditado", "caiu na conta"
        ).any { t.contains(it) }
        val sent = listOf(
            "enviado", "enviou", "voce enviou", "pagamento pix",
            "pix realizado", "transferencia enviada", "debitado"
        ).any { t.contains(it) }

        return when {
            isPix && received && !sent -> Kind.PIX_IN
            isPix && sent && !received -> Kind.PIX_OUT
            // Compra no crédito: exige verbo de compra, não só "crédito".
            listOf(
                "compra aprovada", "compra realizada", "compra no credito",
                "compra com cartao", "compra no cartao"
            ).any { t.contains(it) } -> Kind.CREDIT_PURCHASE
            listOf(
                "compra no debito", "debito aprovado", "debito realizado",
                "pagamento aprovado", "pagamento realizado", "boleto pago",
                "pagamento de boleto", "pagamento efetuado"
            ).any { t.contains(it) } -> Kind.DEBIT_PAYMENT
            received || listOf("estorno", "reembolso recebido")
                .any { t.contains(it) } -> Kind.INCOME
            // Pix sem direção clara: NÃO assume saída. Melhor não lançar
            // do que inventar despesa/receita errada no saldo.
            else -> null
        }
    }

    /** Fallback para textos sem "R$", ex.: "valor de 1.234,56". */
    private fun extractAmountFallback(normalized: String): Double? {
        val match = FALLBACK_AMOUNT_REGEX.find(normalized) ?: return null
        return Money.parseBrl(match.groupValues[1])
    }

    private fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase(Locale("pt", "BR")), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{Mn}+"), "")
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // não usado
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AtlasNotifListener"
        private const val DEDUP_WINDOW_MS = 5 * 60 * 1000L

        private val FALLBACK_AMOUNT_REGEX = Regex(
            """(?:valor de|recebeu|enviou|pagou|compra de)\s*(?:r\$)?\s*(\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)"""
        )

        /**
         * Pacotes de bancos/fintechs brasileiros conhecidos.
         * Lista parcial: se o banco do usuário não estiver aqui, as
         * notificações dele são ignoradas até o pacote ser adicionado.
         */
        private val BANK_PACKAGES = setOf(
            "com.nu.production",            // Nubank
            "br.com.intermedium",           // Inter
            "com.itau",                     // Itaú
            "com.bradesco",                 // Bradesco
            "com.santander.app",            // Santander
            "br.com.bb.android",            // Banco do Brasil
            "br.gov.caixa.tem",             // Caixa Tem
            "com.c6bank.app",               // C6 Bank
            "br.com.original.bank",         // Original
            "com.picpay",                   // PicPay
            "com.mercadopago.wallet",       // Mercado Pago
            "br.com.uol.ps.myaccount",      // PagBank
            "br.com.neon",                  // Neon
            "br.com.sicoobnet",             // Sicoob
            "com.paypal.android.p2pmobile", // PayPal
            "br.com.caixa",                 // Caixa (app principal)
            "br.com.sicredi",               // Sicredi
            "com.btgpactual.banking",       // BTG Pactual
            "br.com.xp.carteira",           // XP
            "br.com.rico.mobile",           // Rico
            "br.com.willbank",              // Will Bank
            "com.mercadolivre"              // Mercado Livre / Mercado Pago
        )
    }
}
