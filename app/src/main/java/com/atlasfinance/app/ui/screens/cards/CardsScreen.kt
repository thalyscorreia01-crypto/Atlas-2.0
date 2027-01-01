package com.atlasfinance.app.ui.screens.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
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
import com.atlasfinance.app.util.Money
import java.text.NumberFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardsScreen(viewModel: CardsViewModel = viewModel()) {
    val cards by viewModel.cards.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cartões", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AtlasBlack, titleContentColor = AtlasTextPrimary)
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = AtlasGreen, contentColor = AtlasBlack) {
                Icon(Icons.Default.Add, "Adicionar cartão")
            }
        },
        containerColor = AtlasBlack
    ) { padding ->
        if (cards.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.CreditCard, null, tint = AtlasTextTertiary, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Nenhum cartão cadastrado", color = AtlasTextSecondary)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(cards) { card ->
                    CreditCardItem(card, currency, onDelete = { viewModel.deleteCard(card) })
                }
            }
        }
    }

    if (showAdd) {
        AddCardDialog(
            onDismiss = { showAdd = false },
            onConfirm = { name, digits, limit, closing, due ->
                viewModel.addCard(name, digits, limit, closing, due)
                showAdd = false
            }
        )
    }
}

@Composable
private fun CreditCardItem(card: CreditCardEntity, currency: NumberFormat, onDelete: () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(Color(0xFF0B2A4A), Color(0xFF3D2A6B), Color(0xFF063B2E))),
                    RoundedCornerShape(18.dp)
                )
                .padding(20.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(card.name, style = MaterialTheme.typography.titleLarge, color = AtlasTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, null, tint = AtlasTextTertiary)
                    }
                }
                Text("•••• ${card.lastFourDigits}", color = AtlasTextSecondary)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Fatura atual", style = MaterialTheme.typography.bodySmall, color = AtlasTextSecondary)
                        Text(currency.format(card.currentInvoice), color = AtlasOrange, fontWeight = FontWeight.SemiBold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Limite disponível", style = MaterialTheme.typography.bodySmall, color = AtlasTextSecondary)
                        Text(currency.format(card.availableLimit), color = AtlasGreen, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Fecha dia ${card.closingDay} • Vence dia ${card.dueDay}", style = MaterialTheme.typography.bodySmall, color = AtlasTextTertiary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCardDialog(onDismiss: () -> Unit, onConfirm: (String, String, Double, Int, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var digits by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }
    var closing by remember { mutableStateOf("10") }
    var due by remember { mutableStateOf("17") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtlasCard,
        title = { Text("Novo cartão", color = AtlasTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome do cartão") }, singleLine = true, colors = fieldColors())
                OutlinedTextField(value = digits, onValueChange = { if (it.length <= 4) digits = it.filter { c -> c.isDigit() } }, label = { Text("Últimos 4 dígitos") }, singleLine = true, colors = fieldColors())
                OutlinedTextField(value = limit, onValueChange = { limit = it.filter { c -> c.isDigit() || c == ',' || c == '.' } }, label = { Text("Limite (R$)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, colors = fieldColors())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = closing, onValueChange = { closing = it.filter { c -> c.isDigit() } }, label = { Text("Dia fechamento") }, modifier = Modifier.weight(1f), singleLine = true, colors = fieldColors())
                    OutlinedTextField(value = due, onValueChange = { due = it.filter { c -> c.isDigit() } }, label = { Text("Dia vencimento") }, modifier = Modifier.weight(1f), singleLine = true, colors = fieldColors())
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val lim = Money.parseBrl(limit)
                val c = closing.toIntOrNull()
                val d = due.toIntOrNull()
                if (name.isNotBlank() && digits.length == 4 && lim != null && lim > 0 && c != null && d != null) {
                    onConfirm(name, digits, lim, c, d)
                }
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
