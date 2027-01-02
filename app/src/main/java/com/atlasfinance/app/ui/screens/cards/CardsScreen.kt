package com.atlasfinance.app.ui.screens.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.data.local.entity.CreditCardEntity
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.CardInsights
import com.atlasfinance.app.util.Money

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardsScreen(viewModel: CardsViewModel = viewModel()) {
    val cards by viewModel.cards.collectAsState()
    var editing by remember { mutableStateOf<CreditCardEntity?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<CreditCardEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cartões", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AtlasBlack,
                    titleContentColor = AtlasTextPrimary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = AtlasGreen, contentColor = AtlasBlack
            ) {
                Icon(Icons.Default.Add, "Adicionar cartão")
            }
        },
        containerColor = AtlasBlack
    ) { padding ->
        if (cards.isEmpty()) {
            Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.CreditCard, null,
                        tint = AtlasTextTertiary, modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Nenhum cartão cadastrado", color = AtlasTextSecondary)
                    Text(
                        "Cadastre informando quanto já está gasto que o " +
                            "Atlas considera a situação real.",
                        color = AtlasTextTertiary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(cards) { card ->
                    CreditCardItem(
                        card = card,
                        onDelete = { viewModel.deleteCard(card) },
                        onEdit = { editing = card },
                        onPay = { paying = card }
                    )
                }
            }
        }
    }

    if (showAdd || editing != null) {
        CardDialog(
            existing = editing,
            onDismiss = { showAdd = false; editing = null },
            onConfirm = { name, digits, limit, spent, future, count, closing, due ->
                viewModel.saveCard(
                    editing, name, digits, limit, spent, future, count, closing, due
                )
                showAdd = false
                editing = null
            }
        )
    }

    paying?.let { card ->
        PayInvoiceDialog(
            card = card,
            onDismiss = { paying = null },
            onConfirm = { amount ->
                viewModel.payInvoice(card, amount)
                paying = null
            }
        )
    }
}

@Composable
private fun CreditCardItem(
    card: CreditCardEntity,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onPay: () -> Unit
) {
    val committed = CardInsights.committed(card)
    val free = CardInsights.realAvailable(card)
    val usage = CardInsights.usagePercent(card)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0B2A4A), Color(0xFF3D2A6B), Color(0xFF063B2E))
                    ),
                    RoundedCornerShape(18.dp)
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        card.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, "Editar", tint = AtlasTextSecondary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, "Excluir", tint = AtlasTextTertiary)
                    }
                }
                if (card.lastFourDigits.isNotBlank()) {
                    Text("•••• ${card.lastFourDigits}", color = AtlasTextSecondary)
                }
                if (card.limitAmount > 0) {
                    LinearProgressIndicator(
                        progress = { (usage / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = when {
                            usage >= 90 -> MaterialTheme.colorScheme.error
                            usage >= 70 -> AtlasOrange
                            else -> AtlasGreen
                        },
                        trackColor = AtlasCard
                    )
                    Text(
                        "Usado ${Money.formatBrl(committed)} de " +
                            "${Money.formatBrl(card.limitAmount)} " +
                            "(${usage.toInt()}%) · livre de verdade: " +
                            Money.formatBrl(free),
                        color = AtlasTextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            "Fatura atual",
                            style = MaterialTheme.typography.bodySmall,
                            color = AtlasTextSecondary
                        )
                        Text(
                            Money.formatBrl(card.currentInvoice),
                            color = AtlasOrange, fontWeight = FontWeight.SemiBold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "Próxima fatura (parcelas)",
                            style = MaterialTheme.typography.bodySmall,
                            color = AtlasTextSecondary
                        )
                        Text(
                            Money.formatBrl(CardInsights.nextInvoiceEstimate(card)),
                            color = AtlasCyan, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Text(
                    "Fecha dia ${card.closingDay} " +
                        "(em ${CardInsights.daysUntilClosing(card)} dia(s)) • " +
                        "Vence dia ${card.dueDay} " +
                        "(em ${CardInsights.daysUntilDue(card)} dia(s))",
                    style = MaterialTheme.typography.bodySmall,
                    color = AtlasTextTertiary
                )
                CardInsights.alerts(card).forEach { alert ->
                    Text(
                        "⚠ $alert",
                        color = AtlasOrange,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (card.currentInvoice > 0) {
                    Button(
                        onClick = onPay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AtlasGreen, contentColor = AtlasBlack
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Registrar pagamento da fatura") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardDialog(
    existing: CreditCardEntity?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double, Double, Double, Int, Int, Int) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var digits by remember { mutableStateOf(existing?.lastFourDigits ?: "") }
    var limit by remember { mutableStateOf(plain(existing?.limitAmount)) }
    var spent by remember { mutableStateOf(plain(existing?.currentInvoice)) }
    var future by remember {
        mutableStateOf(plain(existing?.futureInstallmentsTotal))
    }
    var futureCount by remember {
        mutableStateOf(existing?.futureInstallmentsCount?.takeIf { it > 0 }
            ?.toString() ?: "")
    }
    var closing by remember { mutableStateOf((existing?.closingDay ?: 3).toString()) }
    var due by remember { mutableStateOf((existing?.dueDay ?: 10).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasCard,
        title = {
            Text(
                if (existing == null) "Novo cartão" else "Editar cartão",
                color = AtlasTextPrimary
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Informa a situação real de hoje — inclusive se o " +
                        "cartão já está todo gasto. O Atlas usa isso no " +
                        "limite livre, nos alertas e na análise de compra.",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Nome do cartão") }, singleLine = true,
                    colors = fieldColors()
                )
                OutlinedTextField(
                    value = digits,
                    onValueChange = {
                        if (it.length <= 4) digits = it.filter { c -> c.isDigit() }
                    },
                    label = { Text("Últimos 4 dígitos (opcional)") },
                    singleLine = true, colors = fieldColors()
                )
                MoneyDialogField("Limite total (R$)", limit) { limit = it }
                MoneyDialogField("Quanto já está gasto (fatura atual)", spent) {
                    spent = it
                }
                MoneyDialogField("Parcelas futuras já comprometidas (total)", future) {
                    future = it
                }
                OutlinedTextField(
                    value = futureCount,
                    onValueChange = {
                        futureCount = it.filter { c -> c.isDigit() }.take(2)
                    },
                    label = { Text("Em quantas parcelas") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, colors = fieldColors()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = closing,
                        onValueChange = { closing = it.filter { c -> c.isDigit() } },
                        label = { Text("Dia fechamento") },
                        modifier = Modifier.weight(1f), singleLine = true,
                        colors = fieldColors()
                    )
                    OutlinedTextField(
                        value = due,
                        onValueChange = { due = it.filter { c -> c.isDigit() } },
                        label = { Text("Dia vencimento") },
                        modifier = Modifier.weight(1f), singleLine = true,
                        colors = fieldColors()
                    )
                }
                val limitValue = Money.parseBrl(limit) ?: 0.0
                val committed = (Money.parseBrl(spent) ?: 0.0) +
                    (Money.parseBrl(future) ?: 0.0)
                if (limitValue > 0) {
                    Text(
                        "Livre de verdade: " +
                            Money.formatBrl(limitValue - committed),
                        color = AtlasGreen, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val lim = Money.parseBrl(limit)
                    val c = closing.toIntOrNull()
                    val d = due.toIntOrNull()
                    if (name.isNotBlank() && lim != null && lim > 0 &&
                        c != null && d != null
                    ) {
                        onConfirm(
                            name, digits, lim,
                            Money.parseBrl(spent) ?: 0.0,
                            Money.parseBrl(future) ?: 0.0,
                            futureCount.toIntOrNull() ?: 0,
                            c.coerceIn(1, 31), d.coerceIn(1, 31)
                        )
                    }
                },
                colors = ButtonDefaults.textButtonColors(contentColor = AtlasGreen)
            ) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = AtlasTextSecondary
                )
            ) { Text("Cancelar") }
        }
    )
}

@Composable
private fun PayInvoiceDialog(
    card: CreditCardEntity,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amount by remember { mutableStateOf(plain(card.currentInvoice)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasCard,
        title = { Text("Pagar fatura", color = AtlasTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Fatura atual: ${Money.formatBrl(card.currentInvoice)}. " +
                        "Ao registrar, o limite libera na hora.",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                MoneyDialogField("Valor pago (R$)", amount) { amount = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    Money.parseBrl(amount)?.takeIf { it > 0 }?.let(onConfirm)
                },
                colors = ButtonDefaults.textButtonColors(contentColor = AtlasGreen)
            ) { Text("Registrar pagamento") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = AtlasTextSecondary
                )
            ) { Text("Cancelar") }
        }
    )
}

@Composable
private fun MoneyDialogField(
    label: String,
    value: String,
    onValue: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            onValue(raw.filter { it.isDigit() || it == ',' || it == '.' })
        },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        colors = fieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun plain(value: Double?): String =
    if (value == null || value <= 0) {
        ""
    } else if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        "%.2f".format(value).replace('.', ',')
    }

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AtlasGreen, unfocusedBorderColor = AtlasTextTertiary,
    focusedLabelColor = AtlasGreen, unfocusedLabelColor = AtlasTextSecondary,
    focusedTextColor = AtlasTextPrimary, unfocusedTextColor = AtlasTextPrimary,
    cursorColor = AtlasGreen
)
