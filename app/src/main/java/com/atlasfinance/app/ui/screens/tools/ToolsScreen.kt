package com.atlasfinance.app.ui.screens.tools

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.util.Money
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class DueItem(val day: Int, val label: String, val amount: Double?)

/**
 * Área Ferramentas: relatório semanal, foto de compra, voz,
 * orçamentos, assinaturas, desafios, calendário de vencimentos,
 * calculadoras, simulador e backup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(viewModel: ToolsViewModel = viewModel()) {
    val transactions by viewModel.transactions.collectAsState()
    val balance by viewModel.balance.collectAsState()
    val budgets by viewModel.budgets.collectAsState()
    val challenges by viewModel.challenges.collectAsState()
    val bills by viewModel.bills.collectAsState()
    val cards by viewModel.cards.collectAsState()
    val debts by viewModel.debts.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val weeklyReport by viewModel.weeklyReport.collectAsState()
    val weeklyReportAt by viewModel.weeklyReportAt.collectAsState()
    val message by viewModel.message.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val photoResult by viewModel.photoResult.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    // --- Lançamento por voz ---
    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) viewModel.addVoiceEntry(spoken)
        }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceLauncher.launch(voiceIntent())
        }
    }
    fun startVoice() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            scope.launch { snackbar.showSnackbar("Reconhecimento de voz não disponível neste aparelho.") }
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            runCatching { voiceLauncher.launch(voiceIntent()) }
                .onFailure {
                    scope.launch {
                        snackbar.showSnackbar("Reconhecimento de voz não disponível neste aparelho.")
                    }
                }
        } else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // --- Foto de compra ---
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var photoNote by remember { mutableStateOf("") }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> photoUri = uri }

    // --- Backup ---
    var pendingImport by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    snackbar.showSnackbar("Backup exportado.")
                }.onFailure {
                    snackbar.showSnackbar("Falha ao exportar: ${it.message}")
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    pendingImport = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.onFailure {
                    snackbar.showSnackbar("Falha ao ler o arquivo: ${it.message}")
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ferramentas", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AtlasBlack, titleContentColor = AtlasTextPrimary
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = AtlasBlack
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                DailyAndForecastCard(transactions, balance)
            }
            item {
                WeeklyReportCard(
                    report = weeklyReport,
                    generatedAt = weeklyReportAt,
                    busy = busy,
                    onGenerate = { viewModel.generateWeeklyReport() }
                )
            }
            item {
                PhotoPurchaseCard(
                    photoUri = photoUri,
                    note = photoNote,
                    onNoteChange = { photoNote = it },
                    result = photoResult,
                    busy = busy,
                    onPickPhoto = { photoLauncher.launch("image/*") },
                    onAnalyzePhoto = {
                        photoUri?.let { viewModel.analyzePhoto(it, photoNote) }
                    },
                    onAnalyzeText = {
                        if (photoNote.isNotBlank()) viewModel.analyzePurchaseText(photoNote)
                    }
                )
            }
            item {
                VoiceCard(onStartVoice = { startVoice() })
            }
            item {
                BudgetsCard(
                    budgets = budgets,
                    transactions = transactions,
                    categoryNames = categories.filter { it.type == "EXPENSE" }.map { it.name },
                    onSave = { cat, limit -> viewModel.saveBudget(cat, limit) },
                    onDelete = { viewModel.deleteBudget(it) }
                )
            }
            item {
                SubscriptionsCard(transactions)
            }
            item {
                ChallengesCard(
                    challenges = challenges,
                    transactions = transactions,
                    categoryNames = categories.filter { it.type == "EXPENSE" }.map { it.name },
                    onAdd = { title, cat, days -> viewModel.addChallenge(title, cat, days) },
                    onDelete = { viewModel.deleteChallenge(it) }
                )
            }
            item {
                DueCalendarCard(
                    bills = bills,
                    cards = cards,
                    debts = debts,
                    onAddBill = { name, amount, day -> viewModel.addBill(name, amount, day) },
                    onDeleteBill = { viewModel.deleteBill(it) }
                )
            }
            item { CostPerUseCard() }
            item { InstallmentCard() }
            item { SimulatorCard() }
            item {
                BackupCard(
                    busy = busy,
                    onExport = { exportLauncher.launch("atlas-backup.json") },
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                )
            }
        }
    }

    pendingImport?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            containerColor = AtlasCard,
            title = { Text("Importar backup?", color = AtlasTextPrimary) },
            text = {
                Text(
                    "Isso substitui os dados atuais do Atlas pelos dados do arquivo. " +
                        "A chave de IA não é alterada.",
                    color = AtlasTextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.importBackupJson(json)
                    pendingImport = null
                }, colors = ButtonDefaults.textButtonColors(contentColor = AtlasGreen)) {
                    Text("Importar e substituir")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingImport = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = AtlasTextSecondary)
                ) { Text("Cancelar") }
            }
        )
    }
}

private fun voiceIntent(): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
        putExtra(
            RecognizerIntent.EXTRA_PROMPT,
            "Fale, por exemplo: gastei 30 no mercado"
        )
    }

@Composable
private fun ToolCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = AtlasGreen, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = AtlasTextSecondary
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AtlasGreen, unfocusedBorderColor = AtlasTextTertiary,
    focusedLabelColor = AtlasGreen, unfocusedLabelColor = AtlasTextSecondary,
    focusedTextColor = AtlasTextPrimary, unfocusedTextColor = AtlasTextPrimary,
    cursorColor = AtlasGreen
)

@Composable
private fun MoneyField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == ',' || c == '.' }) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier,
        colors = fieldColors()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryDropdown(
    categories: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    label: String = "Categoria"
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
            colors = fieldColors()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            categories.forEach { cat ->
                DropdownMenuItem(
                    text = { Text(cat) },
                    onClick = {
                        onSelect(cat)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DailyAndForecastCard(
    transactions: List<com.atlasfinance.app.data.local.entity.TransactionEntity>,
    balance: Double
) {
    val daily = FinanceInsights.dailyAllowance(transactions, balance)
    val forecast = FinanceInsights.monthForecast(transactions, balance)
    val unusual = FinanceInsights.unusualSpending(transactions)
    ToolCard(
        Icons.Default.Today,
        "Hoje e o mês",
        "Teto diário e previsão de fim de mês"
    ) {
        Text(
            "Você pode gastar até ${Money.formatBrl(daily)} por dia até o fim do mês.",
            color = if (daily >= 0) AtlasGreen else AtlasRed,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Ritmo atual: ${Money.formatBrl(forecast.dailyPace)}/dia • " +
                "previsão de gasto do mês: ${Money.formatBrl(forecast.projectedExpense)} • " +
                "saldo projetado: ${Money.formatBrl(forecast.projectedBalance)}.",
            color = AtlasTextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
        if (forecast.willBeNegative) {
            Text(
                "⚠ No ritmo atual, o mês fecha apertado/no vermelho. Segura os gastos não essenciais.",
                color = AtlasOrange,
                style = MaterialTheme.typography.bodySmall
            )
        }
        unusual.forEach { item ->
            Text(
                "⚠ Gasto incomum em ${item.category}: ${Money.formatBrl(item.currentMonth)} " +
                    "este mês (${"%.1f".format(item.ratio)}x sua média de " +
                    "${Money.formatBrl(item.monthlyAverage)}).",
                color = AtlasOrange,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun WeeklyReportCard(
    report: String,
    generatedAt: Long,
    busy: Boolean,
    onGenerate: () -> Unit
) {
    ToolCard(
        Icons.Default.Summarize,
        "Relatório semanal",
        "Resumo dos últimos 7 dias (IA se configurada, senão regras locais)"
    ) {
        if (report.isNotBlank()) {
            if (generatedAt > 0) {
                val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")) }
                Text(
                    "Gerado em ${fmt.format(generatedAt)}",
                    color = AtlasTextTertiary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(report, color = AtlasTextPrimary, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(
                "Nenhum relatório gerado ainda.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Button(
            onClick = onGenerate,
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(
                containerColor = AtlasGreen, contentColor = AtlasBlack
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy) "Gerando..." else "Gerar relatório da semana")
        }
    }
}

@Composable
private fun PhotoPurchaseCard(
    photoUri: Uri?,
    note: String,
    onNoteChange: (String) -> Unit,
    result: String?,
    busy: Boolean,
    onPickPhoto: () -> Unit,
    onAnalyzePhoto: () -> Unit,
    onAnalyzeText: () -> Unit
) {
    val context = LocalContext.current
    val bitmap = remember(photoUri) {
        photoUri?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    android.graphics.BitmapFactory.decodeStream(input)
                }
            }.getOrNull()
        }
    }
    ToolCard(
        Icons.Default.PhotoCamera,
        "Posso comprar isso?",
        "Mande a foto do produto/preço ou descreva abaixo"
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Foto do produto",
                modifier = Modifier.fillMaxWidth().height(180.dp)
            )
        }
        OutlinedTextField(
            value = note,
            onValueChange = onNoteChange,
            label = { Text("Produto, preço e forma de pagamento") },
            placeholder = { Text("Ex.: tênis de R$ 400 em 4x") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onPickPhoto,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AtlasCyan)
            ) {
                Icon(Icons.Default.Image, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Escolher foto")
            }
            Button(
                onClick = { if (photoUri != null) onAnalyzePhoto() else onAnalyzeText() },
                enabled = !busy && (photoUri != null || note.isNotBlank()),
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AtlasGreen, contentColor = AtlasBlack
                )
            ) {
                Text(if (busy) "Analisando..." else "Analisar")
            }
        }
        Text(
            "A análise da foto precisa de um modelo de IA com visão. " +
                "Sem ele, descreva o produto e o preço que a IA analisa pelo texto.",
            color = AtlasTextTertiary,
            style = MaterialTheme.typography.bodySmall
        )
        if (result != null) {
            Text(result, color = AtlasTextPrimary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun VoiceCard(onStartVoice: () -> Unit) {
    ToolCard(
        Icons.Default.Mic,
        "Lançamento por voz",
        "Fale: \"gastei 30 no mercado\" ou \"recebi 1500 de salário\""
    ) {
        Button(
            onClick = onStartVoice,
            colors = ButtonDefaults.buttonColors(
                containerColor = AtlasCyan, contentColor = AtlasBlack
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Mic, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Falar lançamento")
        }
    }
}

@Composable
private fun BudgetsCard(
    budgets: List<com.atlasfinance.app.data.local.entity.CategoryBudgetEntity>,
    transactions: List<com.atlasfinance.app.data.local.entity.TransactionEntity>,
    categoryNames: List<String>,
    onSave: (String, Double) -> Unit,
    onDelete: (com.atlasfinance.app.data.local.entity.CategoryBudgetEntity) -> Unit
) {
    var category by remember(categoryNames) {
        mutableStateOf(categoryNames.firstOrNull() ?: "Alimentação")
    }
    var limitText by remember { mutableStateOf("") }
    val monthExpenses = FinanceInsights.monthTransactions(transactions)
        .filter { it.type == "EXPENSE" }
        .groupBy { it.category }
        .mapValues { (_, txs) -> txs.sumOf { it.amount } }

    ToolCard(
        Icons.Default.PieChart,
        "Orçamento por categoria",
        "Limite mensal com barra de progresso"
    ) {
        if (budgets.isEmpty()) {
            Text(
                "Nenhum orçamento definido ainda.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
        budgets.forEach { budget ->
            val spent = monthExpenses[budget.category] ?: 0.0
            val ratio = if (budget.monthlyLimit > 0) {
                (spent / budget.monthlyLimit).toFloat()
            } else 0f
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        budget.category,
                        color = AtlasTextPrimary,
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${Money.formatBrl(spent)} / ${Money.formatBrl(budget.monthlyLimit)}",
                        color = if (ratio >= 1f) AtlasRed else AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    IconButton(onClick = { onDelete(budget) }) {
                        Icon(Icons.Default.Delete, "Excluir orçamento", tint = AtlasTextTertiary)
                    }
                }
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = when {
                        ratio >= 1f -> AtlasRed
                        ratio >= 0.8f -> AtlasOrange
                        else -> AtlasGreen
                    },
                    trackColor = AtlasTextTertiary.copy(0.3f)
                )
                if (ratio >= 1f) {
                    Text(
                        "Orçamento estourado em ${Money.formatBrl(spent - budget.monthlyLimit)}.",
                        color = AtlasRed,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        if (categoryNames.isNotEmpty()) {
            CategoryDropdown(categoryNames, category, { category = it })
        }
        MoneyField(limitText, { limitText = it }, "Limite mensal (R$)", Modifier.fillMaxWidth())
        Button(
            onClick = {
                val limit = Money.parseBrl(limitText)
                if (limit != null && limit > 0) {
                    onSave(category, limit)
                    limitText = ""
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = AtlasGreen, contentColor = AtlasBlack
            ),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Salvar orçamento") }
    }
}

@Composable
private fun SubscriptionsCard(
    transactions: List<com.atlasfinance.app.data.local.entity.TransactionEntity>
) {
    val subscriptions = remember(transactions) {
        FinanceInsights.detectSubscriptions(transactions)
    }
    val total = subscriptions.sumOf { it.amount }
    ToolCard(
        Icons.Default.Subscriptions,
        "Assinaturas detectadas",
        "Cobranças que se repetem mês a mês"
    ) {
        if (subscriptions.isEmpty()) {
            Text(
                "Nenhuma assinatura detectada ainda. Conforme os lançamentos " +
                    "se repetem, elas aparecem aqui.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            subscriptions.forEach { sub ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(sub.description, color = AtlasTextPrimary, maxLines = 1)
                        Text(
                            "${sub.category} • ${sub.occurrences}x lançada",
                            color = AtlasTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        "${Money.formatBrl(sub.amount)}/mês",
                        color = AtlasCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Text(
                "Total em assinaturas: ${Money.formatBrl(total)}/mês " +
                    "(${Money.formatBrl(total * 12)}/ano).",
                color = AtlasTextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ChallengesCard(
    challenges: List<com.atlasfinance.app.data.local.entity.ChallengeEntity>,
    transactions: List<com.atlasfinance.app.data.local.entity.TransactionEntity>,
    categoryNames: List<String>,
    onAdd: (String, String, Int) -> Unit,
    onDelete: (com.atlasfinance.app.data.local.entity.ChallengeEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember(categoryNames) {
        mutableStateOf(
            categoryNames.firstOrNull { it == "Alimentação" }
                ?: categoryNames.firstOrNull() ?: "Alimentação"
        )
    }
    var daysText by remember { mutableStateOf("7") }

    ToolCard(
        Icons.Default.EmojiEvents,
        "Desafio de economia",
        "Ex.: 7 dias sem delivery"
    ) {
        challenges.forEach { challenge ->
            val progress = FinanceInsights.challengeProgress(challenge, transactions)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(challenge.title, color = AtlasTextPrimary, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Sem gastar em ${challenge.category} • " +
                                "dia ${progress.daysElapsed} de ${progress.daysTotal} • " +
                                "${progress.cleanDays} dias limpos",
                            color = AtlasTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(onClick = { onDelete(challenge) }) {
                        Icon(Icons.Default.Delete, "Excluir desafio", tint = AtlasTextTertiary)
                    }
                }
                LinearProgressIndicator(
                    progress = {
                        if (progress.daysTotal > 0) {
                            progress.daysElapsed.toFloat() / progress.daysTotal
                        } else 0f
                    },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = if (progress.brokenDays > 0) AtlasOrange else AtlasGreen,
                    trackColor = AtlasTextTertiary.copy(0.3f)
                )
                when {
                    progress.succeeded -> Text(
                        "🏆 Desafio cumprido! Nenhum gasto em ${challenge.category}.",
                        color = AtlasGreen,
                        style = MaterialTheme.typography.bodySmall
                    )
                    progress.finished -> Text(
                        "Desafio encerrado com ${progress.brokenDays} dia(s) de gasto. " +
                            "Bora tentar de novo?",
                        color = AtlasOrange,
                        style = MaterialTheme.typography.bodySmall
                    )
                    progress.brokenDays > 0 -> Text(
                        "Você gastou em ${challenge.category} em ${progress.brokenDays} dia(s). " +
                            "Ainda dá pra terminar bem!",
                        color = AtlasOrange,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Nome do desafio") },
            placeholder = { Text("Ex.: 7 dias sem delivery") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors()
        )
        if (categoryNames.isNotEmpty()) {
            CategoryDropdown(categoryNames, category, { category = it }, "Não gastar em")
        }
        OutlinedTextField(
            value = daysText,
            onValueChange = { daysText = it.filter { c -> c.isDigit() } },
            label = { Text("Duração (dias)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors()
        )
        Button(
            onClick = {
                val days = daysText.toIntOrNull()
                if (title.isNotBlank() && days != null && days > 0) {
                    onAdd(title.trim(), category, days)
                    title = ""
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = AtlasGreen, contentColor = AtlasBlack
            ),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Começar desafio") }
    }
}

@Composable
private fun DueCalendarCard(
    bills: List<com.atlasfinance.app.data.local.entity.BillEntity>,
    cards: List<com.atlasfinance.app.data.local.entity.CreditCardEntity>,
    debts: List<com.atlasfinance.app.data.local.entity.DebtEntity>,
    onAddBill: (String, Double, Int) -> Unit,
    onDeleteBill: (com.atlasfinance.app.data.local.entity.BillEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dayText by remember { mutableStateOf("") }

    val now = System.currentTimeMillis()
    val cal = Calendar.getInstance()
    val monthName = remember {
        SimpleDateFormat("MMMM 'de' yyyy", Locale("pt", "BR")).format(now)
            .replaceFirstChar { it.uppercase() }
    }
    val daysInMonth = FinanceInsights.daysInMonth(now)
    val today = FinanceInsights.dayOfMonth(now)
    val firstDayCal = Calendar.getInstance().apply {
        timeInMillis = FinanceInsights.startOfMonth(now)
    }
    // Domingo = 1 ... Sábado = 7; espaços antes do dia 1.
    val leadingBlanks = firstDayCal.get(Calendar.DAY_OF_WEEK) - 1

    val dues = buildList {
        bills.forEach { add(DueItem(it.dueDay, it.name, it.amount)) }
        cards.forEach {
            add(DueItem(it.dueDay, "Fatura ${it.name}", it.currentInvoice))
            add(DueItem(it.closingDay, "Fecha ${it.name}", null))
        }
        debts.forEach { debt ->
            debt.dueDay?.let { add(DueItem(it, "Dívida ${debt.name}", debt.remainingAmount)) }
        }
    }.sortedBy { it.day }
    val dueDays = dues.map { it.day }.toSet()

    ToolCard(
        Icons.Default.CalendarMonth,
        "Calendário de vencimentos",
        monthName
    ) {
        // Grade do mês
        val cells = (List(leadingBlanks) { 0 } + (1..daysInMonth).toList())
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth()) {
                listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { label ->
                    Text(
                        label,
                        modifier = Modifier.weight(1f),
                        color = AtlasTextTertiary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            cells.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        val isToday = day == today
                        val hasDue = day in dueDays
                        Box(
                            modifier = Modifier.weight(1f).height(34.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day > 0) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        day.toString(),
                                        color = when {
                                            isToday -> AtlasGreen
                                            hasDue -> AtlasOrange
                                            else -> AtlasTextSecondary
                                        },
                                        fontWeight = if (isToday || hasDue) {
                                            FontWeight.Bold
                                        } else FontWeight.Normal,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (hasDue) {
                                        Text(
                                            "•",
                                            color = AtlasOrange,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                    repeat(7 - week.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        if (dues.isEmpty()) {
            Text(
                "Nenhum vencimento cadastrado. Adicione contas abaixo; faturas " +
                    "de cartão e dívidas com dia de vencimento entram sozinhas.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            dues.forEach { due ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Dia ${due.day}",
                        color = AtlasOrange,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(64.dp)
                    )
                    Text(due.label, color = AtlasTextPrimary, modifier = Modifier.weight(1f))
                    if (due.amount != null && due.amount > 0) {
                        Text(Money.formatBrl(due.amount), color = AtlasTextSecondary)
                    }
                }
            }
        }
        bills.forEach { bill ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Conta: ${bill.name} • dia ${bill.dueDay} • ${Money.formatBrl(bill.amount)}",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onDeleteBill(bill) }) {
                    Icon(Icons.Default.Delete, "Excluir conta", tint = AtlasTextTertiary)
                }
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nova conta (ex.: Internet)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyField(amountText, { amountText = it }, "Valor (R$)", Modifier.weight(1f))
            OutlinedTextField(
                value = dayText,
                onValueChange = { dayText = it.filter { c -> c.isDigit() }.take(2) },
                label = { Text("Vence dia") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = fieldColors()
            )
        }
        Button(
            onClick = {
                val amount = Money.parseBrl(amountText)
                val day = dayText.toIntOrNull()
                if (name.isNotBlank() && amount != null && amount > 0 &&
                    day != null && day in 1..31
                ) {
                    onAddBill(name.trim(), amount, day)
                    name = ""
                    amountText = ""
                    dayText = ""
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = AtlasGreen, contentColor = AtlasBlack
            ),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Adicionar conta") }
        Text(
            "O Atlas avisa 2 dias antes do vencimento da fatura e das contas " +
                "(ative as notificações do app).",
            color = AtlasTextTertiary,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun CostPerUseCard() {
    var priceText by remember { mutableStateOf("") }
    var usesText by remember { mutableStateOf("") }
    val result = remember(priceText, usesText) {
        val price = Money.parseBrl(priceText)
        val uses = usesText.replace(',', '.').toDoubleOrNull()
        if (price != null && uses != null) {
            FinanceInsights.costPerUse(price, uses)
        } else null
    }
    ToolCard(
        Icons.Default.Calculate,
        "Preço por uso",
        "Quanto custa cada vez que você usa"
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyField(priceText, { priceText = it }, "Preço (R$)", Modifier.weight(1f))
            OutlinedTextField(
                value = usesText,
                onValueChange = { usesText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                label = { Text("Usos/semana") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = fieldColors()
            )
        }
        if (result != null) {
            Text(
                "Custo por uso: ${Money.formatBrl(result.perUse)} • " +
                    "${Money.formatBrl(result.perMonth)}/mês • " +
                    "${result.usesPerYear.toInt()} usos/ano.",
                color = AtlasGreen,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun InstallmentCard() {
    var priceText by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("10") }
    var installmentsText by remember { mutableStateOf("10") }
    var interestText by remember { mutableStateOf("0") }
    val result = remember(priceText, discountText, installmentsText, interestText) {
        val price = Money.parseBrl(priceText)
        val discount = discountText.replace(',', '.').toDoubleOrNull() ?: 0.0
        val installments = installmentsText.toIntOrNull() ?: 0
        val interest = interestText.replace(',', '.').toDoubleOrNull() ?: 0.0
        if (price != null) {
            FinanceInsights.compareInstallments(price, discount, installments, interest)
        } else null
    }
    ToolCard(
        Icons.Default.CreditCard,
        "À vista ou parcelado?",
        "Compara desconto à vista com o total parcelado"
    ) {
        MoneyField(priceText, { priceText = it }, "Preço (R$)", Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = discountText,
                onValueChange = { discountText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                label = { Text("Desconto à vista %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = fieldColors()
            )
            OutlinedTextField(
                value = installmentsText,
                onValueChange = { installmentsText = it.filter { c -> c.isDigit() } },
                label = { Text("Parcelas") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = fieldColors()
            )
            OutlinedTextField(
                value = interestText,
                onValueChange = { interestText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                label = { Text("Juros %/mês") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = fieldColors()
            )
        }
        if (result != null) {
            Text(
                "À vista: ${Money.formatBrl(result.cashTotal)} • " +
                    "Parcelado: ${installmentsText}x de " +
                    "${Money.formatBrl(result.installmentValue)} = " +
                    "${Money.formatBrl(result.installmentTotal)}.",
                color = AtlasTextPrimary
            )
            Text(
                if (result.cashIsCheaper) {
                    "À vista sai ${Money.formatBrl(result.difference)} mais barato."
                } else {
                    "Parcelado sai ${Money.formatBrl(result.difference)} mais barato " +
                        "(sem juros, seu dinheiro rende enquanto isso)."
                },
                color = AtlasGreen,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SimulatorCard() {
    var monthlyText by remember { mutableStateOf("") }
    var yieldText by remember { mutableStateOf("0,8") }
    val monthly = Money.parseBrl(monthlyText)
    val yield = yieldText.replace(',', '.').toDoubleOrNull() ?: 0.0
    ToolCard(
        Icons.Default.TrendingUp,
        "Simulador \"e se\"",
        "Guardar um valor todo mês, com rendimento"
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyField(monthlyText, { monthlyText = it }, "Guardar/mês (R$)", Modifier.weight(1f))
            OutlinedTextField(
                value = yieldText,
                onValueChange = { yieldText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                label = { Text("Rendimento %/mês") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
                colors = fieldColors()
            )
        }
        if (monthly != null && monthly > 0) {
            val six = FinanceInsights.simulateSavings(monthly, 6, yield)
            val twelve = FinanceInsights.simulateSavings(monthly, 12, yield)
            val twentyFour = FinanceInsights.simulateSavings(monthly, 24, yield)
            Text(
                "Em 6 meses: ${Money.formatBrl(six)} • " +
                    "em 1 ano: ${Money.formatBrl(twelve)} • " +
                    "em 2 anos: ${Money.formatBrl(twentyFour)}.",
                color = AtlasGreen,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "Você guardaria ${Money.formatBrl(monthly * 12)} em 1 ano; " +
                    "o rendimento adiciona ${Money.formatBrl(twelve - monthly * 12)}. " +
                    "Simulação simples, sem garantia de retorno.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun BackupCard(
    busy: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    ToolCard(
        Icons.Default.Backup,
        "Backup dos dados",
        "Exportar/importar tudo em arquivo JSON (sem a chave de IA)"
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onExport,
                enabled = !busy,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AtlasGreen, contentColor = AtlasBlack
                )
            ) {
                Icon(Icons.Default.Upload, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Exportar")
            }
            OutlinedButton(
                onClick = onImport,
                enabled = !busy,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AtlasCyan)
            ) {
                Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Importar")
            }
        }
        Text(
            "Guarde o arquivo num lugar seguro: ele tem suas movimentações, " +
                "metas, dívidas, cartões, orçamentos, desafios e contas.",
            color = AtlasTextTertiary,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
