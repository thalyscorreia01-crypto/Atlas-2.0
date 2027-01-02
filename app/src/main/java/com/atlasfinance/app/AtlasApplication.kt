package com.atlasfinance.app

import android.app.Application
import com.atlasfinance.app.data.local.AtlasDatabase
import com.atlasfinance.app.data.remote.AiService
import com.atlasfinance.app.data.repository.FinanceRepository
import com.atlasfinance.app.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AtlasApplication : Application() {

    lateinit var database: AtlasDatabase
        private set

    lateinit var financeRepository: FinanceRepository
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var aiService: AiService
        private set

    override fun onCreate() {
        super.onCreate()
        database = AtlasDatabase.getInstance(this)
        financeRepository = FinanceRepository(
            database,
            database.transactionDao(),
            database.debtDao(),
            database.creditCardDao(),
            database.goalDao(),
            database.categoryDao(),
            database.categoryBudgetDao(),
            database.challengeDao(),
            database.billDao()
        )
        settingsRepository = SettingsRepository(this)
        aiService = AiService()
        // Lembrete de fatura (2 dias antes do vencimento) via WorkManager.
        runCatching { com.atlasfinance.app.service.ReminderScheduler.schedule(this) }
        // Migra chave de API antiga (texto puro) para formato criptografado.
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { settingsRepository.migrateApiKeyIfNeeded() }
        }
    }
}
