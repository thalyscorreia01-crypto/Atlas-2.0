package com.atlasfinance.app.data.repository

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
