package com.atlasfinance.app.ui.screens.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.atlasfinance.app.data.local.entity.CategoryBudgetEntity
import com.atlasfinance.app.data.local.entity.DebtEntity
import com.atlasfinance.app.data.local.entity.GoalEntity
import com.atlasfinance.app.data.local.entity.TransactionEntity
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.FinanceInsights
import com.atlasfinance.app.util.Money
import com.atlasfinance.app.util.MoneyCoach

/** Cartões do "coach" financeiro na aba Ferramentas (1.3.0). */

@Composable
private fun CoachCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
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
            Row {
                Icon(icon, null, tint = AtlasGreen, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun CoachMoneyField(label: String, onValue: (Double) -> Unit) {
    var text by remember { mutableStateOf("") }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            onValue(Money.parseBrl(it) ?: 0.0)
        },
        label = { Text(label) },
        prefix = { Text("R$ ") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun LeakDetectorCard(transactions: List<TransactionEntity>) {
    val leaks = remember(transactions) { MoneyCoach.detectLeaks(transactions) }
    CoachCard(
        Icons.Filled.WaterDrop,
        "Detector de vazamento",
        "Gastos pequenos e frequentes que mais somam no mês"
    ) {
        if (leaks.isEmpty()) {
            Text(
                "Nenhum vazamento detectado ainda. Conforme você lança " +
                    "o dia a dia, eu aponto os gastinhos que somam.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            leaks.forEach { leak ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "${leak.label}: ${Money.formatBrl(leak.monthlyTotal)}/mês",
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Cerca de ${leak.timesPerMonth.toInt()}x por mês, " +
                            "${Money.formatBrl(leak.averageAmount)} cada vez. " +
                            "Cortando metade, libera " +
                            "${Money.formatBrl(leak.savingIfHalved)}/mês " +
                            "(${Money.formatBrl(leak.savingIfHalved * 12)}/ano).",
                        color = AtlasTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
fun DebtPlanCard(debts: List<DebtEntity>) {
    var budget by remember { mutableDoubleStateOf(0.0) }
    val open = debts.filter { it.remainingAmount > 0 }
    CoachCard(
        Icons.Filled.TrendingDown,
        "Plano para sair das dívidas",
        "Ordem de pagamento que economiza mais juros (avalanche)"
    ) {
        if (open.isEmpty()) {
            Text(
                "Nenhuma dívida cadastrada. Se tiver alguma, cadastra " +
                    "em Planejamento que eu monto a ordem de pagamento.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text(
                "Você deve ${Money.formatBrl(open.sumOf { it.remainingAmount })} " +
                    "em ${open.size} dívida(s). Quanto consegue pagar " +
                    "por mês no total?",
                color = AtlasTextPrimary,
                style = MaterialTheme.typography.bodyMedium
            )
            CoachMoneyField("Valor mensal para dívidas") { budget = it }
            val plan = remember(open, budget) {
                MoneyCoach.debtAvalanchePlan(open, budget)
            }
            if (budget > 0 && plan != null) {
                Text(
                    "Pague nesta ordem: " +
                        plan.order.joinToString(" → ") { it.name },
                    color = AtlasCyan,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    when {
                        plan.monthsToFree != null ->
                            "Livre das dívidas em cerca de " +
                                "${plan.monthsToFree} meses, pagando " +
                                "${Money.formatBrl(plan.totalInterest)} de juros" +
                                if (plan.savedVsSmallestFirst > 0) {
                                    " — ${Money.formatBrl(plan.savedVsSmallestFirst)} " +
                                        "a menos do que pagando a menor primeiro."
                                } else {
                                    "."
                                }
                        else ->
                            "Com esse valor mensal a dívida não quita " +
                                "(os juros comem o pagamento). Tenta um " +
                                "valor maior ou negocia a dívida mais cara."
                    },
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
fun MonthCheckInCard(
    transactions: List<TransactionEntity>,
    onOpenInterview: () -> Unit,
    onOpenSpreadsheet: () -> Unit
) {
    val checkIn = remember(transactions) { MoneyCoach.monthCheckIn(transactions) }
    CoachCard(
        Icons.Filled.EventRepeat,
        "Check-in do mês",
        "Como foi o mês passado e o que reajustar"
    ) {
        if (checkIn.previousIncome <= 0 && checkIn.previousExpense <= 0) {
            Text(
                "Ainda não tenho um mês anterior completo para mostrar. " +
                    "No começo do próximo mês, o check-in aparece aqui.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text(
                "Mês passado: entrou ${Money.formatBrl(checkIn.previousIncome)}, " +
                    "saiu ${Money.formatBrl(checkIn.previousExpense)} " +
                    "(${if (checkIn.previousLeftover >= 0) "sobrou" else "faltou"} " +
                    "${Money.formatBrl(kotlin.math.abs(checkIn.previousLeftover))})." +
                    if (checkIn.topCategory != null) {
                        " Maior gasto: ${checkIn.topCategory} " +
                            "(${Money.formatBrl(checkIn.topCategoryAmount)})."
                    } else {
                        ""
                    },
                color = AtlasTextPrimary,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Mudou alguma coisa? Renda, contas ou meta diferentes " +
                    "pedem reajuste para o plano continuar certo.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onOpenInterview) {
                    Text("Refazer entrevista")
                }
                OutlinedButton(onClick = onOpenSpreadsheet) {
                    Text("Ajustar planilha")
                }
            }
        }
    }
}

@Composable
fun ExtraIncomeCard(
    goals: List<GoalEntity>,
    debts: List<DebtEntity>,
    monthlyLeftover: Double
) {
    var amount by remember { mutableDoubleStateOf(0.0) }
    val goal = goals.firstOrNull { !it.isCompleted && it.targetAmount > it.currentAmount }
    val hasDebt = debts.any { it.remainingAmount > 0 }
    CoachCard(
        Icons.Filled.Savings,
        "Sobrou dinheiro?",
        "Divisão sugerida para uma receita extra"
    ) {
        CoachMoneyField("Quanto entrou a mais?") { amount = it }
        if (amount > 0) {
            val split = MoneyCoach.splitExtraIncome(
                amount, hasGoal = goal != null, hasDebt = hasDebt
            )
            if (split.goal > 0) {
                Text(
                    "• ${Money.formatBrl(split.goal)} para " +
                        (goal?.title ?: "sua meta"),
                    color = AtlasTextPrimary
                )
            }
            if (split.debt > 0) {
                Text(
                    "• ${Money.formatBrl(split.debt)} para quitar dívida",
                    color = AtlasTextPrimary
                )
            }
            Text(
                "• ${Money.formatBrl(split.free)} livre, sem culpa",
                color = AtlasTextPrimary
            )
            if (goal != null) {
                val (without, with) = MoneyCoach.extraIncomeEffect(
                    goal, monthlyLeftover, amount
                )
                if (without != null && with != null && with < without) {
                    Text(
                        "Guardando esse extra todo mês, \"${goal.title}\" " +
                            "chega em $with meses em vez de $without.",
                        color = AtlasCyan,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
fun BudgetProjectionCard(
    budgets: List<CategoryBudgetEntity>,
    transactions: List<TransactionEntity>
) {
    val projections = remember(budgets, transactions) {
        MoneyCoach.budgetProjections(budgets, transactions)
            .filter { it.runsOutDay != null }
    }
    if (projections.isEmpty()) return
    CoachCard(
        Icons.Filled.WarningAmber,
        "Orçamento acabando",
        "Projeção no ritmo de gasto atual"
    ) {
        projections.forEach { projection ->
            Text(
                "• ${projection.category}: já foram " +
                    "${Money.formatBrl(projection.spent)} de " +
                    "${Money.formatBrl(projection.limit)} — nesse ritmo " +
                    "acaba dia ${projection.runsOutDay}.",
                color = AtlasTextPrimary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun BlueStreakCard(
    transactions: List<TransactionEntity>,
    balance: Double
) {
    val allowance = remember(transactions, balance) {
        FinanceInsights.dailyAllowance(transactions, balance)
    }
    val streak = remember(transactions, allowance) {
        MoneyCoach.blueStreak(transactions, allowance)
    }
    CoachCard(
        Icons.Filled.LocalFireDepartment,
        "Dias no azul",
        "Sequência dentro do teto diário"
    ) {
        Text(
            if (allowance <= 0) {
                "Quando houver sobra no mês, conto sua sequência de " +
                    "dias dentro do teto aqui."
            } else {
                "${streak.current} dia(s) seguidos dentro do teto de " +
                    "${Money.formatBrl(allowance)}/dia. " +
                    "Recorde: ${streak.record} dia(s)."
            },
            color = AtlasTextPrimary,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun FutureLetterCard(
    transactions: List<TransactionEntity>,
    goals: List<GoalEntity>,
    debts: List<DebtEntity>
) {
    var show by remember { mutableStateOf(false) }
    val letter = remember(transactions, goals, debts) {
        val income = FinanceInsights.monthIncome(transactions)
        val expense = FinanceInsights.monthExpense(transactions)
        MoneyCoach.futureLetter(
            monthlyLeftover = income - expense,
            goal = goals.firstOrNull { !it.isCompleted },
            debtTotal = debts.sumOf { it.remainingAmount }
        )
    }
    CoachCard(
        Icons.Filled.MailOutline,
        "Carta do eu do futuro",
        "Você daqui a um ano, no ritmo atual vs. seguindo o plano"
    ) {
        if (!show) {
            OutlinedButton(onClick = { show = true }) {
                Text("Ler a carta")
            }
        } else {
            Text(
                letter,
                color = AtlasTextPrimary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
