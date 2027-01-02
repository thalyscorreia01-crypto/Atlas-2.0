package com.atlasfinance.app.ui.screens.observe

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.AtlasApplication
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.FutureOutlook
import com.atlasfinance.app.util.Ledger
import com.atlasfinance.app.util.Money
import com.atlasfinance.app.util.StatementImport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

class ObserveViewModel(application: Application) :
    AndroidViewModel(application) {
    private val app = application as AtlasApplication
    private val repo = app.financeRepository
    private val settings = app.settingsRepository

    val transactions = repo.getAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val bills = repo.getAllBills()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val cards = repo.getAllCards()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val balanceAnchorLabel = settings.balanceAnchorLabel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private val _preview =
        MutableStateFlow<StatementImport.Preview?>(null)
    val preview: StateFlow<StatementImport.Preview?> =
        _preview.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun readStatement(content: String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val history = repo.getAllTransactions().first()
                val parsed = withContext(Dispatchers.Default) {
                    StatementImport.parse(content, history)
                }
                _preview.value = StatementImport.preview(parsed, history)
            } catch (e: Exception) {
                _message.value = e.message
                    ?: "Não consegui ler esse extrato."
            } finally {
                _busy.value = false
            }
        }
    }

    fun confirmImport(anchorBalance: Boolean, includeDuplicates: Boolean = false) {
        val preview = _preview.value ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val inserted = repo.importStatement(preview, includeDuplicates)
                val statementBalance = preview.statementBalance
                if (anchorBalance && statementBalance != null) {
                    // Ancora o saldo estimado no saldo real do extrato:
                    // inicial = saldo do extrato - efeito das
                    // movimentações já lançadas.
                    val txs = repo.getAllTransactions().first()
                    val cardNames = repo.getAllCards().first()
                        .map { it.name }
                    // Só até a data do saldo do extrato: o que
                    // entrou/saiu depois continua somando por cima.
                    val until = (preview.statementBalanceDate
                        ?: System.currentTimeMillis()) +
                        com.atlasfinance.app.util.FinanceInsights.DAY_MS
                    val effect = txs.filter { it.date < until }
                        .sumOf { Ledger.cashEffect(it, cardNames) }
                    settings.setInitialBalance(statementBalance - effect)
                    val dateLabel = preview.statementBalanceDate?.let {
                        SimpleDateFormat("dd/MM", Locale("pt", "BR"))
                            .format(it)
                    } ?: "hoje"
                    settings.setBalanceAnchorLabel(
                        "Saldo conferido em $dateLabel pelo extrato"
                    )
                }
                _preview.value = null
                _message.value = if (inserted > 0) {
                    "Pronto: $inserted movimentação(ões) importada(s). " +
                        "Agora eu enxergo seu dinheiro de verdade."
                } else {
                    "Nada novo para importar: tudo já estava aqui."
                }
            } catch (e: Exception) {
                _message.value = e.message ?: "Falha ao importar."
            } finally {
                _busy.value = false
            }
        }
    }

    fun cancelPreview() {
        _preview.value = null
    }

    fun clearMessage() {
        _message.value = null
    }
}

/**
 * "Observar meu dinheiro": importar extrato (OFX/CSV), ver o que vem
 * pela frente e entender, sem juridiquês, por que o Atlas não
 * conecta direto no banco como o Pierre.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ObserveScreen(
    onBack: () -> Unit = {},
    viewModel: ObserveViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preview by viewModel.preview.collectAsState()
    val message by viewModel.message.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val bills by viewModel.bills.collectAsState()
    val cards by viewModel.cards.collectAsState()
    val anchorLabel by viewModel.balanceAnchorLabel.collectAsState()
    var anchorBalance by remember { mutableStateOf(true) }
    var includeDuplicates by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val content = withContext(Dispatchers.IO) {
                        val input = context.contentResolver
                            .openInputStream(uri)
                            ?: error("Não consegui abrir o arquivo")
                        input.use { stream ->
                            val bytes = stream.readBytes()
                            require(bytes.size <= 20 * 1024 * 1024) {
                                "Arquivo grande demais para um extrato"
                            }
                            // Bancos exportam em UTF-8 ou ISO-8859-1.
                            val utf8 = String(bytes, Charsets.UTF_8)
                            if (utf8.contains('\uFFFD')) {
                                String(bytes, Charsets.ISO_8859_1)
                            } else {
                                utf8
                            }
                        }
                    }
                    viewModel.readStatement(content)
                }.onFailure {
                    snackbar.showSnackbar(
                        it.message ?: "Falha ao ler o arquivo"
                    )
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Observar meu dinheiro",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Voltar",
                            tint = AtlasTextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AtlasBlack,
                    titleContentColor = AtlasTextPrimary
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = AtlasBlack
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = AtlasCardElevated
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Importar extrato do banco",
                            color = AtlasTextPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "No app do seu banco, exporte o extrato em " +
                                "OFX ou CSV e importe aqui. Eu leio, " +
                                "categorizo aprendendo com seu histórico " +
                                "e mostro uma prévia antes de confirmar. " +
                                "O arquivo é lido só neste celular e " +
                                "nunca é enviado para servidor nenhum.",
                            color = AtlasTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (anchorLabel.isNotBlank()) {
                            Text(
                                anchorLabel,
                                color = AtlasGreen,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(
                            onClick = {
                                importLauncher.launch(
                                    arrayOf("*/*")
                                )
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AtlasGreen,
                                contentColor = AtlasBlack
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (busy) "Lendo extrato..."
                                else "Escolher arquivo do extrato"
                            )
                        }
                        Text(
                            "PDF eu não leio: cada banco monta o seu " +
                                "e não dá para ler com segurança. OFX " +
                                "funciona em todo banco.",
                            color = AtlasTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            preview?.let { current ->
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = AtlasCard
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Prévia da importação (${current.format})",
                                color = AtlasTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                current.summary,
                                color = AtlasCyan
                            )
                            current.statementBalance?.let { balance ->
                                Row(
                                    verticalAlignment =
                                        androidx.compose.ui.Alignment
                                            .CenterVertically
                                ) {
                                    Checkbox(
                                        checked = anchorBalance,
                                        onCheckedChange = {
                                            anchorBalance = it
                                        }
                                    )
                                    Text(
                                        "Usar o saldo do extrato " +
                                            "(${Money.formatBrl(balance)}) " +
                                            "como meu saldo conferido",
                                        color = AtlasTextPrimary,
                                        style = MaterialTheme
                                            .typography.bodySmall
                                    )
                                }
                            }
                            if (current.duplicateCount > 0) {
                                Row(
                                    verticalAlignment =
                                        androidx.compose.ui.Alignment
                                            .CenterVertically
                                ) {
                                    Checkbox(
                                        checked = includeDuplicates,
                                        onCheckedChange = {
                                            includeDuplicates = it
                                        }
                                    )
                                    Text(
                                        "Importar também as que já " +
                                            "existiam (se forem compras " +
                                            "iguais de verdade)",
                                        color = AtlasTextPrimary,
                                        style = MaterialTheme
                                            .typography.bodySmall
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.confirmImport(
                                            anchorBalance,
                                            includeDuplicates
                                        )
                                    },
                                    enabled = !busy,
                                    colors = ButtonDefaults
                                        .buttonColors(
                                            containerColor = AtlasGreen,
                                            contentColor = AtlasBlack
                                        ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        "Importar ${current.newCount} novas"
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.cancelPreview()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Cancelar") }
                            }
                        }
                    }
                }
                items(current.items.take(50)) { previewItem ->
                    val item = previewItem.item
                    val dateLabel = SimpleDateFormat(
                        "dd/MM/yyyy", Locale("pt", "BR")
                    ).format(item.date)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.description,
                                color = if (previewItem.duplicate) {
                                    AtlasTextSecondary
                                } else {
                                    AtlasTextPrimary
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "$dateLabel · ${item.category}" +
                                    if (previewItem.duplicate) {
                                        " · já existia"
                                    } else {
                                        ""
                                    },
                                color = AtlasTextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            (if (item.type == "INCOME") "+" else "-") +
                                Money.formatBrl(item.amount),
                            color = when {
                                previewItem.duplicate -> AtlasTextSecondary
                                item.type == "INCOME" -> AtlasGreen
                                item.type == Ledger.TYPE_TRANSFER ->
                                    AtlasCyan
                                else -> AtlasRed
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                val items = FutureOutlook.items(
                    bills, cards, transactions
                )
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = AtlasCard
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "O que vem pela frente (60 dias)",
                            color = AtlasTextPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (items.isEmpty()) {
                            Text(
                                "Nenhum compromisso mapeado ainda. " +
                                    "Cadastre contas recorrentes e o " +
                                    "cartão, ou importe o extrato, que " +
                                    "eu passo a vigiar o futuro.",
                                color = AtlasTextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            FutureOutlook.totalsByMonth(items)
                                .forEach { (month, total) ->
                                    Text(
                                        "$month: ${Money.formatBrl(total)}",
                                        color = AtlasCyan,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            items.take(15).forEach { future ->
                                val dateLabel = SimpleDateFormat(
                                    "dd/MM", Locale("pt", "BR")
                                ).format(future.date)
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement =
                                        Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "$dateLabel · ${future.label}",
                                        color = AtlasTextPrimary,
                                        style = MaterialTheme
                                            .typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        Money.formatBrl(future.amount),
                                        color = AtlasOrange,
                                        style = MaterialTheme
                                            .typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = AtlasCard
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Por que o Atlas não conecta direto no banco?",
                            color = AtlasTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Apps como o Pierre usam o Open Finance, o " +
                                "sistema oficial do Banco Central. Para " +
                                "entrar nele, a empresa precisa ser uma " +
                                "instituição regulada ou pagar um " +
                                "intermediário — o Atlas ainda não é " +
                                "nenhum dos dois, e não vai fingir que é.",
                            color = AtlasTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "No lugar disso, eu observo do jeito " +
                                "possível e gratuito: notificações do " +
                                "banco em tempo real (se você permitir), " +
                                "extrato importado por você para " +
                                "conferir tudo, e agentes que avisam " +
                                "sozinhos. E o diferencial: seus dados " +
                                "ficam só no seu celular — nenhum " +
                                "servidor meu vê seu dinheiro.",
                            color = AtlasTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
