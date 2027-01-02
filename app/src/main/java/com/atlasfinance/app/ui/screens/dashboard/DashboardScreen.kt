package com.atlasfinance.app.ui.screens.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.atlasfinance.app.util.Automation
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
    onNavigateToTransactions: () -> Unit = {},
    onNavigateToCards: () -> Unit = {},
    onNavigateToPlanning: () -> Unit = {},
    onNavigateToInterview: () -> Unit = {},
    onNavigateToAi: () -> Unit = {},
    onNavigateToObserve: () -> Unit = {},
    viewModel: DashboardViewModel = viewModel()
) {
    val balance by viewModel.balance.collectAsState()
    val income by viewModel.income.collectAsState()
    val expense by viewModel.expense.collectAsState()
    val recentTransactions by viewModel.recentTransactions.collectAsState()
    val budgets by viewModel.budgets.collectAsState()
    val goals by viewModel.goals.collectAsState()
    val monthCloseText by viewModel.monthCloseText.collectAsState()
    val simpleMode by viewModel.simpleMode.collectAsState()
    val bills by viewModel.bills.collectAsState()
    val cards by viewModel.cards.collectAsState()
    val initialBalance by viewModel.initialBalance.collectAsState()
    val aiConfigured by viewModel.aiConfigured.collectAsState()
    val needsComplement by viewModel.needsInterviewComplement.collectAsState()
    val enabledAgents by viewModel.enabledAgents.collectAsState()
    val dismissedAgents by viewModel.dismissedAgents.collectAsState()
    val balanceAnchorLabel by viewModel.balanceAnchorLabel.collectAsState()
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
        if (simpleMode) {
            SimpleHome(
                modifier = Modifier.padding(padding),
                balance = balance,
                initialBalance = initialBalance,
                transactions = recentTransactions,
                bills = bills,
                cards = cards,
                budgets = budgets,
                goals = goals,
                onQuickLaunch = onNavigateToTransactions,
                onMarkReceived = { viewModel.markIncomeReceived(it) },
                onOpenCards = onNavigateToCards,
                onOpenPlanning = onNavigateToPlanning,
                aiConfigured = aiConfigured,
                needsComplement = needsComplement,
                onOpenSettings = onNavigateToSettings,
                onOpenInterview = onNavigateToInterview,
                onOpenAi = onNavigateToAi,
                onOpenObserve = onNavigateToObserve,
                enabledAgents = enabledAgents,
                dismissedAgents = dismissedAgents,
                onDismissAgent = { viewModel.dismissAgent(it) },
                balanceAnchorLabel = balanceAnchorLabel,
                onOpenTransactions = onNavigateToTransactions,
                onQuickCash = { label, amount, income ->
                    viewModel.quickCash(label, amount, income)
                }
            )
            return@Scaffold
        }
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
                        title = "Receitas (total)",
                        value = currency.format(income),
                        color = AtlasGreen,
                        icon = Icons.Default.ArrowDownward
                    )
                    SummaryCard(
                        modifier = Modifier.weight(1f),
                        title = "Despesas (total)",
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
                                if (daily >= 0) {
                                    "Hoje você pode gastar até ${Money.formatBrl(daily)}"
                                } else {
                                    "Saldo negativo: segure os gastos hoje"
                                },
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

            // Fila de revisão rápida: lançamentos automáticos esperando
            // um toque de confirmação (ou exclusão).
            val pendingReview = recentTransactions.filter { !it.reviewed }
            if (pendingReview.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasCard)
                    ) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Bolt, null, tint = AtlasOrange, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Para confirmar (${pendingReview.size})",
                                    color = AtlasTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                "O Atlas lançou sozinho. Confirme com um toque ou exclua se estiver errado.",
                                color = AtlasTextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            pendingReview.take(5).forEach { tx ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            tx.description.removePrefix("[Auto] "),
                                            color = AtlasTextPrimary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1
                                        )
                                        Text(
                                            "${tx.category} • " +
                                                (if (tx.type == "INCOME") "+" else "-") +
                                                currency.format(tx.amount),
                                            color = if (tx.type == "INCOME") AtlasGreen else AtlasRed,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    IconButton(onClick = { viewModel.confirmTransaction(tx) }) {
                                        Icon(Icons.Default.CheckCircle, "Confirmar", tint = AtlasGreen)
                                    }
                                    IconButton(onClick = { viewModel.deleteTransaction(tx) }) {
                                        Icon(Icons.Default.Delete, "Excluir", tint = AtlasTextTertiary)
                                    }
                                }
                            }
                            if (pendingReview.size > 5) {
                                Text(
                                    "E mais ${pendingReview.size - 5} na aba Movimentações.",
                                    color = AtlasTextTertiary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // Atalhos de um toque: despesas que ele repete sempre.
            val shortcuts = Automation.quickShortcuts(recentTransactions)
            if (shortcuts.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Lançamento rápido",
                            style = MaterialTheme.typography.titleMedium,
                            color = AtlasTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            shortcuts.forEach { shortcut ->
                                AssistChip(
                                    onClick = { viewModel.quickLaunch(shortcut) },
                                    label = {
                                        Text(
                                            "${shortcut.description} • " +
                                                Money.formatBrl(shortcut.amount),
                                            maxLines = 1
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Add, null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = AtlasCard,
                                        labelColor = AtlasTextPrimary,
                                        leadingIconContentColor = AtlasGreen
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Aporte de meta sugerido quando entrou receita no mês.
            val goalSuggestion = Automation.suggestGoalContribution(goals, recentTransactions)
            if (goalSuggestion != null) {
                item {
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
                                Icon(Icons.Default.Flag, null, tint = AtlasCyan, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Que tal guardar ${Money.formatBrl(goalSuggestion.suggestedAmount)} " +
                                        "para \"${goalSuggestion.goal.title}\"?",
                                    color = AtlasTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Text(
                                "É 15% da receita deste mês. Um toque e o aporte entra na meta.",
                                color = AtlasTextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = { viewModel.contributeToGoal(goalSuggestion) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AtlasGreen,
                                    contentColor = AtlasBlack
                                )
                            ) { Text("Guardar agora") }
                        }
                    }
                }
            }

            // Fechamento automático do mês anterior.
            if (monthCloseText.isNotBlank()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = AtlasCard)
                    ) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarMonth, null, tint = AtlasCyan, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Fechamento do mês passado",
                                    color = AtlasTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                monthCloseText,
                                color = AtlasTextSecondary,
                                style = MaterialTheme.typography.bodySmall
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

/**
 * Tela inicial simples: só 3 destaques — quanto pode gastar hoje,
 * como está o mês (barra) e lançamento rápido — mais saldo estimado,
 * o que ainda falta entrar e UM aviso por vez (dispensável).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleHome(
    modifier: Modifier = Modifier,
    balance: Double,
    initialBalance: Double,
    transactions: List<com.atlasfinance.app.data.local.entity.TransactionEntity>,
    bills: List<com.atlasfinance.app.data.local.entity.BillEntity>,
    cards: List<com.atlasfinance.app.data.local.entity.CreditCardEntity>,
    budgets: List<com.atlasfinance.app.data.local.entity.CategoryBudgetEntity>,
    goals: List<com.atlasfinance.app.data.local.entity.GoalEntity>,
    onQuickLaunch: () -> Unit,
    onMarkReceived: (com.atlasfinance.app.data.local.entity.BillEntity) -> Unit,
    onOpenCards: () -> Unit,
    onOpenPlanning: () -> Unit,
    aiConfigured: Boolean = false,
    needsComplement: Boolean = false,
    onOpenSettings: () -> Unit = {},
    onOpenInterview: () -> Unit = {},
    onOpenAi: () -> Unit = {},
    onOpenObserve: () -> Unit = {},
    enabledAgents: Set<String> = emptySet(),
    dismissedAgents: Set<String> = emptySet(),
    onDismissAgent: (String) -> Unit = {},
    balanceAnchorLabel: String = "",
    onOpenTransactions: () -> Unit = {},
    onQuickCash: (String, Double, Boolean) -> Unit = { _, _, _ -> }
) {
    val now = System.currentTimeMillis()
    val monthKey = Automation.monthKey(now)
    val estimated = balance
    val pendingIncomes = bills.filter {
        it.kind == "INCOME" && it.lastLaunchedMonth != monthKey
    }
    val isVoucher = { name: String ->
        name.contains("vale", ignoreCase = true)
    }
    val pendingGeneral = pendingIncomes.filter { !isVoucher(it.name) }
    val pendingVoucher = pendingIncomes.filter { isVoucher(it.name) }
    val pendingTotal = pendingGeneral.sumOf { it.amount }
    val daysLeft = maxOf(
        1,
        FinanceInsights.daysInMonth(now) - FinanceInsights.dayOfMonth(now) + 1
    )
    // Teto de hoje: o que já tem + o que ainda entra, dividido pelos
    // dias que faltam. Quando a renda cair e for marcada recebida,
    // ela sai do "a receber" e entra no saldo — sem contar duas vezes.
    // O que já está comprometido para sair até o fim do mês
    // (fatura, boletos, assinaturas) sai da conta do teto: gastar
    // hoje não pode comer o dinheiro da fatura de amanhã.
    val futureItems = com.atlasfinance.app.util.FutureOutlook.items(
        bills, cards, transactions, now
    )
    val committedThisMonth = futureItems.filter {
        it.date < com.atlasfinance.app.util.FinanceInsights
            .addMonths(
                com.atlasfinance.app.util.FinanceInsights
                    .startOfMonth(now), 1
            )
    }.sumOf { it.amount }
    val dailyCap = (estimated + pendingTotal - committedThisMonth) /
        daysLeft
    val monthIncome = FinanceInsights.monthIncome(transactions)
    val monthExpense = FinanceInsights.monthExpense(transactions)
    val monthRatio = if (monthIncome > 0) {
        (monthExpense / monthIncome).toFloat()
    } else {
        0f
    }
    val monthLabel = when {
        monthIncome <= 0 -> "Sem receita lançada este mês"
        monthRatio < 0.7f -> "Mês no azul"
        monthRatio <= 1f -> "Mês apertado"
        else -> "Mês no vermelho"
    }
    val monthColor = when {
        monthRatio < 0.7f -> AtlasGreen
        monthRatio <= 1f -> AtlasOrange
        else -> AtlasRed
    }

    // Um aviso por vez, dispensável.
    val insights = buildList {
        cards.forEach { card ->
            com.atlasfinance.app.util.CardInsights.alerts(card).firstOrNull()
                ?.let { add(it) }
        }
        val monthExpenses = FinanceInsights.monthTransactions(transactions)
            .filter { it.type == "EXPENSE" }
            .groupBy { it.category }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } }
        budgets.firstOrNull {
            it.monthlyLimit > 0 &&
                (monthExpenses[it.category] ?: 0.0) >= it.monthlyLimit * 0.9
        }?.let {
            add(
                "Orçamento de ${it.category} quase no fim: " +
                    "${Money.formatBrl(monthExpenses[it.category] ?: 0.0)} " +
                    "de ${Money.formatBrl(it.monthlyLimit)}."
            )
        }
        goals.firstOrNull {
            !it.isCompleted && it.targetAmount > 0 &&
                it.currentAmount >= it.targetAmount * 0.8
        }?.let {
            add("Você está perto da meta \"${it.title}\"!")
        }
    }
    var dismissed by remember { mutableStateOf<Set<String>>(emptySet()) }
    val insight = insights.firstOrNull { it !in dismissed }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = AtlasCardElevated
            )
        ) {
            Column(
                Modifier
                    .background(
                        Brush.linearGradient(
                            listOf(
                                AtlasCardElevated,
                                AtlasCard,
                                AtlasBlack
                            )
                        )
                    )
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "ATLAS FINANCE",
                    color = AtlasCyan,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Você pode gastar hoje",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    Money.formatBrl(maxOf(0.0, dailyCap)),
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp),
                    color = if (dailyCap >= 0) AtlasGreen else AtlasRed,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Saldo estimado agora: ${Money.formatBrl(estimated)}",
                    color = AtlasTextPrimary
                )
                if (balanceAnchorLabel.isNotBlank()) {
                    Text(
                        balanceAnchorLabel,
                        color = AtlasGreen,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (committedThisMonth > 0) {
                    Text(
                        "Já comprometido até o fim do mês: " +
                            Money.formatBrl(committedThisMonth) +
                            " (fatura, boletos e assinaturas)",
                        color = AtlasOrange,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (pendingGeneral.isNotEmpty()) {
                    Text(
                        "Ainda falta entrar: " +
                            pendingGeneral.joinToString(", ") {
                                "${it.name} ${Money.formatBrl(it.amount)} " +
                                    "(previsto dia ${it.dueDay})"
                            },
                        color = AtlasCyan,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (pendingVoucher.isNotEmpty()) {
                    Text(
                        "Vale a receber (separado): " +
                            pendingVoucher.joinToString(", ") {
                                "${it.name} ${Money.formatBrl(it.amount)} " +
                                    "dia ${it.dueDay}"
                            },
                        color = AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (pendingIncomes.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Já caiu alguma renda?",
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    pendingIncomes.forEach { bill ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${bill.name} · ${Money.formatBrl(bill.amount)}" +
                                    " · dia ${bill.dueDay}",
                                color = AtlasTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { onMarkReceived(bill) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AtlasGreen,
                                    contentColor = AtlasBlack
                                )
                            ) { Text("Recebi") }
                        }
                    }
                }
            }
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
                Text(
                    monthLabel,
                    color = monthColor,
                    fontWeight = FontWeight.Bold
                )
                val animatedRatio by androidx.compose.animation.core
                    .animateFloatAsState(
                        targetValue = monthRatio.coerceIn(0f, 1f),
                        label = "monthRatio"
                    )
                LinearProgressIndicator(
                    progress = { animatedRatio },
                    modifier = Modifier.fillMaxWidth().height(10.dp),
                    color = monthColor,
                    trackColor = AtlasBlack
                )
                Text(
                    "Entrou ${Money.formatBrl(monthIncome)} · " +
                        "saiu ${Money.formatBrl(monthExpense)} este mês",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Agentes: um aviso por vez, dispensável, sem spam.
        val agentInsights = remember(
            transactions, bills, cards, budgets, enabledAgents
        ) {
            com.atlasfinance.app.util.Agents.insights(
                transactions, bills, cards, budgets, enabledAgents, now
            )
        }
        val agentInsight = agentInsights
            .firstOrNull { it.id !in dismissedAgents }
        if (agentInsight != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = AtlasCardElevated
                )
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "👀 ${agentInsight.agentName}",
                        color = AtlasCyan,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        agentInsight.title,
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        agentInsight.body,
                        color = AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row {
                        agentInsight.actionLabel?.let { actionLabel ->
                            TextButton(
                                onClick = {
                                    if (agentInsight.agent ==
                                        com.atlasfinance.app.util
                                            .Agents.FUTURE
                                    ) {
                                        onOpenObserve()
                                    } else {
                                        onOpenTransactions()
                                    }
                                }
                            ) {
                                Text(
                                    actionLabel,
                                    color = AtlasGreen
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                onDismissAgent(agentInsight.id)
                            }
                        ) { Text("Entendi", color = AtlasTextSecondary) }
                    }
                }
            }
        } else if (insight != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        insight,
                        color = AtlasTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { dismissed = dismissed + insight }) {
                        Text("Ok", color = AtlasGreen)
                    }
                }
            }
        }


        // Brasil real: dinheiro vivo/bico/fiado com um toque,
        // meta em destaque, "vale a pena?" e coach sem culpa.
        val bicoAmount = com.atlasfinance.app.util.BrazilReal
            .typicalAmount(transactions, listOf("bico", "diaria", "freela"))
        val cashAmount = com.atlasfinance.app.util.BrazilReal
            .typicalAmount(transactions, listOf("dinheiro vivo", "especie", "venda"))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = AtlasCard)
        ) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "💵 Dinheiro na mão",
                    color = AtlasTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Entrou um bico ou dinheiro vivo? Um toque e pronto — " +
                        "o valor é o que você costuma receber. Sem banco, " +
                        "sem cartão, sem burocracia.",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onQuickCash("Bico", bicoAmount, true) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Bico ${Money.formatBrl(bicoAmount)}") }
                    Button(
                        onClick = {
                            onQuickCash("Dinheiro vivo", cashAmount, true)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Vivo ${Money.formatBrl(cashAmount)}") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onQuickCash("Fiado recebido", cashAmount, true)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Fiado recebido") }
                    OutlinedButton(
                        onClick = {
                            onQuickCash("Comprei fiado", cashAmount, false)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Comprei fiado") }
                }
            }
        }

        val mainGoal = goals.firstOrNull {
            !it.isCompleted && it.targetAmount > 0
        }
        if (mainGoal != null) {
            val forecast = FinanceInsights.goalForecast(mainGoal, now)
            val goalProgress by androidx.compose.animation.core
                .animateFloatAsState(
                    targetValue = (mainGoal.currentAmount /
                        mainGoal.targetAmount).toFloat().coerceIn(0f, 1f),
                    label = "goalProgress"
                )
            Card(
                modifier = Modifier.fillMaxWidth().clickable {
                    onOpenPlanning()
                },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = AtlasCardElevated
                )
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "🎯 ${mainGoal.title}",
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    LinearProgressIndicator(
                        progress = { goalProgress },
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                        color = AtlasGreen,
                        trackColor = AtlasBlack
                    )
                    Text(
                        "Faltam ${Money.formatBrl(forecast.remaining)}" +
                            (forecast.perWeek?.let {
                                " · próximo passo: guardar " +
                                    "${Money.formatBrl(it)} esta semana"
                            } ?: " · guarde um pouco toda semana que chega lá"),
                        color = AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        var worthAmount by remember {
            androidx.compose.runtime.mutableStateOf("")
        }
        var worthOnCard by remember {
            androidx.compose.runtime.mutableStateOf(false)
        }
        var worthVerdict by remember {
            androidx.compose.runtime.mutableStateOf<
                com.atlasfinance.app.util.BrazilReal.Verdict?>(null)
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
                Text(
                    "🤔 Vale a pena comprar?",
                    color = AtlasTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Pergunta antes de gastar: eu olho seu saldo, as " +
                        "contas que vêm aí, o limite livre real e sua meta.",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = worthAmount,
                        onValueChange = { worthAmount = it },
                        label = { Text("Preço (R$)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    FilterChip(
                        selected = worthOnCard,
                        onClick = { worthOnCard = !worthOnCard },
                        label = { Text("No cartão") }
                    )
                }
                Button(
                    onClick = {
                        worthVerdict = com.atlasfinance.app.util.BrazilReal
                            .worthIt(
                                amount = Money.parseBrl(worthAmount) ?: 0.0,
                                cashBalance = estimated,
                                committedThisMonth = committedThisMonth,
                                cardFree = cards.minOfOrNull {
                                    com.atlasfinance.app.util
                                        .CardInsights.realAvailable(it)
                                },
                                onCard = worthOnCard,
                                goalName = mainGoal?.title,
                                goalMonthlySaving = mainGoal?.let {
                                    FinanceInsights.goalForecast(it, now)
                                        .perMonth ?: 0.0
                                } ?: 0.0
                            )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Me diz aí") }
                worthVerdict?.let { verdict ->
                    Text(
                        verdict.title,
                        color = AtlasGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        verdict.reason,
                        color = AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        val habitPlan = remember(transactions) {
            com.atlasfinance.app.util.BrazilReal.habitPlan(transactions, now)
        }
        if (habitPlan != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "🌱 Um passo de cada vez",
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        habitPlan.message,
                        color = AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    LinearProgressIndicator(
                        progress = {
                            (habitPlan.thisWeek / habitPlan.weeklyTarget)
                                .toFloat().coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = AtlasCyan,
                        trackColor = AtlasBlack
                    )
                }
            }
        }

        Text(
            "🔒 " + com.atlasfinance.app.util.BrazilReal.PRIVACY_LINE,
            color = AtlasTextSecondary,
            style = MaterialTheme.typography.bodySmall
        )

        if (needsComplement) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = AtlasCardElevated
                )
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Quer que eu entenda seus gastos de verdade?",
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "São só umas perguntas novas — comida do dia " +
                            "a dia, feira e como quer atingir sua meta. " +
                            "Você pode responder falando.",
                        color = AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onOpenInterview,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AtlasGreen,
                            contentColor = AtlasBlack
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Completar meu perfil") }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = AtlasCard)
        ) {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (aiConfigured) "🤖 IA do Atlas: ligada"
                        else "🤖 IA do Atlas: desligada",
                        color = if (aiConfigured) AtlasGreen
                        else AtlasTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (aiConfigured) {
                            "Pergunte sobre seus gastos, meta e compras."
                        } else {
                            "Opcional e grátis: crie a chave em " +
                                "console.groq.com/keys e cole nas " +
                                "Configurações (só no app)."
                        },
                        color = AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                TextButton(
                    onClick = if (aiConfigured) onOpenAi else onOpenSettings
                ) {
                    Text(
                        if (aiConfigured) "Conversar" else "Ligar IA",
                        color = AtlasGreen
                    )
                }
            }
        }

        Button(
            onClick = onQuickLaunch,
            colors = ButtonDefaults.buttonColors(
                containerColor = AtlasGreen, contentColor = AtlasBlack
            ),
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text(
                "+ Lançar gasto ou receita",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onOpenCards,
                modifier = Modifier.weight(1f)
            ) { Text("Cartões") }
            OutlinedButton(
                onClick = onOpenPlanning,
                modifier = Modifier.weight(1f)
            ) { Text("Metas") }
        }
        OutlinedButton(
            onClick = onOpenObserve,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Importar extrato e ver o que vem pela frente") }
    }
}
