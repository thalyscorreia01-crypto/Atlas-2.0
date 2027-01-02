package com.atlasfinance.app.ui.screens.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.data.local.entity.TransactionEntity
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.Automation
import com.atlasfinance.app.util.Money
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel = viewModel()
) {
    val transactions by viewModel.transactions.collectAsState()
    val categories by viewModel.categories.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var filterType by remember { mutableStateOf("ALL") }
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")) }

    val pendingCount = transactions.count { !it.reviewed }
    val filtered = when (filterType) {
        "INCOME" -> transactions.filter { it.type == "INCOME" }
        "EXPENSE" -> transactions.filter { it.type == "EXPENSE" }
        "PENDING" -> transactions.filter { !it.reviewed }
        else -> transactions
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Movimentações", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AtlasBlack, titleContentColor = AtlasTextPrimary)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = AtlasGreen,
                contentColor = AtlasBlack
            ) {
                Icon(Icons.Default.Add, contentDescription = "Adicionar")
            }
        },
        containerColor = AtlasBlack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            // Filter chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                FilterChip(
                    selected = filterType == "ALL",
                    onClick = { filterType = "ALL" },
                    label = { Text("Todas") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AtlasGreen.copy(0.2f),
                        selectedLabelColor = AtlasGreen
                    )
                )
                FilterChip(
                    selected = filterType == "INCOME",
                    onClick = { filterType = "INCOME" },
                    label = { Text("Receitas") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AtlasGreen.copy(0.2f),
                        selectedLabelColor = AtlasGreen
                    )
                )
                FilterChip(
                    selected = filterType == "EXPENSE",
                    onClick = { filterType = "EXPENSE" },
                    label = { Text("Despesas") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AtlasRed.copy(0.2f),
                        selectedLabelColor = AtlasRed
                    )
                )
            }

            if (pendingCount > 0) {
                FilterChip(
                    selected = filterType == "PENDING",
                    onClick = { filterType = "PENDING" },
                    label = { Text("Para confirmar ($pendingCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AtlasOrange.copy(0.2f),
                        selectedLabelColor = AtlasOrange
                    ),
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(filtered, key = { it.id }) { tx ->
                    TransactionCard(
                        tx = tx,
                        currency = currency,
                        dateFormat = dateFormat,
                        onDelete = { viewModel.deleteTransaction(tx) },
                        onClick = { editingTx = tx },
                        onConfirm = { viewModel.confirmTransaction(tx) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddTransactionDialog(
            categories = categories,
            history = transactions,
            onDismiss = { showAddDialog = false },
            onConfirm = { type, amount, desc, category ->
                viewModel.addTransaction(type, amount, desc, category)
                showAddDialog = false
            }
        )
    }

    editingTx?.let { tx ->
        AddTransactionDialog(
            categories = categories,
            history = transactions,
            initial = tx,
            onDismiss = { editingTx = null },
            onConfirm = { type, amount, desc, category ->
                viewModel.updateTransaction(
                    tx.copy(type = type, amount = amount, description = desc, category = category)
                )
                editingTx = null
            }
        )
    }
}

@Composable
private fun TransactionCard(
    tx: TransactionEntity,
    currency: NumberFormat,
    dateFormat: SimpleDateFormat,
    onDelete: () -> Unit,
    onClick: () -> Unit = {},
    onConfirm: () -> Unit = {}
) {
    val isIncome = tx.type == "INCOME"
    val isTransfer = tx.type == "TRANSFER"
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isIncome) AtlasGreen.copy(0.15f) else if (isTransfer) AtlasCyan.copy(0.15f) else AtlasRed.copy(0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    null,
                    tint = if (isIncome) AtlasGreen else if (isTransfer) AtlasCyan else AtlasRed,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.description, style = MaterialTheme.typography.bodyMedium, color = AtlasTextPrimary, maxLines = 1)
                Text(
                    "${tx.category} • ${dateFormat.format(Date(tx.date))}" +
                            (if (isTransfer) " • não é gasto novo" else "") +
                            (if (tx.isFromNotification) " • Auto" else "") +
                            if (!tx.reviewed) " • confirmar" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = AtlasTextSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (if (isIncome) "+" else "-") + currency.format(tx.amount),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isIncome) AtlasGreen else if (isTransfer) AtlasCyan else AtlasRed,
                    fontWeight = FontWeight.SemiBold
                )
                if (!tx.reviewed) {
                    IconButton(onClick = onConfirm, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.CheckCircle, "Confirmar", tint = AtlasGreen, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Delete, null, tint = AtlasTextTertiary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTransactionDialog(
    categories: List<com.atlasfinance.app.data.local.entity.CategoryEntity>,
    history: List<TransactionEntity> = emptyList(),
    initial: TransactionEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (type: String, amount: Double, description: String, category: String) -> Unit
) {
    var type by remember { mutableStateOf(initial?.type ?: "EXPENSE") }
    var amountText by remember {
        mutableStateOf(
            initial?.let { "%.2f".format(java.util.Locale.US, it.amount).replace(".", ",") }
                ?: ""
        )
    }
    var description by remember {
        mutableStateOf(initial?.description?.removePrefix("[Auto] ") ?: "")
    }
    val typeCategories = categories.filter { it.type == type }.map { it.name }
        .ifEmpty { listOf("Outros") }
    var category by remember {
        mutableStateOf(
            initial?.category
                ?: categories.firstOrNull { it.type == "EXPENSE" }?.name
                ?: "Outros"
        )
    }
    // Trocar Receita/Despesa reseta para uma categoria daquele tipo.
    LaunchedEffect(type) {
        if (initial == null && category !in typeCategories) {
            category = typeCategories.first()
        }
    }
    var categoryTouched by remember { mutableStateOf(initial != null) }
    var expanded by remember { mutableStateOf(false) }

    // Preenchimento inteligente: aprende com o histórico enquanto digita.
    val suggestion = remember(description, type) {
        if (description.length >= 3) {
            Automation.suggestCategory(description, type, history)
        } else {
            null
        }
    }
    LaunchedEffect(suggestion) {
        if (!categoryTouched && suggestion != null) {
            category = suggestion.category
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasCard,
        title = { Text(if (initial == null) "Nova movimentação" else "Editar movimentação", color = AtlasTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == "INCOME",
                        onClick = { type = "INCOME" },
                        label = { Text("Receita") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AtlasGreen.copy(0.25f),
                            selectedLabelColor = AtlasGreen
                        )
                    )
                    FilterChip(
                        selected = type == "EXPENSE",
                        onClick = { type = "EXPENSE" },
                        label = { Text("Despesa") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AtlasRed.copy(0.25f),
                            selectedLabelColor = AtlasRed
                        )
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text("Valor (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = textFieldColors()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição") },
                    singleLine = true,
                    colors = textFieldColors()
                )
                if (suggestion != null && initial == null) {
                    Text(
                        "Sugestão do Atlas: ${suggestion.category}" +
                            (suggestion.typicalAmount?.let {
                                " • valor típico ${Money.formatBrl(it)}"
                            } ?: "") +
                            if (suggestion.learned) " (aprendido do seu histórico)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasCyan
                    )
                    if (suggestion.typicalAmount != null && amountText.isBlank()) {
                        TextButton(onClick = {
                            amountText = "%.2f".format(
                                java.util.Locale.US, suggestion.typicalAmount
                            ).replace(".", ",")
                        }) {
                            Text(
                                "Usar valor típico ${Money.formatBrl(suggestion.typicalAmount)}",
                                color = AtlasGreen
                            )
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Categoria") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        colors = textFieldColors()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        typeCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    categoryTouched = true
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = Money.parseBrl(amountText)
                    if (amount != null && amount > 0 && description.isNotBlank()) {
                        onConfirm(type, amount, description, category)
                    }
                },
                colors = ButtonDefaults.textButtonColors(contentColor = AtlasGreen)
            ) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = ButtonDefaults.textButtonColors(contentColor = AtlasTextSecondary)) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AtlasGreen,
    unfocusedBorderColor = AtlasTextTertiary,
    focusedLabelColor = AtlasGreen,
    unfocusedLabelColor = AtlasTextSecondary,
    focusedTextColor = AtlasTextPrimary,
    unfocusedTextColor = AtlasTextPrimary,
    cursorColor = AtlasGreen
)
