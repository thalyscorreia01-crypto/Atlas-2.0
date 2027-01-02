package com.atlasfinance.app.ui.screens.spreadsheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.Money
import com.atlasfinance.app.util.SpreadsheetRow

/**
 * "Minha planilha": tela inicial de configuração, em formato de planilha.
 * A pessoa monta receitas, despesas fixas, cartões e dívidas; ao salvar,
 * isso vira contas recorrentes automáticas, orçamentos, cartões e
 * dívidas no resto do app — teto diário, previsão e alertas já nascem
 * certos. Pode ser refeita depois em Configurações, sem duplicar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpreadsheetScreen(
    isFirstRun: Boolean,
    onDone: () -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: SpreadsheetViewModel = viewModel()
) {
    val data by viewModel.data.collectAsState()
    val loaded by viewModel.loaded.collectAsState()
    val saving by viewModel.saving.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val incomeCategories = categories.filter { it.type == "INCOME" }.map { it.name }
        .ifEmpty { listOf("Salário", "Freelance", "Investimentos", "Outros") }
    val expenseCategories = categories.filter { it.type == "EXPENSE" }.map { it.name }
        .ifEmpty {
            listOf(
                "Alimentação", "Transporte", "Moradia", "Lazer", "Saúde",
                "Educação", "Compras", "Assinaturas", "Outros"
            )
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Minha planilha",
                            fontWeight = FontWeight.Bold,
                            color = AtlasTextPrimary
                        )
                        Text(
                            "Monte uma vez, o Atlas cuida do resto",
                            style = MaterialTheme.typography.bodySmall,
                            color = AtlasTextSecondary
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                "Voltar",
                                tint = AtlasTextPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AtlasBlack)
            )
        },
        containerColor = AtlasBlack,
        bottomBar = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(AtlasDarkSurface)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    TotalCell(
                        "Receitas", data.totalIncome, AtlasGreen,
                        Modifier.weight(1f)
                    )
                    TotalCell(
                        "Despesas fixas", data.totalExpense, AtlasRed,
                        Modifier.weight(1f)
                    )
                    TotalCell(
                        "Sobra no mês", data.monthlyLeftover,
                        if (data.monthlyLeftover >= 0) AtlasCyan else AtlasRed,
                        Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = { viewModel.save(onDone) },
                    enabled = loaded && !saving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AtlasGreen,
                        contentColor = AtlasBlack
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isFirstRun) "Salvar planilha e entrar no Atlas"
                        else "Salvar planilha",
                        fontWeight = FontWeight.Bold
                    )
                }
                if (isFirstRun) {
                    TextButton(
                        onClick = { viewModel.skip(onDone) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fazer depois", color = AtlasTextSecondary)
                    }
                }
            }
        }
    ) { padding ->
        if (!loaded) {
            Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = AtlasGreen)
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        AtlasGreen.copy(alpha = 0.30f),
                                        Color(0xFF0B2A4A),
                                        Color(0xFF2A1454)
                                    )
                                ),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(16.dp)
                    ) {
                        Text(
                            "Preencha quanto você ganha e suas despesas fixas do mês. " +
                                "Ao salvar, o Atlas lança essas contas sozinho todo mês, " +
                                "cria os orçamentos e já calcula seu teto diário e a " +
                                "previsão do mês — sem você digitar tudo de novo. " +
                                "Linhas em branco são ignoradas.",
                            color = AtlasTextPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            item {
                SheetSection(
                    icon = Icons.Default.ArrowDownward,
                    title = "Quanto você ganha",
                    subtitle = "Receitas mensais e o dia que caem",
                    color = AtlasGreen,
                    rows = data.incomes,
                    categoryNames = incomeCategories,
                    dayLabel = "Dia",
                    addLabel = "Adicionar receita",
                    onRowsChange = { viewModel.update(data.copy(incomes = it)) }
                )
            }

            item {
                SheetSection(
                    icon = Icons.Default.ArrowUpward,
                    title = "Suas despesas fixas",
                    subtitle = "Contas e gastos de todo mês, com vencimento",
                    color = AtlasRed,
                    rows = data.expenses,
                    categoryNames = expenseCategories,
                    dayLabel = "Vence",
                    addLabel = "Adicionar despesa",
                    onRowsChange = { viewModel.update(data.copy(expenses = it)) }
                )
            }

            item {
                SheetSection(
                    icon = Icons.Default.CreditCard,
                    title = "Cartões (se tiver)",
                    subtitle = "Nome do cartão, fatura atual e dia de vencimento",
                    color = AtlasCyan,
                    rows = data.cards,
                    categoryNames = listOf("Cartão de crédito"),
                    dayLabel = "Vence",
                    addLabel = "Adicionar cartão",
                    showCategory = false,
                    onRowsChange = { viewModel.update(data.copy(cards = it)) }
                )
            }

            item {
                SheetSection(
                    icon = Icons.Default.AccountBalance,
                    title = "Dívidas (se tiver)",
                    subtitle = "Nome, quanto ainda deve e dia de vencimento",
                    color = AtlasOrange,
                    rows = data.debts,
                    categoryNames = listOf("Outros"),
                    dayLabel = "Vence",
                    addLabel = "Adicionar dívida",
                    showCategory = false,
                    onRowsChange = { viewModel.update(data.copy(debts = it)) }
                )
            }

            item {
                Text(
                    "Você pode editar esta planilha quando quiser em " +
                        "Configurações → Minha planilha. Editar atualiza as contas " +
                        "recorrentes e orçamentos sem duplicar nada.",
                    color = AtlasTextTertiary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun TotalCell(
    label: String,
    value: Double,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = AtlasTextSecondary, style = MaterialTheme.typography.bodySmall)
        Text(
            Money.formatBrl(value),
            color = color,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1
        )
    }
}

@Composable
private fun SheetSection(
    icon: ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    rows: List<SpreadsheetRow>,
    categoryNames: List<String>,
    dayLabel: String,
    addLabel: String,
    showCategory: Boolean = true,
    onRowsChange: (List<SpreadsheetRow>) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        subtitle,
                        color = AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    Money.formatBrl(rows.sumOf { it.amount.coerceAtLeast(0.0) }),
                    color = color,
                    fontWeight = FontWeight.Bold
                )
            }

            // Cabeçalho da planilha
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Nome",
                    color = AtlasTextTertiary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1.4f)
                )
                Text(
                    "Valor (R$)",
                    color = AtlasTextTertiary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    dayLabel,
                    color = AtlasTextTertiary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.width(64.dp)
                )
                Spacer(Modifier.width(40.dp))
            }

            rows.forEach { row ->
                SheetRowEditor(
                    row = row,
                    categoryNames = categoryNames,
                    showCategory = showCategory,
                    onChange = { updated ->
                        onRowsChange(rows.map { if (it.id == row.id) updated else it })
                    },
                    onRemove = { onRowsChange(rows.filter { it.id != row.id }) }
                )
            }

            OutlinedButton(
                onClick = {
                    onRowsChange(
                        rows + SpreadsheetRow(
                            category = categoryNames.firstOrNull() ?: "Outros"
                        )
                    )
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(addLabel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetRowEditor(
    row: SpreadsheetRow,
    categoryNames: List<String>,
    showCategory: Boolean,
    onChange: (SpreadsheetRow) -> Unit,
    onRemove: () -> Unit
) {
    var amountText by remember(row.id) {
        mutableStateOf(
            if (row.amount > 0) {
                "%.2f".format(java.util.Locale.US, row.amount).replace(".", ",")
            } else {
                ""
            }
        )
    }
    var dayText by remember(row.id) { mutableStateOf(row.day.toString()) }
    var categoryExpanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = row.name,
                onValueChange = { onChange(row.copy(name = it)) },
                singleLine = true,
                modifier = Modifier.weight(1.4f),
                colors = sheetFieldColors()
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { text ->
                    amountText = text.filter { it.isDigit() || it == ',' || it == '.' }
                    onChange(row.copy(amount = Money.parseBrl(amountText) ?: 0.0))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                colors = sheetFieldColors()
            )
            OutlinedTextField(
                value = dayText,
                onValueChange = { text ->
                    dayText = text.filter { it.isDigit() }.take(2)
                    val day = dayText.toIntOrNull()
                    if (day != null && day in 1..31) onChange(row.copy(day = day))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(64.dp),
                colors = sheetFieldColors()
            )
            IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Default.Delete,
                    "Remover linha",
                    tint = AtlasTextTertiary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (showCategory && categoryNames.size > 1) {
            ExposedDropdownMenuBox(
                expanded = categoryExpanded,
                onExpandedChange = { categoryExpanded = it }
            ) {
                OutlinedTextField(
                    value = row.category,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Categoria") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                    colors = sheetFieldColors()
                )
                ExposedDropdownMenu(
                    expanded = categoryExpanded,
                    onDismissRequest = { categoryExpanded = false }
                ) {
                    categoryNames.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category) },
                            onClick = {
                                onChange(row.copy(category = category))
                                categoryExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun sheetFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AtlasGreen,
    unfocusedBorderColor = AtlasTextTertiary,
    focusedLabelColor = AtlasGreen,
    unfocusedLabelColor = AtlasTextSecondary,
    focusedTextColor = AtlasTextPrimary,
    unfocusedTextColor = AtlasTextPrimary,
    cursorColor = AtlasGreen
)
