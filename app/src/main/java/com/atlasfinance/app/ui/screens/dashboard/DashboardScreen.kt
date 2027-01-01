package com.atlasfinance.app.ui.screens.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.util.Money
import java.text.NumberFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateToReports: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToTools: () -> Unit = {},
    viewModel: DashboardViewModel = viewModel()
) {
    val balance by viewModel.balance.collectAsState()
    val income by viewModel.income.collectAsState()
    val expense by viewModel.expense.collectAsState()
    val recentTransactions by viewModel.recentTransactions.collectAsState()
    val budgets by viewModel.budgets.collectAsState()
    val currency = remember { NumberFormat.getCurrencyInstance(Locale("pt", "BR")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "ATLAS FINANCE",
                            style = MaterialTheme.typography.titleMedium,
                            color = AtlasGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Seu assistente financeiro inteligente",
                            style = MaterialTheme.typography.bodySmall,
                            color = AtlasTextSecondary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToReports) {
                        Icon(Icons.Default.BarChart, contentDescription = "Relatórios", tint = AtlasTextSecondary)
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Configurações", tint = AtlasTextSecondary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AtlasBlack)
            )
        },
        containerColor = AtlasBlack
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                // Balance Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                        Color(0xFF0B2A4A),
                                        Color(0xFF2A1454)
                                    )
                                ),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .padding(24.dp)
                    ) {
                        Column {
                            Text(
                                "Saldo atual",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AtlasTextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                currency.format(balance),
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                                color = if (balance >= 0) AtlasGreen else AtlasRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Receitas",
                        value = currency.format(income),
                        color = AtlasGreen,
                        icon = Icons.Default.ArrowDownward
                    )
                    SummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Despesas",
                        value = currency.format(expense),
                        color = AtlasRed,
                        icon = Icons.Default.ArrowUpward
                    )
                }
            }


            item {
                val daily = FinanceInsights.dailyAllowance(recentTransactions, balance)
                val forecast = FinanceInsights.monthForecast(recentTransactions, balance)
                val unusual = FinanceInsights.unusualSpending(recentTransactions)
                val monthExpenses = FinanceInsights.monthTransactions(recentTransactions)
                    .filter { it.type == "EXPENSE" }
                    .groupBy { it.category }
                    .mapValues { (_, txs) -> txs.sumOf { it.amount } }
                val overBudget = budgets.filter { budget ->
                    (monthExpenses[budget.category] ?: 0.0) >= budget.monthlyLimit &&
                        budget.monthlyLimit > 0
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AtlasCard)
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Today, null, tint = AtlasGreen, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Hoje você pode gastar até ${Money.formatBrl(daily)}",
                                color = if (daily >= 0) AtlasGreen else AtlasRed,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            "Previsão do mês: gasto de ${Money.formatBrl(forecast.projectedExpense)} " +
                                "e saldo de ${Money.formatBrl(forecast.projectedBalance)} " +
                                "no ritmo atual (${Money.formatBrl(forecast.dailyPace)}/dia).",
                            color = AtlasTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (forecast.willBeNegative) {
                            Text(
                                "⚠ No ritmo atual, o mês fecha apertado/no vermelho.",
                                color = AtlasOrange,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        unusual.forEach { item ->
                            Text(
                                "⚠ Gasto incomum em ${item.category}: " +
                                    "${Money.formatBrl(item.currentMonth)} este mês " +
                                    "(${"%.1f".format(item.ratio)}x sua média).",
                                color = AtlasOrange,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        overBudget.forEach { budget ->
                            Text(
                                "⚠ Orçamento de ${budget.category} estourado: " +
                                    "${Money.formatBrl(monthExpenses[budget.category] ?: 0.0)} " +
                                    "de ${Money.formatBrl(budget.monthlyLimit)}.",
                                color = AtlasRed,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = onNavigateToTools) {
                            Text(
                                "Relatório semanal, orçamentos e ferramentas →",
                                color = AtlasCyan
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    "Movimentações recentes",
                    style = MaterialTheme.typography.titleMedium,
                    color = AtlasTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (recentTransactions.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = AtlasCard),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = AtlasTextTertiary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "Nenhuma movimentação ainda",
                                color = AtlasTextSecondary
                            )
                            Text(
                                "Adicione receitas ou despesas na aba Movimentações",
                                style = MaterialTheme.typography.bodySmall,
                                color = AtlasTextTertiary
                            )
                        }
                    }
                }
            } else {
                items(recentTransactions.take(8)) { tx ->
                    TransactionItem(
                        description = tx.description,
                        category = tx.category,
                        amount = tx.amount,
                        isIncome = tx.type == "INCOME",
                        currency = currency
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SummaryCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.bodySmall, color = AtlasTextSecondary)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                color = color,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun TransactionItem(
    description: String,
    category: String,
    amount: Double,
    isIncome: Boolean,
    currency: NumberFormat
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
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
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isIncome) AtlasGreen.copy(0.15f) else AtlasRed.copy(0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    contentDescription = null,
                    tint = if (isIncome) AtlasGreen else AtlasRed,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(description, style = MaterialTheme.typography.bodyMedium, color = AtlasTextPrimary, maxLines = 1)
                Text(category, style = MaterialTheme.typography.bodySmall, color = AtlasTextSecondary)
            }
            Text(
                (if (isIncome) "+" else "-") + currency.format(amount),
                style = MaterialTheme.typography.titleMedium,
                color = if (isIncome) AtlasGreen else AtlasRed,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
