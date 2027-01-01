package com.atlasfinance.app.ui.screens.transactions

import androidx.compose.foundation.background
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
    var filterType by remember { mutableStateOf("ALL") }
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")) }

    val filtered = when (filterType) {
        "INCOME" -> transactions.filter { it.type == "INCOME" }
        "EXPENSE" -> transactions.filter { it.type == "EXPENSE" }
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

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(filtered, key = { it.id }) { tx ->
                    TransactionCard(
                        tx = tx,
                        currency = currency,
                        dateFormat = dateFormat,
                        onDelete = { viewModel.deleteTransaction(tx) }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddTransactionDialog(
            categories = categories.map { it.name },
            onDismiss = { showAddDialog = false },
            onConfirm = { type, amount, desc, category ->
                viewModel.addTransaction(type, amount, desc, category)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun TransactionCard(
    tx: TransactionEntity,
    currency: NumberFormat,
    dateFormat: SimpleDateFormat,
    onDelete: () -> Unit
) {
    val isIncome = tx.type == "INCOME"
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                    .background(if (isIncome) AtlasGreen.copy(0.15f) else AtlasRed.copy(0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    null,
                    tint = if (isIncome) AtlasGreen else AtlasRed,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.description, style = MaterialTheme.typography.bodyMedium, color = AtlasTextPrimary, maxLines = 1)
                Text(
                    "${tx.category} • ${dateFormat.format(Date(tx.date))}" +
                            if (tx.isFromNotification) " • Auto" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = AtlasTextSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (if (isIncome) "+" else "-") + currency.format(tx.amount),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isIncome) AtlasGreen else AtlasRed,
                    fontWeight = FontWeight.SemiBold
                )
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
    categories: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (type: String, amount: Double, description: String, category: String) -> Unit
) {
    var type by remember { mutableStateOf("EXPENSE") }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(categories.firstOrNull() ?: "Outros") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasCard,
        title = { Text("Nova movimentação", color = AtlasTextPrimary) },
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
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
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
