package com.atlasfinance.app.ui.screens.interview

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.InterviewAnswers
import com.atlasfinance.app.util.InterviewLogic
import com.atlasfinance.app.util.Money

/**
 * Entrevista inicial inteligente: conversa passo a passo antes da
 * página principal sobre renda, gastos do dia a dia, hábitos, dívidas,
 * meta e reserva — e fecha com retrato financeiro + plano de ação,
 * alimentando o app inteiro a partir das respostas.
 */
private val STEP_TITLES = listOf(
    "Vamos nos conhecer",
    "Quanto entra",
    "Gastos essenciais",
    "Comida fora de casa",
    "Hábitos do dia a dia",
    "Cartão e dívidas",
    "Sua meta",
    "Como você se sente",
    "Seu retrato e plano"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InterviewScreen(
    isFirstRun: Boolean,
    onDone: () -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: InterviewViewModel = viewModel()
) {
    val answers by viewModel.answers.collectAsState()
    val loaded by viewModel.loaded.collectAsState()
    val saving by viewModel.saving.collectAsState()
    val welcome by viewModel.welcome.collectAsState()
    var step by remember { mutableIntStateOf(0) }
    var applyBudgets by remember { mutableStateOf(true) }
    var applyGoal by remember { mutableStateOf(true) }
    val lastStep = STEP_TITLES.lastIndex

    LaunchedEffect(step) {
        if (step == lastStep) viewModel.refreshWelcome()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isFirstRun) "Entrevista inicial" else "Meu perfil financeiro",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (step > 0 || onBack != null) {
                        IconButton(onClick = {
                            if (step > 0) step-- else onBack?.invoke()
                        }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack, "Voltar",
                                tint = AtlasTextPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AtlasBlack,
                    titleContentColor = AtlasTextPrimary
                )
            )
        },
        containerColor = AtlasBlack
    ) { padding ->
        if (!loaded) {
            Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(color = AtlasGreen) }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp)
        ) {
            LinearProgressIndicator(
                progress = { (step + 1f) / STEP_TITLES.size },
                modifier = Modifier.fillMaxWidth(),
                color = AtlasGreen,
                trackColor = AtlasCard
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Passo ${step + 1} de ${STEP_TITLES.size} · ${STEP_TITLES[step]}",
                style = MaterialTheme.typography.labelMedium,
                color = AtlasTextSecondary
            )
            Spacer(Modifier.height(16.dp))

            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (step) {
                    0 -> WelcomeStep()
                    1 -> IncomeStep(answers) { viewModel.update(it) }
                    2 -> EssentialsStep(answers) { viewModel.update(it) }
                    3 -> FoodOutStep(answers) { viewModel.update(it) }
                    4 -> HabitsStep(answers) { viewModel.update(it) }
                    5 -> DebtsStep(answers) { viewModel.update(it) }
                    6 -> GoalStep(answers) { viewModel.update(it) }
                    7 -> FeelingStep(answers) { viewModel.update(it) }
                    else -> PortraitStep(
                        answers = answers,
                        welcome = welcome,
                        applyBudgets = applyBudgets,
                        onApplyBudgets = { applyBudgets = it },
                        applyGoal = applyGoal,
                        onApplyGoal = { applyGoal = it }
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isFirstRun && step < lastStep) {
                    TextButton(onClick = { viewModel.skip(onDone) }) {
                        Text("Fazer depois", color = AtlasTextSecondary)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (step > 0) {
                    OutlinedButton(onClick = { step-- }) { Text("Voltar") }
                }
                Button(
                    onClick = {
                        if (step < lastStep) {
                            step++
                        } else {
                            viewModel.finish(applyBudgets, applyGoal, onDone)
                        }
                    },
                    enabled = !saving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AtlasGreen, contentColor = AtlasBlack
                    )
                ) {
                    Text(
                        when {
                            saving -> "Salvando..."
                            step == 0 -> "Começar"
                            step == lastStep -> "Entrar no Atlas"
                            else -> "Continuar"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StepTitle(text: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AtlasTextPrimary
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = AtlasTextSecondary
        )
    }
}

@Composable
private fun WelcomeStep() {
    StepTitle(
        "Oi! Eu sou o Atlas 👋",
        "Antes de entrar, quero te conhecer um pouco para ajudar de " +
            "verdade com seu dinheiro — não só registrar gasto. São " +
            "algumas perguntas rápidas sobre quanto entra, seus gastos " +
            "do dia a dia, hábitos, dívidas e sua meta.\n\n" +
            "Sem julgamento e sem resposta certa: quanto mais honesto, " +
            "melhor o plano que eu monto para você no final. Suas " +
            "respostas ficam só neste aparelho."
    )
}

@Composable
private fun MoneyField(
    label: String,
    value: Double,
    onValue: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember(value) {
        mutableStateOf(if (value > 0) formatPlain(value) else "")
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw
            onValue(Money.parseBrl(raw) ?: 0.0)
        },
        label = { Text(label) },
        prefix = { Text("R$ ") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth()
    )
}

private fun formatPlain(value: Double): String =
    if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        "%.2f".format(value).replace('.', ',')
    }

@Composable
private fun DayField(label: String, day: Int, onDay: (Int) -> Unit) {
    var text by remember(day) { mutableStateOf(day.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw.filter { it.isDigit() }.take(2)
            text.toIntOrNull()?.let { onDay(it.coerceIn(1, 31)) }
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun IncomeStep(a: InterviewAnswers, update: (InterviewAnswers) -> Unit) {
    StepTitle(
        "Quanto entra por mês?",
        "Salário, bicos, benefícios — tudo que costuma cair. " +
            "Se varia, coloca uma média honesta."
    )
    MoneyField("Salário / renda principal", a.salary, { update(a.copy(salary = it)) })
    DayField("Dia que recebe", a.salaryDay) { update(a.copy(salaryDay = it)) }
    MoneyField(
        "Outras entradas (bicos, benefícios...)",
        a.extraIncome, { update(a.copy(extraIncome = it)) }
    )
}

@Composable
private fun EssentialsStep(a: InterviewAnswers, update: (InterviewAnswers) -> Unit) {
    StepTitle(
        "Gastos essenciais do mês",
        "O básico para viver: moradia, contas, transporte e mercado. " +
            "Valores aproximados já ajudam muito."
    )
    MoneyField("Moradia (aluguel etc.)", a.housing, { update(a.copy(housing = it)) })
    MoneyField(
        "Contas da casa (luz, água, internet, celular)",
        a.householdBills, { update(a.copy(householdBills = it)) }
    )
    MoneyField("Transporte", a.transport, { update(a.copy(transport = it)) })
    MoneyField(
        "Mercado / comida em casa", a.groceries,
        { update(a.copy(groceries = it)) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodOutStep(a: InterviewAnswers, update: (InterviewAnswers) -> Unit) {
    StepTitle(
        "Comida fora de casa",
        "Delivery, lanche, restaurante. É aqui que muita gente " +
            "descobre para onde o dinheiro está vazando."
    )
    Text(
        "Quantas vezes por semana você pede delivery?",
        color = AtlasTextPrimary, fontWeight = FontWeight.SemiBold
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(0.0, 1.0, 2.0, 3.0, 5.0, 7.0).forEach { times ->
            FilterChip(
                selected = a.deliveryTimesPerWeek == times,
                onClick = { update(a.copy(deliveryTimesPerWeek = times)) },
                label = { Text(if (times == 0.0) "Nunca" else "${times.toInt()}x") }
            )
        }
    }
    if (a.deliveryTimesPerWeek > 0) {
        MoneyField(
            "Valor típico de cada pedido", a.deliveryTicket,
            { update(a.copy(deliveryTicket = it)) }
        )
        val monthly = InterviewLogic.deliveryMonthly(a)
        Text(
            "Isso dá cerca de ${Money.formatBrl(monthly)} por mês em delivery.",
            color = AtlasCyan, style = MaterialTheme.typography.bodyMedium
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = a.reduceDelivery,
                onCheckedChange = { update(a.copy(reduceDelivery = it)) }
            )
            Text(
                "Quero reduzir o delivery",
                color = AtlasTextPrimary
            )
        }
    }
    MoneyField(
        "Lanches e restaurantes por mês (estimativa)",
        a.snacksMonthly, { update(a.copy(snacksMonthly = it)) }
    )
}

@Composable
private fun HabitsStep(a: InterviewAnswers, update: (InterviewAnswers) -> Unit) {
    StepTitle(
        "Hábitos do dia a dia",
        "Todo mundo tem os seus — aqui não tem julgamento, só " +
            "acompanhamento. Marca quanto você gasta por mês com cada " +
            "um (pode deixar zero) e, se quiser, quais quer reduzir. " +
            "Eu só mostro o impacto e o progresso."
    )
    InterviewAnswers.HABITS.forEach { (key, label) ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = AtlasCard)
        ) {
            Column(
                Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MoneyField(label, a.habitMonthly(key), { value ->
                    update(
                        when (key) {
                            "cigarro" -> a.copy(smokingMonthly = value)
                            "bebida" -> a.copy(alcoholMonthly = value)
                            "apostas" -> a.copy(bettingMonthly = value)
                            "assinaturas" -> a.copy(subscriptionsMonthly = value)
                            else -> a.copy(impulseMonthly = value)
                        }
                    )
                })
                if (a.habitMonthly(key) > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = key in a.reduceHabits,
                            onCheckedChange = { checked ->
                                update(
                                    a.copy(
                                        reduceHabits = if (checked) {
                                            a.reduceHabits + key
                                        } else {
                                            a.reduceHabits - key
                                        }
                                    )
                                )
                            }
                        )
                        Text("Quero reduzir isso", color = AtlasTextPrimary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DebtsStep(a: InterviewAnswers, update: (InterviewAnswers) -> Unit) {
    StepTitle(
        "Cartão e dívidas",
        "Sem vergonha: saber o tamanho real é o primeiro passo " +
            "para sair delas. Se não tem, é só continuar."
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(
            checked = a.hasCard,
            onCheckedChange = { update(a.copy(hasCard = it)) }
        )
        Spacer(Modifier.width(10.dp))
        Text("Tenho cartão de crédito", color = AtlasTextPrimary)
    }
    if (a.hasCard) {
        Text(
            "Seu cartão já está gasto? Quanto da fatura/limite já foi? " +
                "Informa a situação real de hoje que eu considero isso " +
                "em tudo: limite livre, previsão e alertas.",
            color = AtlasCyan,
            style = MaterialTheme.typography.bodyMedium
        )
        MoneyField(
            "Limite total do cartão", a.cardLimit,
            { update(a.copy(cardLimit = it)) }
        )
        MoneyField(
            "Quanto já está gasto (fatura atual)", a.cardInvoice,
            { update(a.copy(cardInvoice = it)) }
        )
        MoneyField(
            "Parcelas futuras já comprometidas (total)",
            a.cardFutureInstallmentsTotal,
            { update(a.copy(cardFutureInstallmentsTotal = it)) }
        )
        if (a.cardFutureInstallmentsTotal > 0) {
            Text(
                "Em quantas parcelas?",
                color = AtlasTextPrimary, fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 6, 10, 12).forEach { count ->
                    FilterChip(
                        selected = a.cardFutureInstallmentsCount == count,
                        onClick = {
                            update(a.copy(cardFutureInstallmentsCount = count))
                        },
                        label = { Text("${count}x") }
                    )
                }
            }
        }
        if (a.cardLimit > 0) {
            val committed = a.cardInvoice + a.cardFutureInstallmentsTotal
            val free = a.cardLimit - committed
            Text(
                "Comprometido: ${Money.formatBrl(committed)} de " +
                    "${Money.formatBrl(a.cardLimit)} — livre de verdade: " +
                    Money.formatBrl(maxOf(0.0, free)) +
                    if (free < 0) " (limite estourado!)" else "",
                color = if (free < 0) MaterialTheme.colorScheme.error else AtlasGreen,
                fontWeight = FontWeight.SemiBold
            )
        }
        DayField("Dia de fechamento da fatura", a.cardClosingDay) {
            update(a.copy(cardClosingDay = it))
        }
        DayField("Dia de vencimento da fatura", a.cardDueDay) {
            update(a.copy(cardDueDay = it))
        }
    }
    MoneyField(
        "Total que devo (empréstimos, fiado, parcelamentos...)",
        a.debtTotal, { update(a.copy(debtTotal = it)) }
    )
    if (a.debtTotal > 0) {
        MoneyField(
            "Quanto pago por mês dessa dívida",
            a.debtMonthlyPayment, { update(a.copy(debtMonthlyPayment = it)) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalStep(a: InterviewAnswers, update: (InterviewAnswers) -> Unit) {
    StepTitle(
        "Você tem alguma meta?",
        "Uma moto, um celular, uma viagem, sair do aluguel... " +
            "Com meta clara, eu calculo quanto guardar por semana " +
            "e te mantenho no caminho."
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(
            checked = a.hasGoal,
            onCheckedChange = { update(a.copy(hasGoal = it)) }
        )
        Spacer(Modifier.width(10.dp))
        Text("Tenho uma meta", color = AtlasTextPrimary)
    }
    if (a.hasGoal) {
        OutlinedTextField(
            value = a.goalName,
            onValueChange = { update(a.copy(goalName = it)) },
            label = { Text("Qual é a meta? (ex.: Moto)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        MoneyField(
            "Quanto custa", a.goalTarget,
            { update(a.copy(goalTarget = it)) }
        )
        Text(
            "Em quanto tempo quer atingir?",
            color = AtlasTextPrimary, fontWeight = FontWeight.SemiBold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(3, 6, 12, 24).forEach { months ->
                FilterChip(
                    selected = a.goalMonths == months,
                    onClick = { update(a.copy(goalMonths = months)) },
                    label = {
                        Text(
                            if (months >= 12) "${months / 12} ano(s)"
                            else "$months meses"
                        )
                    }
                )
            }
        }
        MoneyField(
            "Já guardou algum dinheiro para ela? Quanto?",
            a.goalSaved, { update(a.copy(goalSaved = it)) }
        )
    }
    MoneyField(
        "E reserva guardada hoje (para emergência)?",
        a.emergencySaved, { update(a.copy(emergencySaved = it)) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeelingStep(a: InterviewAnswers, update: (InterviewAnswers) -> Unit) {
    StepTitle(
        "Como você se sente com seu dinheiro hoje?",
        "Isso me ajuda a calibrar o tom dos alertas e das sugestões."
    )
    listOf(
        "apertado" to "Apertado 😖",
        "ok" to "Mais ou menos 😐",
        "sobrando" to "Sobrando 😌"
    ).forEach { (value, label) ->
        FilterChip(
            selected = a.feeling == value,
            onClick = { update(a.copy(feeling = value)) },
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth()
        )
    }
    Text(
        "O que você mais quer melhorar?",
        color = AtlasTextPrimary, fontWeight = FontWeight.SemiBold
    )
    listOf(
        "Parar de ficar no vermelho",
        "Guardar para minha meta",
        "Sair das dívidas",
        "Controlar os gastos do dia a dia",
        "Só organizar e enxergar para onde vai"
    ).forEach { option ->
        FilterChip(
            selected = a.improveFocus == option,
            onClick = { update(a.copy(improveFocus = option)) },
            label = { Text(option) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PortraitStep(
    answers: InterviewAnswers,
    welcome: String,
    applyBudgets: Boolean,
    onApplyBudgets: (Boolean) -> Unit,
    applyGoal: Boolean,
    onApplyGoal: (Boolean) -> Unit
) {
    val p = InterviewLogic.portrait(answers)
    StepTitle(
        "Seu retrato financeiro",
        "Com base no que você me contou. Ao entrar, eu já deixo o " +
            "app montado com isso: planilha, contas recorrentes, " +
            "orçamentos e meta — sem você digitar tudo de novo."
    )
    if (welcome.isNotBlank()) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = AtlasCardElevated)
        ) {
            Text(
                welcome,
                Modifier.padding(16.dp),
                color = AtlasTextPrimary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PortraitRow("Entra por mês", p.income, null, AtlasGreen)
            PortraitRow(
                "Essencial", p.essential,
                InterviewLogic.percentLabel(p.essentialPercent), AtlasCyan
            )
            PortraitRow(
                "Comida fora", p.foodOut,
                InterviewLogic.percentLabel(p.foodOutPercent), AtlasViolet
            )
            PortraitRow(
                "Hábitos", p.habits,
                InterviewLogic.percentLabel(p.habitsPercent), AtlasViolet
            )
            if (p.debtPayment > 0) {
                PortraitRow("Parcela de dívida", p.debtPayment, null, AtlasCyan)
            }
            HorizontalDivider(color = AtlasCardElevated)
            PortraitRow(
                if (p.leftover >= 0) "Sobra" else "Falta",
                kotlin.math.abs(p.leftover),
                InterviewLogic.percentLabel(kotlin.math.abs(p.leftoverPercent)),
                if (p.leftover >= 0) AtlasGreen else MaterialTheme.colorScheme.error
            )
            if (p.leftover > 0) {
                Text(
                    "Teto diário estimado: ${Money.formatBrl(p.dailyAllowance)} " +
                        "por dia sem apertar o mês.",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    Text(
        "Seu plano inicial",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = AtlasTextPrimary
    )
    InterviewLogic.actionPlan(answers).forEach { item ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = AtlasCard)
        ) {
            Text(
                "• $item",
                Modifier.padding(14.dp),
                color = AtlasTextPrimary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Ajuste antes de concluir",
                fontWeight = FontWeight.Bold, color = AtlasTextPrimary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(applyBudgets, onApplyBudgets)
                Text(
                    "Criar orçamentos por categoria a partir das respostas" +
                        if (answers.reduceDelivery || answers.reduceHabits.isNotEmpty()) {
                            " (com teto menor no que você quer reduzir)"
                        } else {
                            ""
                        },
                    color = AtlasTextPrimary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(applyGoal, onApplyGoal)
                Text(
                    "Criar minha meta e a reserva de emergência",
                    color = AtlasTextPrimary
                )
            }
            Text(
                "Você pode mudar tudo depois em Configurações → " +
                    "Meu perfil financeiro ou Minha planilha.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun PortraitRow(
    label: String,
    value: Double,
    percent: String?,
    color: androidx.compose.ui.graphics.Color
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = AtlasTextPrimary, modifier = Modifier.weight(1f))
        if (percent != null) {
            Text(
                percent,
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            Money.formatBrl(value),
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}
