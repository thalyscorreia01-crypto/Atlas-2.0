package com.atlasfinance.app.ui.screens.planning

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.data.local.entity.DebtEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.util.Money
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanningScreen(viewModel: PlanningViewModel = viewModel()) {
    val goals by viewModel.goals.collectAsState()
    val debts by viewModel.debts.collectAsState()
    var showAddGoal by remember { mutableStateOf(false) }
    var showAddDebt by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Planejamento", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AtlasBlack, titleContentColor = AtlasTextPrimary)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (tab == 0) showAddGoal = true else showAddDebt = true },
                containerColor = AtlasGreen,
                contentColor = AtlasBlack
            ) {
                Icon(Icons.Default.Add, "Adicionar")
            }
        },
        containerColor = AtlasBlack
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(
                selectedTabIndex = tab,
                containerColor = AtlasBlack,
                contentColor = AtlasGreen
            ) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Metas") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Dívidas") })
            }

            if (tab == 0) {
                if (goals.isEmpty()) {
                    EmptyState("Crie suas próprias metas financeiras")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(goals) { goal ->
                            GoalCard(
                                goal, currency,
                                onDelete = { viewModel.deleteGoal(goal) },
                                onAddAmount = { amount -> viewModel.addToGoal(goal, amount) }
                            )
                        }
                    }
                }
            } else {
                if (debts.isEmpty()) {
                    EmptyState("Cadastre suas dívidas para organizar o pagamento")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(debts) { debt ->
                            DebtCard(debt, currency, onDelete = { viewModel.deleteDebt(debt) })
                        }
                    }
                }
            }
        }
    }

    if (showAddGoal) {
        AddGoalDialog(onDismiss = { showAddGoal = false }) { title, target, months ->
            viewModel.addGoal(title, target, months)
            showAddGoal = false
        }
    }
    if (showAddDebt) {
        AddDebtDialog(onDismiss = { showAddDebt = false }) { name, total, remaining ->
            viewModel.addDebt(name, total, remaining)
            showAddDebt = false
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Flag, null, tint = AtlasTextTertiary, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(12.dp))
            Text(message, color = AtlasTextSecondary)
        }
    }
}

@Composable
private fun GoalCard(
    goal: GoalEntity,
    currency: NumberFormat,
    onDelete: () -> Unit,
    onAddAmount: (Double) -> Unit
) {
    val progress = if (goal.targetAmount > 0) (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
    val forecast = FinanceInsights.goalForecast(goal)
    var showAddAmount by remember { mutableStateOf(false) }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(goal.title, style = MaterialTheme.typography.titleMedium, color = AtlasTextPrimary, modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, null, tint = AtlasTextTertiary) }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = AtlasGreen,
                trackColor = AtlasTextTertiary.copy(0.3f)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "${currency.format(goal.currentAmount)} / ${currency.format(goal.targetAmount)}  (${(progress * 100).toInt()}%)",
                style = MaterialTheme.typography.bodySmall,
                color = AtlasTextSecondary
            )
            Spacer(Modifier.height(6.dp))
            if (forecast.remaining <= 0) {
                Text(
                    "🏆 Meta alcançada!",
                    style = MaterialTheme.typography.bodySmall,
                    color = AtlasGreen,
                    fontWeight = FontWeight.Bold
                )
            } else if (forecast.perWeek != null && forecast.weeksLeft != null) {
                val deadlineText = goal.deadline?.let {
                    SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(it)
                } ?: ""
                Text(
                    "Faltam ${currency.format(forecast.remaining)} em ${forecast.weeksLeft} semanas " +
                        "(até $deadlineText): guarde ${currency.format(forecast.perWeek)}/semana " +
                        "(${currency.format(forecast.perMonth ?: 0.0)}/mês).",
                    style = MaterialTheme.typography.bodySmall,
                    color = AtlasCyan
                )
                Text(
                    if (forecast.onTrack == true) {
                        "Ritmo atual: ${currency.format(forecast.pacePerWeek)}/semana — você está no caminho ✓"
                    } else {
                        "Ritmo atual: ${currency.format(forecast.pacePerWeek)}/semana — abaixo do necessário, acelera um pouco."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (forecast.onTrack == true) AtlasGreen else AtlasOrange
                )
            } else {
                Text(
                    "Faltam ${currency.format(forecast.remaining)}. " +
                        "Ritmo atual: ${currency.format(forecast.pacePerWeek)}/semana. " +
                        "Crie a meta com prazo para ver quanto guardar por semana.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AtlasTextSecondary
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showAddAmount = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AtlasGreen)
            ) {
                Text("Adicionar aporte")
            }
        }
    }
    if (showAddAmount) {
        var amountText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddAmount = false },
            containerColor = AtlasCard,
            title = { Text("Aporte em ${goal.title}", color = AtlasTextPrimary) },
            text = {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text("Valor guardado (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = fieldColors()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val amount = Money.parseBrl(amountText)
                    if (amount != null && amount != 0.0) {
                        onAddAmount(amount)
                        showAddAmount = false
                    }
                }, colors = ButtonDefaults.textButtonColors(contentColor = AtlasGreen)) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddAmount = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = AtlasTextSecondary)
                ) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun DebtCard(debt: DebtEntity, currency: NumberFormat, onDelete: () -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(debt.name, style = MaterialTheme.typography.titleMedium, color = AtlasTextPrimary)
                Text(
                    "Restante: ${currency.format(debt.remainingAmount)} de ${currency.format(debt.totalAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AtlasRed
                )
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, null, tint = AtlasTextTertiary) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddGoalDialog(onDismiss: () -> Unit, onConfirm: (String, Double, Int?) -> Unit) {
    var title by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var months by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasCard,
        title = { Text("Nova meta", color = AtlasTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título da meta") }, singleLine = true, colors = fieldColors())
                OutlinedTextField(value = target, onValueChange = { target = it.filter { c -> c.isDigit() || c == ',' || c == '.' } }, label = { Text("Valor alvo (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, colors = fieldColors())
                OutlinedTextField(value = months, onValueChange = { months = it.filter { c -> c.isDigit() } }, label = { Text("Prazo em meses (opcional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = fieldColors())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val t = Money.parseBrl(target)
                if (title.isNotBlank() && t != null && t > 0) {
                    onConfirm(title, t, months.toIntOrNull())
                }
            }, colors = ButtonDefaults.textButtonColors(contentColor = AtlasGreen)) { Text("Criar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = ButtonDefaults.textButtonColors(contentColor = AtlasTextSecondary)) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDebtDialog(onDismiss: () -> Unit, onConfirm: (String, Double, Double) -> Unit) {
    var name by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("") }
    var remaining by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasCard,
        title = { Text("Nova dívida", color = AtlasTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome / Credor") }, singleLine = true, colors = fieldColors())
                OutlinedTextField(value = total, onValueChange = { total = it.filter { c -> c.isDigit() || c == ',' || c == '.' } }, label = { Text("Valor total") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, colors = fieldColors())
                OutlinedTextField(value = remaining, onValueChange = { remaining = it.filter { c -> c.isDigit() || c == ',' || c == '.' } }, label = { Text("Valor restante") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, colors = fieldColors())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val t = Money.parseBrl(total)
                val r = Money.parseBrl(remaining)
                if (name.isNotBlank() && t != null && r != null) onConfirm(name, t, r)
            }, colors = ButtonDefaults.textButtonColors(contentColor = AtlasGreen)) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, colors = ButtonDefaults.textButtonColors(contentColor = AtlasTextSecondary)) { Text("Cancelar") }
        }
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AtlasGreen, unfocusedBorderColor = AtlasTextTertiary,
    focusedLabelColor = AtlasGreen, unfocusedLabelColor = AtlasTextSecondary,
    focusedTextColor = AtlasTextPrimary, unfocusedTextColor = AtlasTextPrimary, cursorColor = AtlasGreen
)
