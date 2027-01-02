package com.atlasfinance.app.data.repository

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "atlas_settings")

/**
 * Configurações do app.
 *
 * A chave de API da IA é do próprio usuário (o ATLAS não tem chave
 * embutida). Por padrão usamos a Groq, que tem plano gratuito:
 * o usuário cria a chave em console.groq.com/keys e cola SOMENTE
 * aqui no app — nunca em chat. Base URL e modelo continuam editáveis
 * para OpenAI, OpenRouter, Gemini ou outro provedor compatível.
 *
 * A chave é guardada criptografada com AES-GCM usando uma chave do
 * Android Keystore (que nunca sai do aparelho). Valores antigos em
 * texto puro são migrados na inicialização.
 */
class SettingsRepository(private val context: Context) {

    companion object {
        private val API_KEY = stringPreferencesKey("api_key")
        private val API_BASE_URL = stringPreferencesKey("api_base_url")
        private val AI_MODEL = stringPreferencesKey("ai_model")
        private val NOTIFICATION_ENABLED = booleanPreferencesKey("notification_monitoring")
        private val WEEKLY_REPORT = stringPreferencesKey("weekly_report")
        private val WEEKLY_REPORT_AT = longPreferencesKey("weekly_report_at")
        private val BILL_REMINDERS = booleanPreferencesKey("bill_reminders")
        private val AUTO_CATEGORIZE = booleanPreferencesKey("auto_categorize")
        private val AUTO_WEEKLY_REPORT = booleanPreferencesKey("auto_weekly_report")
        private val PROACTIVE_ALERTS = booleanPreferencesKey("proactive_alerts")
        private val MONTH_CLOSE = booleanPreferencesKey("month_close_summary")
        private val MONTH_CLOSE_TEXT = stringPreferencesKey("month_close_text")
        private val MONTH_CLOSE_MONTH = stringPreferencesKey("month_close_month")
        private val LAST_ACCOUNT_OR_CARD = stringPreferencesKey("last_account_or_card")
        private val SPREADSHEET_DONE = booleanPreferencesKey("spreadsheet_done")
        private val SPREADSHEET_JSON = stringPreferencesKey("spreadsheet_json")
        private val INTERVIEW_DONE = booleanPreferencesKey("interview_done")
        private val INTERVIEW_JSON = stringPreferencesKey("interview_json")
        private val INTERVIEW_VERSION = intPreferencesKey("interview_version")
        private val INITIAL_BALANCE = doublePreferencesKey("initial_balance")
        private val SIMPLE_MODE = booleanPreferencesKey("simple_mode")
        private val VOICE_INTERVIEW = booleanPreferencesKey("voice_interview_optin")
        private val TTS_VOICE_NAME = stringPreferencesKey("tts_voice_name")
        private val PREMIUM_INTEREST = booleanPreferencesKey("premium_interest")
        private val BALANCE_ANCHOR_LABEL =
            stringPreferencesKey("balance_anchor_label")
        private val AGENT_CHARGES = booleanPreferencesKey("agent_charges")
        private val AGENT_FUTURE = booleanPreferencesKey("agent_future")
        private val AGENT_PATTERN = booleanPreferencesKey("agent_pattern")
        private val DISMISSED_AGENTS =
            stringPreferencesKey("dismissed_agents")

        /** Preset padrão: Groq (gratuito, compatível com API da OpenAI). */
        const val DEFAULT_BASE_URL = "https://api.groq.com/openai/v1/"
        const val DEFAULT_MODEL = "openai/gpt-oss-120b"

        private const val ENCRYPTED_PREFIX = "enc:v1:"
        private const val KEYSTORE_ALIAS = "atlas_api_key"
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
    }

    /** Chave já descriptografada ("" se não houver ou se não der para ler). */
    val apiKey: Flow<String> = context.dataStore.data.map { prefs ->
        decryptApiKey(prefs[API_KEY] ?: "")
    }

    val apiBaseUrl: Flow<String> = context.dataStore.data.map {
        it[API_BASE_URL]?.takeIf { url -> url.isNotBlank() } ?: DEFAULT_BASE_URL
    }

    val aiModel: Flow<String> = context.dataStore.data.map {
        it[AI_MODEL]?.takeIf { model -> model.isNotBlank() } ?: DEFAULT_MODEL
    }

    val notificationMonitoringEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[NOTIFICATION_ENABLED] ?: false }

    suspend fun setApiKey(key: String) {
        val trimmed = key.trim()
        context.dataStore.edit { prefs ->
            if (trimmed.isEmpty()) prefs.remove(API_KEY)
            else prefs[API_KEY] = encryptApiKey(trimmed)
        }
    }

    suspend fun setApiBaseUrl(url: String) {
        context.dataStore.edit { it[API_BASE_URL] = url.trim() }
    }

    suspend fun setAiModel(model: String) {
        context.dataStore.edit { it[AI_MODEL] = model.trim() }
    }

    /** Último relatório semanal gerado (texto) e quando. */
    val weeklyReport: Flow<String> = context.dataStore.data.map { it[WEEKLY_REPORT] ?: "" }
    val weeklyReportAt: Flow<Long> = context.dataStore.data.map { it[WEEKLY_REPORT_AT] ?: 0L }

    suspend fun setWeeklyReport(text: String) {
        context.dataStore.edit {
            it[WEEKLY_REPORT] = text
            it[WEEKLY_REPORT_AT] = System.currentTimeMillis()
        }
    }

    /** Lembrete local de fatura/contas (padrão: ligado). */
    val billRemindersEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[BILL_REMINDERS] ?: true }

    suspend fun setBillReminders(enabled: Boolean) {
        context.dataStore.edit { it[BILL_REMINDERS] = enabled }
    }

    // --- Automação (1.2.0): tudo opt-out simples, padrão ligado ---

    /** Aprender categoria pela descrição/histórico. Padrão: ligado. */
    val autoCategorizeEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[AUTO_CATEGORIZE] ?: true }

    suspend fun setAutoCategorize(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_CATEGORIZE] = enabled }
    }

    /** Gerar o relatório semanal sozinho e avisar. Padrão: ligado. */
    val autoWeeklyReportEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[AUTO_WEEKLY_REPORT] ?: true }

    suspend fun setAutoWeeklyReport(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_WEEKLY_REPORT] = enabled }
    }

    /** Alertas proativos (orçamento, fechamento, gasto incomum). Padrão: ligado. */
    val proactiveAlertsEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[PROACTIVE_ALERTS] ?: true }

    suspend fun setProactiveAlerts(enabled: Boolean) {
        context.dataStore.edit { it[PROACTIVE_ALERTS] = enabled }
    }

    /** Resumo automático do mês anterior no dia 1º. Padrão: ligado. */
    val monthCloseEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[MONTH_CLOSE] ?: true }

    suspend fun setMonthClose(enabled: Boolean) {
        context.dataStore.edit { it[MONTH_CLOSE] = enabled }
    }

    /** Último fechamento de mês gerado (texto + mês yyyy-MM). */
    val monthCloseText: Flow<String> =
        context.dataStore.data.map { it[MONTH_CLOSE_TEXT] ?: "" }
    val monthCloseMonth: Flow<String> =
        context.dataStore.data.map { it[MONTH_CLOSE_MONTH] ?: "" }

    suspend fun setMonthCloseSummary(month: String, text: String) {
        context.dataStore.edit {
            it[MONTH_CLOSE_MONTH] = month
            it[MONTH_CLOSE_TEXT] = text
        }
    }

    /** Última conta/cartão usado num lançamento manual. */
    val lastAccountOrCard: Flow<String> =
        context.dataStore.data.map { it[LAST_ACCOUNT_OR_CARD] ?: "" }

    suspend fun setLastAccountOrCard(value: String) {
        context.dataStore.edit { it[LAST_ACCOUNT_OR_CARD] = value.trim() }
    }

    // --- Planilha inicial ("Minha planilha") ---

    /** Já concluiu ou pulou a planilha inicial. */
    val spreadsheetDone: Flow<Boolean> =
        context.dataStore.data.map { it[SPREADSHEET_DONE] ?: false }

    suspend fun setSpreadsheetDone(done: Boolean) {
        context.dataStore.edit { it[SPREADSHEET_DONE] = done }
    }

    /** Linhas da planilha em JSON (receitas, despesas, cartões, dívidas). */
    val spreadsheetJson: Flow<String> =
        context.dataStore.data.map { it[SPREADSHEET_JSON] ?: "" }

    suspend fun setSpreadsheetJson(json: String) {
        context.dataStore.edit { it[SPREADSHEET_JSON] = json }
    }

    // --- Entrevista inicial inteligente ("Meu perfil financeiro") ---

    /** Já concluiu ou pulou a entrevista inicial. */
    val interviewDone: Flow<Boolean> =
        context.dataStore.data.map { it[INTERVIEW_DONE] ?: false }

    suspend fun setInterviewDone(done: Boolean) {
        context.dataStore.edit { it[INTERVIEW_DONE] = done }
    }

    /**
     * Respostas da entrevista em JSON. Ficam só neste aparelho;
     * nada é enviado a servidor (a IA só recebe o contexto mínimo
     * do chat, quando a pessoa usa a IA).
     */
    val interviewJson: Flow<String> =
        context.dataStore.data.map { it[INTERVIEW_JSON] ?: "" }

    suspend fun setInterviewJson(json: String) {
        context.dataStore.edit { it[INTERVIEW_JSON] = json }
    }

    /** Versão das perguntas já respondidas (2 = entrevista 1.4.0). */
    val interviewVersion: Flow<Int> =
        context.dataStore.data.map { it[INTERVIEW_VERSION] ?: 0 }

    suspend fun setInterviewVersion(version: Int) {
        context.dataStore.edit { it[INTERVIEW_VERSION] = version }
    }

    /**
     * Saldo inicial estimado (quanto a pessoa tinha ao começar).
     * Saldo estimado = inicial + movimentações lançadas. Ajustável
     * em Configurações sem virar lançamento falso.
     */
    val initialBalance: Flow<Double> =
        context.dataStore.data.map { it[INITIAL_BALANCE] ?: 0.0 }

    suspend fun setInitialBalance(value: Double) {
        context.dataStore.edit { it[INITIAL_BALANCE] = value }
    }

    /** Modo simples (padrão): só o essencial na tela e na navegação. */
    val simpleMode: Flow<Boolean> =
        context.dataStore.data.map { it[SIMPLE_MODE] ?: true }

    suspend fun setSimpleMode(enabled: Boolean) {
        context.dataStore.edit { it[SIMPLE_MODE] = enabled }
    }

    /**
     * Voz na entrevista: DESLIGADA por padrão (1.5.0). A voz gratuita
     * do Android é robótica; texto e botões são o caminho principal.
     * Quem quiser, liga aqui ou no botão de som da entrevista.
     * Voz neural futura entraria com a chave de IA da própria pessoa,
     * sem custo embutido — ver README.
     */
    val voiceInterviewEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[VOICE_INTERVIEW] ?: false }

    suspend fun setVoiceInterview(enabled: Boolean) {
        context.dataStore.edit { it[VOICE_INTERVIEW] = enabled }
    }

    /**
     * Voz do Atlas escolhida pela pessoa (nome da voz do Android).
     * Vazio = o app escolhe a melhor voz pt-BR do aparelho.
     */
    val ttsVoiceName: Flow<String> =
        context.dataStore.data.map { it[TTS_VOICE_NAME] ?: "" }

    suspend fun setTtsVoiceName(name: String) {
        context.dataStore.edit { it[TTS_VOICE_NAME] = name }
    }

    /**
     * Interesse num futuro Atlas Premium, registrado SÓ neste
     * aparelho: sem coletar e-mail, sem enviar nada, sem cobrança.
     * Ver PremiumPlan (estrutura, nada ativo).
     */
    val premiumInterest: Flow<Boolean> =
        context.dataStore.data.map { it[PREMIUM_INTEREST] ?: false }

    suspend fun setPremiumInterest(interested: Boolean) {
        context.dataStore.edit { it[PREMIUM_INTEREST] = interested }
    }

    /** "Saldo conferido em 02/01 pelo extrato" (vazio = estimativa). */
    val balanceAnchorLabel: Flow<String> =
        context.dataStore.data.map { it[BALANCE_ANCHOR_LABEL] ?: "" }

    suspend fun setBalanceAnchorLabel(label: String) {
        context.dataStore.edit { it[BALANCE_ANCHOR_LABEL] = label }
    }

    // --- Agentes (1.5.0): poucos, nomeados, ligáveis/desligáveis ---

    val agentChargesEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[AGENT_CHARGES] ?: true }

    suspend fun setAgentCharges(enabled: Boolean) {
        context.dataStore.edit { it[AGENT_CHARGES] = enabled }
    }

    val agentFutureEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[AGENT_FUTURE] ?: true }

    suspend fun setAgentFuture(enabled: Boolean) {
        context.dataStore.edit { it[AGENT_FUTURE] = enabled }
    }

    val agentPatternEnabled: Flow<Boolean> =
        context.dataStore.data.map { it[AGENT_PATTERN] ?: true }

    suspend fun setAgentPattern(enabled: Boolean) {
        context.dataStore.edit { it[AGENT_PATTERN] = enabled }
    }

    /** Avisos de agente já dispensados (ids separados por vírgula). */
    val dismissedAgents: Flow<Set<String>> =
        context.dataStore.data.map { prefs ->
            (prefs[DISMISSED_AGENTS] ?: "")
                .split(",").filter { it.isNotBlank() }.toSet()
        }

    suspend fun dismissAgent(id: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[DISMISSED_AGENTS] ?: "")
                .split(",").filter { it.isNotBlank() }.toMutableSet()
            current += id
            // Não deixar a lista crescer sem fim.
            prefs[DISMISSED_AGENTS] = current.takeLast(50)
                .joinToString(",")
        }
    }

    suspend fun setNotificationMonitoring(enabled: Boolean) {
        context.dataStore.edit { it[NOTIFICATION_ENABLED] = enabled }
    }

    /** Migra uma chave antiga em texto puro para o formato criptografado. */
    suspend fun migrateApiKeyIfNeeded() {
        val stored = context.dataStore.data.first()[API_KEY] ?: return
        if (stored.isBlank() || stored.startsWith(ENCRYPTED_PREFIX)) return
        context.dataStore.edit { it[API_KEY] = encryptApiKey(stored.trim()) }
    }

    // --- Criptografia da chave (Android Keystore, AES-GCM) ---

    private fun encryptApiKey(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val cipherText = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + cipherText
        return ENCRYPTED_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptApiKey(stored: String): String {
        if (stored.isBlank()) return ""
        // Valor antigo em texto puro: devolve como está até a migração rodar.
        if (!stored.startsWith(ENCRYPTED_PREFIX)) return stored
        return try {
            val combined = Base64.decode(stored.removePrefix(ENCRYPTED_PREFIX), Base64.NO_WRAP)
            if (combined.size <= GCM_IV_BYTES) return ""
            val iv = combined.copyOfRange(0, GCM_IV_BYTES)
            val cipherText = combined.copyOfRange(GCM_IV_BYTES, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKeystoreKey(),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        } catch (e: Exception) {
            // Ex.: backup restaurado em outro aparelho, sem a chave do
            // Keystore original. O usuário precisa colar a chave de novo.
            ""
        }
    }

    @Synchronized
    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }
}
