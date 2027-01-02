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

    private data class Config(
        val api: AiApi,
        val apiKey: String,
        val model: String
    )

    @Volatile
    private var config: Config? = null

    private val sharedClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /** Apaga a configuração em memória (chave removida nas Configurações). */
    fun clear() {
        config = null
    }

    fun configure(
        baseUrl: String,
        apiKey: String,
        model: String = SettingsRepository.DEFAULT_MODEL
    ) {
        val key = apiKey.trim()
        if (key.isBlank()) {
            clear()
            return
        }
        val normalized = normalizeBaseUrl(baseUrl)
        // URL inválida (sem https://, sem host) não pode derrubar o app:
        // mantém desconfigurado e a tela orienta a corrigir.
        val validUrl = runCatching {
            val parsed = java.net.URL(normalized)
            parsed.protocol == "https" && !parsed.host.isNullOrBlank()
        }.getOrDefault(false)
        if (!validUrl) {
            clear()
            return
        }
        // Sem interceptor de log: requisições contêm a chave e o
        // contexto financeiro, e isso não deve ir para o logcat.
        val api = runCatching {
            Retrofit.Builder()
                .baseUrl(normalized)
                .client(sharedClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(AiApi::class.java)
        }.getOrNull() ?: run {
            clear()
            return
        }
        config = Config(
            api = api,
            apiKey = key,
            model = model.trim().ifBlank { SettingsRepository.DEFAULT_MODEL }
        )
    }

    fun isConfigured(): Boolean = config != null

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

            val current = config ?: return Result.failure(
                Exception("IA não configurada. Configure a chave em Configurações.")
            )
            val request = ChatRequest(
                model = current.model,
                messages = messages,
                temperature = 0.6
            )

            val response = current.api.chatCompletion(
                authorization = "Bearer ${current.apiKey}",
                request = request
            )

            val content = response.choices.firstOrNull()?.message?.content
                ?: return Result.failure(Exception("Resposta vazia da IA"))

            Result.success(content)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(friendlyError(e)))
        }
    }

    /**
     * "Posso comprar isso?" com foto: envia a imagem (base64 JPEG) para
     * o modelo configurado. Só funciona se o modelo tiver visão (ex.:
     * Gemini, GPT-4o, Llama vision no Groq). O modelo padrão de texto
     * retorna erro — nesse caso a tela oferece descrever manualmente.
     */
    suspend fun analyzePurchasePhoto(
        imageBase64Jpeg: String,
        userNote: String,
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
            val prompt = "Olhe a foto deste produto (e o preço, se aparecer) e responda: " +
                "vale a pena eu comprar? Comece com o veredito em uma linha " +
                "(\"Vale a pena\", \"Não vale a pena\" ou \"Espera\"), depois justifique " +
                "com os números do meu contexto financeiro abaixo. Se o preço não " +
                "aparecer na foto, diga que precisa do preço. " +
                (if (userNote.isBlank()) "" else "Observação minha: $userNote ") +
                "\n\nCONTEXTO FINANCEIRO (resumo mínimo):\n$financialContext"
            val current = config ?: return Result.failure(
                Exception("IA não configurada. Configure a chave em Configurações.")
            )
            val request = VisionChatRequest(
                model = current.model,
                messages = listOf(
                    VisionMessageDto(
                        role = "user",
                        content = listOf(
                            ContentPart(type = "text", text = prompt),
                            ContentPart(
                                type = "image_url",
                                image_url = ImageUrl("data:image/jpeg;base64,$imageBase64Jpeg")
                            )
                        )
                    )
                )
            )
            val response = current.api.chatCompletionVision(
                authorization = "Bearer ${current.apiKey}",
                request = request
            )
            val content = response.choices.firstOrNull()?.message?.content
                ?: return Result.failure(Exception("Resposta vazia da IA"))
            Result.success(content)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(Exception(friendlyError(e)))
        }
    }

    /** Relatório semanal gerado pela IA a partir do resumo local. */
    suspend fun weeklyReport(localSummary: String, financialContext: String): Result<String> {
        return sendMessage(
            userMessage = "Gere meu relatório financeiro da semana em português, direto e curto: " +
                "1) como foi a semana em 2-3 frases; 2) onde o dinheiro foi (categorias); " +
                "3) um alerta, se houver; 4) uma dica prática para a próxima semana. " +
                "Use somente estes números da semana:\n$localSummary",
            history = emptyList(),
            financialContext = financialContext
        )
    }

    /** Erros do provedor/rede traduzidos, com próximo passo. */
    private fun friendlyError(e: Exception): String {
        val message = e.message ?: ""
        return when {
            message.contains("401") || message.contains("403") ->
                "A chave de IA foi recusada pelo provedor. Confira a chave " +
                    "em Configurações (crie uma grátis em console.groq.com/keys)."
            message.contains("429") ->
                "O provedor limitou as consultas por agora (plano gratuito). " +
                    "Espere um pouco e tente de novo."
            message.contains("404") ->
                "Modelo ou endereço não encontrado no provedor. Confira o " +
                    "modelo e a Base URL em Configurações."
            e is java.net.UnknownHostException ||
                e is java.net.ConnectException ||
                e is java.net.SocketTimeoutException ->
                "Sem conexão com o provedor de IA. Confira sua internet e tente de novo."
            else -> "Erro ao falar com a IA: $message"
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
            sb.appendLine(
                "Saldo em dinheiro das movimentações: " +
                    Money.formatBrl(balance)
            )
            sb.appendLine(
                "Regra do cartão: compra no crédito já conta como " +
                    "despesa na compra; pagamento de fatura é " +
                    "transferência e NÃO é gasto novo. Nunca some os dois."
            )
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

            val activeDebts = debts.filter { it.remainingAmount > 0 }
            if (activeDebts.isNotEmpty()) {
                sb.appendLine("Dívidas:")
                activeDebts.forEach {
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
                    val committed = it.currentInvoice + it.futureInstallmentsTotal
                    val free = if (it.limitAmount > 0) {
                        it.limitAmount - committed
                    } else {
                        it.availableLimit
                    }
                    sb.appendLine(
                        "- fatura atual ${Money.formatBrl(it.currentInvoice)} | " +
                            "parcelas futuras comprometidas " +
                            "${Money.formatBrl(it.futureInstallmentsTotal)}" +
                            if (it.futureInstallmentsCount > 0) {
                                " em ${it.futureInstallmentsCount}x"
                            } else {
                                ""
                            } +
                            " | limite realmente livre ${Money.formatBrl(free)} de " +
                            "${Money.formatBrl(it.limitAmount)} | " +
                            "fecha dia ${it.closingDay}, vence dia ${it.dueDay}. " +
                            "Ao avaliar compra no crédito, considere só o " +
                            "limite realmente livre."
                    )
                }
                sb.appendLine()
            }

            val openGoals = goals.filter { !it.isCompleted }
            if (openGoals.isNotEmpty()) {
                sb.appendLine("Metas:")
                openGoals.forEach {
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
