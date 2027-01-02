package com.atlasfinance.app.ui.screens.tools

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.data.local.entity.BillEntity
import com.atlasfinance.app.data.local.entity.CategoryBudgetEntity
import com.atlasfinance.app.data.local.entity.ChallengeEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import com.atlasfinance.app.data.remote.AiService
import com.atlasfinance.app.data.repository.BackupSnapshot
import com.atlasfinance.app.util.Automation
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.util.Money
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class ToolsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AtlasApplication
    private val repo = app.financeRepository
    private val settings = app.settingsRepository
    private val aiService = app.aiService
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    val transactions = repo.getAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val balance = combine(
        repo.getBalance(), settings.initialBalance
    ) { movement, initial -> movement + initial }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)
    val budgets = repo.getAllBudgets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val challenges = repo.getAllChallenges()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bills = repo.getAllBills()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val cards = repo.getAllCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val debts = repo.getAllDebts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val goals = repo.getAllGoals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val categories = repo.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weeklyReport = settings.weeklyReport
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")
    val weeklyReportAt = settings.weeklyReportAt
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _photoResult = MutableStateFlow<String?>(null)
    val photoResult: StateFlow<String?> = _photoResult.asStateFlow()

    init {
        viewModelScope.launch {
            combine(settings.apiKey, settings.apiBaseUrl, settings.aiModel) { key, url, model ->
                Triple(key, url, model)
            }.collect { (key, url, model) ->
                aiService.configure(url, key, model)
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    // --- Orçamentos ---
    fun saveBudget(category: String, limit: Double) {
        viewModelScope.launch {
            repo.upsertBudget(CategoryBudgetEntity(category = category, monthlyLimit = limit))
            _message.value = "Orçamento de $category salvo: ${Money.formatBrl(limit)}/mês."
        }
    }

    /** Cria/atualiza orçamentos a partir do histórico, sem digitar. */
    fun applySuggestedBudgets() {
        viewModelScope.launch {
            val suggestions = Automation.suggestBudgets(transactions.value)
            if (suggestions.isEmpty()) {
                _message.value =
                    "Ainda não há histórico suficiente para sugerir orçamentos."
                return@launch
            }
            suggestions.forEach { suggestion ->
                repo.upsertBudget(
                    CategoryBudgetEntity(
                        category = suggestion.category,
                        monthlyLimit = suggestion.suggestedLimit
                    )
                )
            }
            _message.value =
                "${suggestions.size} orçamento(s) criado(s) pelo seu histórico. " +
                    "Você pode ajustar qualquer um depois."
        }
    }

    fun deleteBudget(budget: CategoryBudgetEntity) {
        viewModelScope.launch { repo.deleteBudget(budget) }
    }

    // --- Desafios ---
    fun addChallenge(title: String, category: String, days: Int) {
        viewModelScope.launch {
            repo.insertChallenge(
                ChallengeEntity(title = title, category = category, days = days)
            )
            _message.value = "Desafio criado: $title ($days dias)."
        }
    }

    fun deleteChallenge(challenge: ChallengeEntity) {
        viewModelScope.launch { repo.deleteChallenge(challenge) }
    }

    // --- Contas / vencimentos ---
    fun addBill(
        name: String,
        amount: Double,
        dueDay: Int,
        category: String = "Outros",
        autoLaunch: Boolean = false
    ) {
        viewModelScope.launch {
            repo.insertBill(
                BillEntity(
                    name = name,
                    amount = amount,
                    dueDay = dueDay,
                    category = category,
                    autoLaunch = autoLaunch
                )
            )
            _message.value = if (autoLaunch) {
                "Conta cadastrada: $name será lançada automaticamente todo dia $dueDay."
            } else {
                "Conta cadastrada: $name vence dia $dueDay."
            }
        }
    }

    fun setBillAutoLaunch(bill: BillEntity, enabled: Boolean) {
        viewModelScope.launch {
            repo.updateBill(bill.copy(autoLaunch = enabled))
            _message.value = if (enabled) {
                "${bill.name} agora é lançada automaticamente todo mês."
            } else {
                "Lançamento automático de ${bill.name} desligado."
            }
        }
    }

    /** Assinatura detectada vira conta com lançamento automático. */
    fun subscriptionToAutoBill(subscription: FinanceInsights.Subscription) {
        viewModelScope.launch {
            val day = FinanceInsights.dayOfMonth(subscription.lastDate)
            val exists = bills.value.any {
                it.name.equals(subscription.description, ignoreCase = true)
            }
            if (exists) {
                _message.value = "${subscription.description} já está nas contas recorrentes."
                return@launch
            }
            repo.insertBill(
                BillEntity(
                    name = subscription.description,
                    amount = subscription.amount,
                    dueDay = day,
                    category = subscription.category,
                    autoLaunch = true,
                    // Já foi lançada neste mês (é a origem da detecção).
                    lastLaunchedMonth = Automation.monthKey(System.currentTimeMillis())
                )
            )
            _message.value =
                "${subscription.description} agora é lançada automaticamente todo dia $day."
        }
    }

    /** Dividir conta: lança só a minha parte; o resto é quem me deve. */
    fun launchMyShare(amount: Double, owedToMe: Double) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            repo.insertTransaction(
                TransactionEntity(
                    type = "EXPENSE",
                    amount = amount,
                    description = "Minha parte da conta dividida",
                    category = "Alimentação",
                    date = System.currentTimeMillis(),
                    notes = "quem me deve: " +
                        com.atlasfinance.app.util.Money.formatBrl(owedToMe)
                )
            )
            _message.value = "Sua parte lançada. Te devem " +
                com.atlasfinance.app.util.Money.formatBrl(owedToMe) + "."
        }
    }

    fun deleteBill(bill: BillEntity) {
        viewModelScope.launch { repo.deleteBill(bill) }
    }

    // --- Voz ---
    fun addVoiceEntry(phrase: String) {
        val entry = FinanceInsights.parseVoiceEntry(phrase)
        if (entry == null) {
            _message.value =
                "Não entendi o valor em \"$phrase\". Tente: \"gastei 30 no mercado\"."
            return
        }
        viewModelScope.launch {
            val learned = Automation.suggestCategory(
                entry.description, entry.type, transactions.value
            )?.category
            repo.insertTransaction(
                TransactionEntity(
                    type = entry.type,
                    amount = entry.amount,
                    description = entry.description,
                    category = learned ?: entry.category,
                    date = System.currentTimeMillis()
                )
            )
            val kind = if (entry.type == "INCOME") "Receita" else "Despesa"
            _message.value =
                "$kind lançada por voz: ${Money.formatBrl(entry.amount)} em ${learned ?: entry.category}."
        }
    }

    // --- Relatório semanal ---
    fun generateWeeklyReport() {
        viewModelScope.launch {
            _busy.value = true
            try {
                val now = System.currentTimeMillis()
                val weekStart = FinanceInsights.startOfDay(now) - 6 * FinanceInsights.DAY_MS
                val week = transactions.value.filter { it.date >= weekStart }
                val income = week.filter { it.type == "INCOME" }.sumOf { it.amount }
                val expense = week.filter { it.type == "EXPENSE" }.sumOf { it.amount }
                val byCategory = week.filter { it.type == "EXPENSE" }
                    .groupBy { it.category }
                    .mapValues { (_, txs) -> txs.sumOf { it.amount } }
                    .entries.sortedByDescending { it.value }
                val top = byCategory.firstOrNull()
                val unusual = FinanceInsights.unusualSpending(transactions.value, now)
                val forecast = FinanceInsights.monthForecast(transactions.value, balance.value, now)
                val daily = FinanceInsights.dailyAllowance(transactions.value, balance.value, now)

                val localSummary = buildString {
                    appendLine("Últimos 7 dias: receitas ${Money.formatBrl(income)}, despesas ${Money.formatBrl(expense)}, saldo da semana ${Money.formatBrl(income - expense)}.")
                    if (byCategory.isNotEmpty()) {
                        appendLine("Gastos por categoria:")
                        byCategory.forEach { (cat, total) ->
                            appendLine("- $cat: ${Money.formatBrl(total)}")
                        }
                    }
                    appendLine("Teto diário atual: ${Money.formatBrl(daily)}.")
                    appendLine("Previsão de gasto do mês: ${Money.formatBrl(forecast.projectedExpense)}.")
                    if (unusual.isNotEmpty()) {
                        appendLine("Gasto incomum: " + unusual.joinToString { it.category })
                    }
                }

                val localReport = buildString {
                    appendLine("Relatório da semana (gerado no aparelho)")
                    appendLine()
                    appendLine("Receitas: ${Money.formatBrl(income)}")
                    appendLine("Despesas: ${Money.formatBrl(expense)}")
                    appendLine("Saldo da semana: ${Money.formatBrl(income - expense)}")
                    if (top != null) {
                        appendLine("Maior gasto: ${top.key} (${Money.formatBrl(top.value)})")
                    }
                    if (unusual.isNotEmpty()) {
                        appendLine(
                            "Alerta: gasto incomum em " +
                                unusual.joinToString { it.category } + "."
                        )
                    }
                    appendLine(
                        if (forecast.willBeNegative) {
                            "Atenção: no ritmo atual, o mês fecha apertado/no vermelho."
                        } else {
                            "No ritmo atual, o mês fecha no azul."
                        }
                    )
                    appendLine("Teto diário sugerido: ${Money.formatBrl(daily)}.")
                }

                val key = settings.apiKey.first()
                val report = if (key.isNotBlank() && aiService.isConfigured()) {
                    val context = AiService.buildFinancialContext(
                        balance.value,
                        repo.getTotalIncome().first(),
                        repo.getTotalExpense().first(),
                        transactions.value,
                        debts.value,
                        cards.value,
                        goals.value
                    )
                    aiService.weeklyReport(localSummary, context)
                        .getOrElse { localReport }
                } else {
                    localReport
                }
                settings.setWeeklyReport(report)
                _message.value = "Relatório semanal gerado."
            } catch (e: Exception) {
                _message.value = "Não consegui gerar o relatório: ${e.message}"
            } finally {
                _busy.value = false
            }
        }
    }

    // --- Foto: posso comprar isso? ---
    fun analyzePhoto(uri: Uri, note: String) {
        viewModelScope.launch {
            _busy.value = true
            _photoResult.value = null
            try {
                val base64 = withContext(Dispatchers.IO) { encodeImage(uri) }
                if (base64 == null) {
                    _photoResult.value =
                        "Não consegui ler essa imagem. Tente outra foto."
                    return@launch
                }
                val key = settings.apiKey.first()
                if (key.isBlank() || !aiService.isConfigured()) {
                    _photoResult.value =
                        "Para analisar a foto, configure a chave de IA em Configurações " +
                            "(grátis em console.groq.com/keys). Ou descreva o produto e o " +
                            "preço no campo abaixo que eu analiso pelo texto."
                    return@launch
                }
                val context = AiService.buildFinancialContext(
                    balance.value,
                    repo.getTotalIncome().first(),
                    repo.getTotalExpense().first(),
                    transactions.value,
                    debts.value,
                    cards.value,
                    goals.value
                )
                val result = aiService.analyzePurchasePhoto(base64, note, context)
                _photoResult.value = result.getOrElse { e ->
                    "O modelo configurado não conseguiu analisar a foto " +
                        "(${e.message ?: "erro desconhecido"}). Modelos com visão " +
                        "(Gemini, GPT-4o, Llama vision) funcionam; o padrão de texto não. " +
                        "Descreva o produto e o preço abaixo que eu analiso pelo texto."
                }
            } catch (e: Exception) {
                _photoResult.value = "Erro ao analisar a foto: ${e.message}"
            } finally {
                _busy.value = false
            }
        }
    }

    /** Análise de compra por descrição manual (fallback sem visão). */
    fun analyzePurchaseText(description: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val context = AiService.buildFinancialContext(
                    balance.value,
                    repo.getTotalIncome().first(),
                    repo.getTotalExpense().first(),
                    transactions.value,
                    debts.value,
                    cards.value,
                    goals.value
                )
                val result = aiService.sendMessage(
                    "Vale a pena comprar isto? $description",
                    emptyList(),
                    context
                )
                _photoResult.value = result.getOrElse { e ->
                    "IA não configurada ou erro: ${e.message}. " +
                        "Configure a chave em Configurações."
                }
            } finally {
                _busy.value = false
            }
        }
    }

    private fun encodeImage(uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            app.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val input = app.contentResolver.openInputStream(uri) ?: return null
            val original = input.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return null
            val maxSide = 1024
            val scale = minOf(
                1f,
                maxSide.toFloat() / maxOf(original.width, original.height).toFloat()
            )
            val bitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                original
            }
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output)
            Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    // --- Backup ---
    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        gson.toJson(repo.exportSnapshot())
    }

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val snapshot = withContext(Dispatchers.IO) {
                    gson.fromJson(json, BackupSnapshot::class.java)
                }
                if (snapshot == null) {
                    _message.value = "Arquivo de backup inválido."
                    return@launch
                }
                repo.importSnapshot(
                    snapshot.copy(
                        transactions = snapshot.transactions ?: emptyList(),
                        debts = snapshot.debts ?: emptyList(),
                        cards = snapshot.cards ?: emptyList(),
                        goals = snapshot.goals ?: emptyList(),
                        categories = snapshot.categories ?: emptyList(),
                        budgets = snapshot.budgets ?: emptyList(),
                        challenges = snapshot.challenges ?: emptyList(),
                        bills = snapshot.bills ?: emptyList()
                    )
                )
                _message.value =
                    "Backup importado: ${snapshot.transactions?.size ?: 0} movimentações restauradas."
            } catch (e: Exception) {
                _message.value = "Não consegui importar o backup: ${e.message}"
            } finally {
                _busy.value = false
            }
        }
    }
}
