package com.atlasfinance.app.ui.screens.reports

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.ui.theme.*
import java.text.NumberFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    onBack: () -> Unit,
    viewModel: ReportsViewModel = viewModel()
) {
    val income by viewModel.income.collectAsState()
    val expense by viewModel.expense.collectAsState()
    val byCategory by viewModel.expenseByCategory.collectAsState()
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }
    val balance = income - expense
    val savingsRate = if (income > 0) ((income - expense) / income * 100) else 0.0

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Relatórios", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = AtlasTextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AtlasBlack, titleContentColor = AtlasTextPrimary)
            )
        },
        containerColor = AtlasBlack
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StatCard("Saldo líquido", currency.format(balance), if (balance >= 0) AtlasGreen else AtlasRed)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("Receitas", currency.format(income), AtlasGreen, Modifier.weight(1f))
                    StatCard("Despesas", currency.format(expense), AtlasRed, Modifier.weight(1f))
                }
            }
            item {
                StatCard("Taxa de poupança", "%.1f%%".format(savingsRate), AtlasBlue)
            }
            item {
                Text("Despesas por categoria", style = MaterialTheme.typography.titleMedium, color = AtlasTextPrimary, fontWeight = FontWeight.SemiBold)
            }
            if (byCategory.isEmpty()) {
                item {
                    Text("Nenhuma despesa registrada ainda.", color = AtlasTextSecondary)
                }
            } else {
                byCategory.forEach { (cat, amount) ->
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AtlasCard),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(cat, color = AtlasTextPrimary)
                                Text(currency.format(amount), color = AtlasRed, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, color = AtlasTextSecondary)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
        }
    }
}
