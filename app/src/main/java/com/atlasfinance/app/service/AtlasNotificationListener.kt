package com.atlasfinance.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.data.local.entity.TransactionEntity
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

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: ""
        val fullText = "$title $text $bigText"
        val normalized = normalize(fullText)

        val kind = classify(normalized) ?: return
        val amount = Money.extractBrl(fullText) ?: extractAmountFallback(normalized) ?: return
        if (amount <= 0.0) return

        val description = title.ifBlank { text }.trim().take(120)
            .ifBlank { kind.category }
        val dedupKey = "${kind.name}|$amount|${normalize(description)}"
        val now = System.currentTimeMillis()

        synchronized(recentKeys) {
            recentKeys.entries.removeAll { now - it.value > DEDUP_WINDOW_MS }
            if (recentKeys.containsKey(dedupKey)) return
            recentKeys[dedupKey] = now
        }

        scope.launch {
            try {
                val app = applicationContext as? AtlasApplication ?: return@launch
                // Respeita o interruptor do usuário dentro do app.
                val enabled = app.settingsRepository.notificationMonitoringEnabled.first()
                if (!enabled) return@launch

                // Segunda camada de dedup: mesmo lançamento automático
                // já gravado nos últimos minutos (ex.: serviço reiniciou).
                val duplicate = app.financeRepository.hasRecentNotificationDuplicate(
                    type = kind.type,
                    amount = amount,
                    description = "[Auto] $description",
                    sinceMillis = now - DEDUP_WINDOW_MS
                )
                if (duplicate) return@launch

                app.financeRepository.insertTransaction(
                    TransactionEntity(
                        type = kind.type,
                        amount = amount,
                        description = "[Auto] $description",
                        category = kind.category,
                        date = now,
                        isFromNotification = true,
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
        val nonTransaction = listOf(
            "fatura fechou", "fatura disponivel", "vencimento da fatura",
            "limite disponivel", "limite aprovado", "emprestimo pre",
            "promocao", "oferta", "cashback disponivel", "pontos"
        )
        val hasPurchaseVerb = listOf(
            "compra aprovada", "compra realizada", "compra no credito",
            "compra no debito", "pagamento aprovado", "pagamento realizado"
        ).any { t.contains(it) }
        if (!hasPurchaseVerb && nonTransaction.any { t.contains(it) }) return null

        val isPix = t.contains("pix")
        val received = listOf(
            "pix recebido", "voce recebeu", "transferencia recebida",
            "deposito recebido", "recebeu um pix", "entrada de"
        ).any { t.contains(it) }
        val sent = listOf(
            "pix enviado", "voce enviou", "pagamento pix", "pix realizado",
            "transferencia enviada", "enviou um pix"
        ).any { t.contains(it) }

        return when {
            isPix && received -> Kind.PIX_IN
            isPix && sent -> Kind.PIX_OUT
            // Compra no crédito antes de qualquer regra de "recebido":
            // "compra aprovada no credito" é saída, não entrada.
            listOf(
                "compra aprovada", "compra realizada", "compra no credito",
                "cartao de credito", "credito aprovada", "credito aprovado"
            ).any { t.contains(it) } -> Kind.CREDIT_PURCHASE
            listOf(
                "compra no debito", "debito aprovado", "debito realizado",
                "pagamento aprovado", "pagamento realizado", "boleto pago",
                "pagamento de boleto"
            ).any { t.contains(it) } -> Kind.DEBIT_PAYMENT
            received || listOf("salario", "estorno", "reembolso recebido")
                .any { t.contains(it) } -> Kind.INCOME
            isPix -> Kind.PIX_OUT // Pix sem direção clara: assume saída e o usuário revisa.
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
            "com.paypal.android.p2pmobile"  // PayPal
        )
    }
}
