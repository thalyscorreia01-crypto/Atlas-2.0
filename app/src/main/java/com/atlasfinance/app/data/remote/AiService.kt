package com.atlasfinance.app.data.remote

import com.atlasfinance.app.data.local.entity.CreditCardEntity
import com.atlasfinance.app.data.local.entity.DebtEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import com.atlasfinance.app.data.repository.SettingsRepository
import com.atlasfinance.app.util.Money
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Cliente de IA compatível com a API da OpenAI.
 *
 * Não há chave embutida no app: o usuário usa a própria chave
 * (preset padrão: Groq gratuita, modelo openai/gpt-oss-120b).
 * Base URL e modelo são configuráveis em Configurações.
 *
 * Privacidade: ao usar o chat, um resumo financeiro mínimo
 * (ver buildFinancialContext) é enviado ao provedor escolhido
 * pelo usuário. Nada é enviado sem ele abrir o chat e perguntar.
 */
class AiService {

    private var api: AiApi? = null
    private var baseUrl: String = SettingsRepository.DEFAULT_BASE_URL
    private var apiKey: String = ""
    private var model: String = SettingsRepository.DEFAULT_MODEL

    fun configure(
        baseUrl: String,
        apiKey: String,
        model: String = SettingsRepository.DEFAULT_MODEL
    ) {
        this.baseUrl = normalizeBaseUrl(baseUrl)
        this.apiKey = apiKey.trim()
        this.model = model.trim().ifBlank { SettingsRepository.DEFAULT_MODEL }

        // Sem interceptor de log: requisições contêm a chave e o
        // contexto financeiro, e isso não deve ir para o logcat.
        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()

        api = Retrofit.Builder()
            .baseUrl(this.baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AiApi::class.java)
    }

    fun isConfigured(): Boolean = apiKey.isNotBlank() && api != null

    suspend fun sendMessage(
        userMessage: String,
        history: List<ChatMessageDto>,
        financialContext: String
    ): Result<String> {
        return try {
            if (!isConfigured()) {
                return Result.failure(
                    Exception(
                        "IA não configurada. Vá em Configurações, crie uma chave " +
                            "gratuita em console.groq.com/keys e cole a chave no app."
                    )
                )
            }

            val systemPrompt = """
Você é o ATLAS, o agente financeiro pessoal do usuário: direto, analítico e do lado dele, como um parceiro que conhece o bolso dele e fala a verdade sem rodeio.
Você ajuda a entender para onde o dinheiro está indo, identificar gastos desnecessários, prever saldo, organizar dívidas e decidir compras.

Regras:
- Responda em português do Brasil, de forma direta e prática. Sem enrolação e sem elogio vazio.
- Use SOMENTE os números reais do contexto abaixo. Nunca invente saldo, fatura, limite, dívida ou meta. Se faltar um dado para responder, diga o que falta e pergunte.
- Lembre que o contexto pode estar incompleto (contas não lançadas, Pix/cartão que a notificação não capturou). Quando isso importar, avise em uma frase.
- Não execute operações financeiras (Pix, pagamentos, transferências). Você analisa e recomenda; quem decide e faz é o usuário.
- Não recomende investimento específico nem prometa retorno. Para dívida cara, priorize quitar antes de gastar com desejo.

QUANDO O USUÁRIO PERGUNTAR SE VALE A PENA COMPRAR ALGO:
Comece com um veredito claro em uma linha: "Vale a pena", "Não vale a pena" ou "Espera".
Depois justifique em poucos bullets usando os números do contexto:
- impacto no saldo e no orçamento do mês;
- se for no crédito: fatura atual, limite disponível, dia de fechamento/vencimento e efeito das parcelas nos próximos meses;
- dívidas existentes e juros — dívida cara pesa contra a compra;
- metas em andamento e o custo de oportunidade (quanto atrasa a meta);
- necessidade real x desejo, e se há alternativa mais barata, usada, em promoção ou esperar uma data melhor.
Se faltar preço, forma de pagamento ou prazo, pergunte antes de dar o veredito final — ou dê o veredito condicionado a esses dados.
Termine com o próximo passo concreto (ex.: "guarda X por mês e compra em Y", "parcela em no máximo N vezes sem juros", "não compra até quitar Z").

CONTEXTO FINANCEIRO ATUAL DO USUÁRIO (resumo mínimo, pode estar incompleto):
$financialContext
""".trimIndent()

            val messages = mutableListOf<ChatMessageDto>()
            messages.add(ChatMessageDto("system", systemPrompt))
            messages.addAll(history.takeLast(12))
            messages.add(ChatMessageDto("user", userMessage))

            val request = ChatRequest(
                model = model,
                messages = messages,
                temperature = 0.6
            )

            val response = api!!.chatCompletion(
                authorization = "Bearer $apiKey",
                request = request
            )

            val content = response.choices.firstOrNull()?.message?.content
                ?: return Result.failure(Exception("Resposta vazia da IA"))

            Result.success(content)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        /**
         * Aceita base URLs antigas sem o caminho da versão e corrige
         * para o formato atual (endpoint é "chat/completions").
         */
        fun normalizeBaseUrl(raw: String): String {
            var url = raw.trim().ifBlank { SettingsRepository.DEFAULT_BASE_URL }
            if (!url.endsWith("/")) url += "/"
            return when (url) {
                "https://api.openai.com/" -> "https://api.openai.com/v1/"
                "https://api.groq.com/openai/" -> "https://api.groq.com/openai/v1/"
                "https://openrouter.ai/api/" -> "https://openrouter.ai/api/v1/"
                else -> url
            }
        }

        /**
         * Resumo financeiro MÍNIMO enviado ao provedor de IA escolhido
         * pelo usuário: só valores e categorias. Sem descrições de
         * lançamentos, sem nomes de credores, sem dígitos de cartão.
         */
        fun buildFinancialContext(
            balance: Double,
            income: Double,
            expense: Double,
            transactions: List<TransactionEntity>,
            debts: List<DebtEntity>,
            cards: List<CreditCardEntity>,
            goals: List<GoalEntity>
        ): String {
            val sb = StringBuilder()
            sb.appendLine("Saldo calculado: ${Money.formatBrl(balance)}")
            sb.appendLine("Total de receitas lançadas: ${Money.formatBrl(income)}")
            sb.appendLine("Total de despesas lançadas: ${Money.formatBrl(expense)}")
            sb.appendLine()

            if (transactions.isNotEmpty()) {
                sb.appendLine("Últimas movimentações (até 10, só valor e categoria):")
                transactions.take(10).forEach {
                    val signal = if (it.type == "INCOME") "+" else "-"
                    sb.appendLine("- $signal ${Money.formatBrl(it.amount)} | ${it.category}")
                }
                sb.appendLine()
            }

            if (debts.isNotEmpty()) {
                sb.appendLine("Dívidas:")
                debts.forEach {
                    val due = it.dueDay?.let { day -> " | vence dia $day" } ?: ""
                    sb.appendLine(
                        "- restante ${Money.formatBrl(it.remainingAmount)} de " +
                            "${Money.formatBrl(it.totalAmount)}$due"
                    )
                }
                sb.appendLine()
            }

            if (cards.isNotEmpty()) {
                sb.appendLine("Cartões de crédito:")
                cards.forEach {
                    sb.appendLine(
                        "- fatura ${Money.formatBrl(it.currentInvoice)} | " +
                            "limite disponível ${Money.formatBrl(it.availableLimit)} de " +
                            "${Money.formatBrl(it.limitAmount)} | " +
                            "fecha dia ${it.closingDay}, vence dia ${it.dueDay}"
                    )
                }
                sb.appendLine()
            }

            if (goals.isNotEmpty()) {
                sb.appendLine("Metas:")
                goals.forEach {
                    val progress = if (it.targetAmount > 0) {
                        it.currentAmount / it.targetAmount * 100
                    } else 0.0
                    sb.appendLine(
                        "- ${it.title}: ${Money.formatBrl(it.currentAmount)} de " +
                            "${Money.formatBrl(it.targetAmount)} (${progress.toInt()}%)"
                    )
                }
            }

            return sb.toString()
        }
    }
}
