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
 * Entrevista inicial inteligente: UMA pergunta por tela, em conversa
 * guiada e condicional (a próxima pergunta depende da resposta).
 * Ex.: "Você mora sozinho?" -> aluguel ou divisão de contas;
 * "Tem algum vício/hábito?" -> quanto gasta e quer reduzir, para
 * cada um escolhido. Fecha com retrato + plano e alimenta o app.
 */
private sealed interface Question {
    data object Welcome : Question
    data object Works : Question
    data object SalaryAmount : Question
    data object SalaryDay : Question
    data object IncomeSource : Question
    data object ExtraAmount : Question
    data object ExtraDay : Question
    data object FoodVoucher : Question
    data object FoodVoucherAmount : Question
    data object FoodVoucherDay : Question
    data object TransportVoucher : Question
    data object TransportVoucherAmount : Question
    data object ReceivedThisMonth : Question
    data object InitialBalance : Question
    data object LivesAlone : Question
    data object Rent : Question
    data object SharedBills : Question
    data object HouseholdBills : Question
    data object TransportMode : Question
    data object TransportCost : Question
    data object CooksAtHome : Question
    data object Groceries : Question
    data object DeliveryFreq : Question
    data object DeliveryTicket : Question
    data object DeliveryReduce : Question
    data object Snacks : Question
    data object HabitsPick : Question
    data class HabitAmount(val key: String, val label: String) : Question
    data class HabitReduce(val key: String, val label: String) : Question
    data object Subscriptions : Question
    data object HasCard : Question
    data object CardLimit : Question
    data object CardSpent : Question
    data object CardFuture : Question
    data object CardFutureCount : Question
    data object CardClosing : Question
    data object CardDue : Question
    data object HasDebt : Question
    data object DebtTotal : Question
    data object DebtPayment : Question
    data object HasGoal : Question
    data object GoalName : Question
    data object GoalTarget : Question
    data object GoalMonths : Question
    data object GoalSaved : Question
    data object Emergency : Question
    data object Feeling : Question
    data object Focus : Question
    data object Portrait : Question
}

/** Monta a fila de perguntas a partir das respostas (condicional). */
private fun questionsFor(a: InterviewAnswers): List<Question> {
    val q = mutableListOf<Question>(Question.Welcome, Question.Works)
    if (a.works) {
        q += Question.SalaryAmount
        q += Question.SalaryDay
    } else {
        q += Question.IncomeSource
        q += Question.ExtraAmount
        q += Question.ExtraDay
    }
    q += Question.FoodVoucher
    if (a.foodVoucher > 0 || foodVoucherYes) {
        q += Question.FoodVoucherAmount
        q += Question.FoodVoucherDay
    }
    q += Question.TransportVoucher
    if (a.transportVoucher > 0 || transportVoucherYes) {
        q += Question.TransportVoucherAmount
    }
    q += Question.ReceivedThisMonth
    q += Question.InitialBalance
    q += Question.LivesAlone
    q += if (a.livesAlone) Question.Rent else Question.SharedBills
    q += Question.HouseholdBills
    q += Question.TransportMode
    q += Question.TransportCost
    q += Question.CooksAtHome
    if (a.cooksAtHome) q += Question.Groceries
    q += Question.DeliveryFreq
    if (a.deliveryTimesPerWeek > 0) {
        q += Question.DeliveryTicket
        q += Question.DeliveryReduce
    }
    q += Question.Snacks
    q += Question.HabitsPick
    InterviewAnswers.HABITS
        .filter { it.first != "assinaturas" && it.first in pickedHabits }
        .forEach { (key, label) ->
            q += Question.HabitAmount(key, label)
            q += Question.HabitReduce(key, label)
        }
    q += Question.Subscriptions
    q += Question.HasCard
    if (a.hasCard) {
        q += Question.CardLimit
        q += Question.CardSpent
        q += Question.CardFuture
        if (a.cardFutureInstallmentsTotal > 0) q += Question.CardFutureCount
        q += Question.CardClosing
        q += Question.CardDue
    }
    q += Question.HasDebt
    if (a.debtTotal > 0 || hasDebtYes) {
        q += Question.DebtTotal
        q += Question.DebtPayment
    }
    q += Question.HasGoal
    if (a.hasGoal) {
        q += Question.GoalName
        q += Question.GoalTarget
        q += Question.GoalMonths
        q += Question.GoalSaved
    }
    q += Question.Emergency
    q += Question.Feeling
    q += Question.Focus
    q += Question.Portrait
    return q
}

// Escolhas "sim" que ainda não viraram valor (para a fila condicional).
private var foodVoucherYes = false
private var transportVoucherYes = false
private var hasDebtYes = false
private var pickedHabits: Set<String> = emptySet()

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
    var index by remember { mutableIntStateOf(0) }
    var applyBudgets by remember { mutableStateOf(true) }
    var applyGoal by remember { mutableStateOf(true) }
    // Estado local das escolhas condicionais (sincroniza com respostas).
    var picked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var voucherFood by remember { mutableStateOf(false) }
    var voucherTransport by remember { mutableStateOf(false) }
    var debtYes by remember { mutableStateOf(false) }
    pickedHabits = picked
    foodVoucherYes = voucherFood
    transportVoucherYes = voucherTransport
    hasDebtYes = debtYes

    val questions = questionsFor(answers)
    val safeIndex = index.coerceIn(0, questions.lastIndex)
    val question = questions[safeIndex]
    val isLast = safeIndex == questions.lastIndex

    LaunchedEffect(question) {
        if (question == Question.Portrait) viewModel.refreshWelcome()
    }

    fun next() {
        if (!isLast) index = safeIndex + 1
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isFirstRun) "Entrevista inicial"
                        else "Meu perfil financeiro",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (safeIndex > 0 || onBack != null) {
                        IconButton(onClick = {
                            if (safeIndex > 0) index = safeIndex - 1
                            else onBack?.invoke()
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
        Column(Modifier.fillMaxSize().padding(padding).padding(20.dp)) {
            LinearProgressIndicator(
                progress = { (safeIndex + 1f) / questions.size },
                modifier = Modifier.fillMaxWidth(),
                color = AtlasGreen,
                trackColor = AtlasCard
            )
            Spacer(Modifier.height(24.dp))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                QuestionContent(
                    question = question,
                    a = answers,
                    update = { viewModel.update(it) },
                    picked = picked,
                    onPicked = { picked = it },
                    onVoucherFood = { voucherFood = it },
                    onVoucherTransport = { voucherTransport = it },
                    onDebtYes = { debtYes = it },
                    welcome = welcome,
                    applyBudgets = applyBudgets,
                    onApplyBudgets = { applyBudgets = it },
                    applyGoal = applyGoal,
                    onApplyGoal = { applyGoal = it },
                    onAnswerAndNext = { next() }
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isFirstRun && !isLast) {
                    TextButton(onClick = { viewModel.skip(onDone) }) {
                        Text("Fazer depois", color = AtlasTextSecondary)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (!isLast && question != Question.Welcome) {
                    TextButton(onClick = { next() }) {
                        Text("Pular", color = AtlasTextSecondary)
                    }
                }
                Button(
                    onClick = {
                        if (isLast) {
                            viewModel.finish(applyBudgets, applyGoal, onDone)
                        } else {
                            next()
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
                            question == Question.Welcome -> "Começar"
                            isLast -> "Entrar no Atlas"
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
private fun Ask(title: String, subtitle: String = "") {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AtlasTextPrimary
        )
        if (subtitle.isNotBlank()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = AtlasTextSecondary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceChips(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun YesNo(
    yesLabel: String = "Sim",
    noLabel: String = "Não",
    onAnswer: (Boolean) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = { onAnswer(true) },
            colors = ButtonDefaults.buttonColors(
                containerColor = AtlasGreen, contentColor = AtlasBlack
            ),
            modifier = Modifier.weight(1f)
        ) { Text(yesLabel, fontWeight = FontWeight.Bold) }
        OutlinedButton(
            onClick = { onAnswer(false) },
            modifier = Modifier.weight(1f)
        ) { Text(noLabel) }
    }
}

@Composable
private fun MoneyField(
    label: String,
    value: Double,
    onValue: (Double) -> Unit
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
        modifier = Modifier.fillMaxWidth()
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuestionContent(
    question: Question,
    a: InterviewAnswers,
    update: (InterviewAnswers) -> Unit,
    picked: Set<String>,
    onPicked: (Set<String>) -> Unit,
    onVoucherFood: (Boolean) -> Unit,
    onVoucherTransport: (Boolean) -> Unit,
    onDebtYes: (Boolean) -> Unit,
    welcome: String,
    applyBudgets: Boolean,
    onApplyBudgets: (Boolean) -> Unit,
    applyGoal: Boolean,
    onApplyGoal: (Boolean) -> Unit,
    onAnswerAndNext: () -> Unit
) {
    when (question) {
        Question.Welcome -> Ask(
            "Oi! Eu sou o Atlas 👋",
            "Vou te fazer algumas perguntas, uma de cada vez, para " +
                "entender seu dinheiro e ajudar de verdade. Sem " +
                "julgamento e sem resposta certa — suas respostas " +
                "ficam só neste aparelho."
        )
        Question.Works -> {
            Ask("Você trabalha atualmente?")
            YesNo(onAnswer = { yes ->
                update(a.copy(works = yes))
                onAnswerAndNext()
            })
        }
        Question.SalaryAmount -> {
            Ask(
                "Quanto você ganha por mês?",
                "Se varia, coloca uma média honesta."
            )
            MoneyField("Salário / renda principal", a.salary) {
                update(a.copy(salary = it))
            }
        }
        Question.SalaryDay -> {
            Ask("Que dia o salário cai?")
            DayField("Dia do mês", a.salaryDay) {
                update(a.copy(salaryDay = it))
            }
        }
        Question.IncomeSource -> {
            Ask("De onde vem seu dinheiro hoje?")
            ChoiceChips(
                listOf(
                    "Benefício" to "Benefício (bolsa, auxílio...)",
                    "Bicos" to "Bicos / trabalhos avulsos",
                    "Família" to "Ajuda da família",
                    "Outras entradas" to "Outra fonte"
                ),
                selected = a.extraIncomeLabel,
                onSelect = {
                    update(a.copy(extraIncomeLabel = it, incomeSource = it))
                    onAnswerAndNext()
                }
            )
        }
        Question.ExtraAmount -> {
            Ask("Quanto entra por mês, mais ou menos?")
            MoneyField("Valor mensal", a.extraIncome) {
                update(a.copy(extraIncome = it))
            }
        }
        Question.ExtraDay -> {
            Ask("Que dia costuma cair?")
            DayField("Dia do mês", a.extraIncomeDay) {
                update(a.copy(extraIncomeDay = it))
            }
        }
        Question.FoodVoucher -> {
            Ask(
                "Você recebe vale ou auxílio alimentação?",
                "Aquele dinheiro carimbado só para comida."
            )
            YesNo(onAnswer = { yes ->
                onVoucherFood(yes)
                if (!yes) update(a.copy(foodVoucher = 0.0))
                onAnswerAndNext()
            })
        }
        Question.FoodVoucherAmount -> {
            Ask("Quanto vem de vale alimentação por mês?")
            MoneyField("Vale alimentação", a.foodVoucher) {
                update(a.copy(foodVoucher = it))
            }
        }
        Question.FoodVoucherDay -> {
            Ask("Que dia o vale alimentação cai?")
            DayField("Dia do mês", a.foodVoucherDay) {
                update(a.copy(foodVoucherDay = it))
            }
        }
        Question.TransportVoucher -> {
            Ask("E vale transporte, você recebe?")
            YesNo(onAnswer = { yes ->
                onVoucherTransport(yes)
                if (!yes) update(a.copy(transportVoucher = 0.0))
                onAnswerAndNext()
            })
        }
        Question.TransportVoucherAmount -> {
            Ask("Quanto vem de vale transporte por mês?")
            MoneyField("Vale transporte", a.transportVoucher) {
                update(a.copy(transportVoucher = it))
            }
        }
        Question.ReceivedThisMonth -> {
            Ask(
                "Dessas rendas, quais já caíram neste mês?",
                "Assim eu sei o que você já tem e o que ainda falta " +
                    "entrar — sem contar duas vezes."
            )
            val sources = buildList {
                if (a.salary > 0) add("Salário")
                if (a.extraIncome > 0) add(a.extraIncomeLabel)
                if (a.foodVoucher > 0) add("Vale alimentação")
                if (a.transportVoucher > 0) add("Vale transporte")
            }
            if (sources.isEmpty()) {
                Text(
                    "Nenhuma renda informada ainda — pode continuar.",
                    color = AtlasTextSecondary
                )
            }
            sources.forEach { source ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = source in a.receivedThisMonth,
                        onCheckedChange = { checked ->
                            update(
                                a.copy(
                                    receivedThisMonth = if (checked) {
                                        a.receivedThisMonth + source
                                    } else {
                                        a.receivedThisMonth - source
                                    }
                                )
                            )
                        }
                    )
                    Text("Já caiu: $source", color = AtlasTextPrimary)
                }
            }
        }
        Question.InitialBalance -> {
            Ask(
                "Quanto você tem hoje, mais ou menos?",
                "Entre conta e dinheiro vivo. É o ponto de partida " +
                    "para eu estimar seu saldo — dá para corrigir depois."
            )
            MoneyField("Saldo de hoje (estimado)", a.initialBalance) {
                update(a.copy(initialBalance = it))
            }
        }
        Question.LivesAlone -> {
            Ask("Você mora sozinho?")
            YesNo(onAnswer = { yes ->
                update(a.copy(livesAlone = yes))
                onAnswerAndNext()
            })
        }
        Question.Rent -> {
            Ask("Quanto é o aluguel?")
            MoneyField("Aluguel mensal", a.housing) {
                update(a.copy(housing = it))
            }
        }
        Question.SharedBills -> {
            Ask(
                "Você divide as contas da casa?",
                "Quanto sai do seu bolso por mês com moradia?"
            )
            MoneyField("Sua parte da moradia", a.housing) {
                update(a.copy(housing = it))
            }
        }
        Question.HouseholdBills -> {
            Ask(
                "E as contas da casa?",
                "Luz, água, internet, celular — sua parte mensal."
            )
            MoneyField("Contas da casa", a.householdBills) {
                update(a.copy(householdBills = it))
            }
        }
        Question.TransportMode -> {
            Ask("Como você se locomove no dia a dia?")
            ChoiceChips(
                listOf(
                    "Ônibus" to "Ônibus / transporte público",
                    "Moto" to "Moto",
                    "Carro" to "Carro",
                    "Aplicativo" to "Aplicativo (Uber etc.)",
                    "A pé/bike" to "A pé / bicicleta"
                ),
                selected = a.transportMode,
                onSelect = {
                    update(a.copy(transportMode = it))
                    onAnswerAndNext()
                }
            )
        }
        Question.TransportCost -> {
            Ask("Quanto você gasta com transporte por mês?")
            MoneyField("Transporte mensal", a.transport) {
                update(a.copy(transport = it))
            }
        }
        Question.CooksAtHome -> {
            Ask("Você cozinha em casa na maior parte dos dias?")
            YesNo(onAnswer = { yes ->
                update(a.copy(cooksAtHome = yes))
                onAnswerAndNext()
            })
        }
        Question.Groceries -> {
            Ask("Quanto vai de mercado por mês?")
            MoneyField("Mercado mensal", a.groceries) {
                update(a.copy(groceries = it))
            }
        }
        Question.DeliveryFreq -> {
            Ask("Quantas vezes por semana você pede delivery?")
            ChoiceChips(
                listOf(
                    "0" to "Nunca", "1" to "1x", "2" to "2x",
                    "3" to "3x", "5" to "5x", "7" to "Todo dia"
                ),
                selected = a.deliveryTimesPerWeek.toInt().toString(),
                onSelect = {
                    update(a.copy(deliveryTimesPerWeek = it.toDouble()))
                    onAnswerAndNext()
                }
            )
        }
        Question.DeliveryTicket -> {
            Ask("Quanto custa um pedido típico?")
            MoneyField("Valor por pedido", a.deliveryTicket) {
                update(a.copy(deliveryTicket = it))
            }
            if (a.deliveryTicket > 0) {
                Text(
                    "Isso dá cerca de " +
                        "${Money.formatBrl(InterviewLogic.deliveryMonthly(a))} " +
                        "por mês em delivery.",
                    color = AtlasCyan
                )
            }
        }
        Question.DeliveryReduce -> {
            Ask("Quer que eu te ajude a reduzir o delivery?")
            YesNo(
                yesLabel = "Quero reduzir",
                noLabel = "Tá bom assim",
                onAnswer = { yes ->
                    update(a.copy(reduceDelivery = yes))
                    onAnswerAndNext()
                }
            )
        }
        Question.Snacks -> {
            Ask(
                "E lanches/restaurantes fora do delivery?",
                "Estimativa mensal, pode ser zero."
            )
            MoneyField("Lanches por mês", a.snacksMonthly) {
                update(a.copy(snacksMonthly = it))
            }
        }
        Question.HabitsPick -> {
            Ask(
                "Você tem algum vício ou hábito que pesa no bolso?",
                "Sem julgamento — todo mundo tem os seus. Marca os " +
                    "que você tem; eu só acompanho e mostro o impacto."
            )
            InterviewAnswers.HABITS
                .filter { it.first != "assinaturas" }
                .forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = key in picked,
                            onCheckedChange = { checked ->
                                onPicked(
                                    if (checked) picked + key else picked - key
                                )
                            }
                        )
                        Text(label, color = AtlasTextPrimary)
                    }
                }
            Text(
                "Nenhum? É só continuar.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
        is Question.HabitAmount -> {
            Ask("Quanto você gasta com ${question.label.lowercase()}?")
            MoneyField(
                "Por mês, mais ou menos",
                a.habitMonthly(question.key)
            ) { value ->
                update(
                    when (question.key) {
                        "cigarro" -> a.copy(smokingMonthly = value)
                        "bebida" -> a.copy(alcoholMonthly = value)
                        "apostas" -> a.copy(bettingMonthly = value)
                        else -> a.copy(impulseMonthly = value)
                    }
                )
            }
        }
        is Question.HabitReduce -> {
            Ask("Quer que eu te ajude a reduzir ${question.label.lowercase()}?")
            YesNo(
                yesLabel = "Quero reduzir",
                noLabel = "Só acompanhar",
                onAnswer = { yes ->
                    update(
                        a.copy(
                            reduceHabits = if (yes) {
                                a.reduceHabits + question.key
                            } else {
                                a.reduceHabits - question.key
                            }
                        )
                    )
                    onAnswerAndNext()
                }
            )
        }
        Question.Subscriptions -> {
            Ask(
                "Quais assinaturas você paga todo mês?",
                "Streaming, música, apps... soma tudo numa estimativa."
            )
            MoneyField("Assinaturas por mês", a.subscriptionsMonthly) {
                update(a.copy(subscriptionsMonthly = it))
            }
        }
        Question.HasCard -> {
            Ask("Você tem cartão de crédito?")
            YesNo(onAnswer = { yes ->
                update(a.copy(hasCard = yes))
                onAnswerAndNext()
            })
        }
        Question.CardLimit -> {
            Ask("Qual é o limite total do cartão?")
            MoneyField("Limite total", a.cardLimit) {
                update(a.copy(cardLimit = it))
            }
        }
        Question.CardSpent -> {
            Ask(
                "Ele já está gasto? Quanto da fatura já foi?",
                "Informa a situação real de hoje que eu considero " +
                    "isso em tudo: limite livre, previsão e alertas."
            )
            MoneyField("Fatura atual (já gasto)", a.cardInvoice) {
                update(a.copy(cardInvoice = it))
            }
            if (a.cardLimit > 0) {
                Text(
                    "Livre até aqui: " +
                        Money.formatBrl(maxOf(0.0, a.cardLimit - a.cardInvoice)),
                    color = AtlasGreen, fontWeight = FontWeight.SemiBold
                )
            }
        }
        Question.CardFuture -> {
            Ask(
                "Tem parcelas futuras já comprometidas?",
                "Compras parceladas que ainda vão cair nas próximas " +
                    "faturas. Soma o total que falta."
            )
            MoneyField(
                "Total em parcelas futuras",
                a.cardFutureInstallmentsTotal
            ) { update(a.copy(cardFutureInstallmentsTotal = it)) }
        }
        Question.CardFutureCount -> {
            Ask("Em quantas parcelas isso está dividido?")
            ChoiceChips(
                listOf(2, 3, 6, 10, 12).map { "${it}" to "${it}x" },
                selected = a.cardFutureInstallmentsCount.toString(),
                onSelect = {
                    update(a.copy(cardFutureInstallmentsCount = it.toInt()))
                    onAnswerAndNext()
                }
            )
        }
        Question.CardClosing -> {
            Ask("Que dia a fatura fecha?")
            DayField("Dia de fechamento", a.cardClosingDay) {
                update(a.copy(cardClosingDay = it))
            }
        }
        Question.CardDue -> {
            Ask("E que dia ela vence?")
            DayField("Dia de vencimento", a.cardDueDay) {
                update(a.copy(cardDueDay = it))
            }
        }
        Question.HasDebt -> {
            Ask(
                "Você tem alguma dívida?",
                "Empréstimo, fiado, parcelamento fora do cartão. " +
                    "Sem vergonha: saber o tamanho é o primeiro passo."
            )
            YesNo(onAnswer = { yes ->
                onDebtYes(yes)
                if (!yes) update(a.copy(debtTotal = 0.0, debtMonthlyPayment = 0.0))
                onAnswerAndNext()
            })
        }
        Question.DebtTotal -> {
            Ask("Quanto você deve no total?")
            MoneyField("Total da dívida", a.debtTotal) {
                update(a.copy(debtTotal = it))
            }
        }
        Question.DebtPayment -> {
            Ask("Quanto você paga por mês dessa dívida?")
            MoneyField("Parcela mensal", a.debtMonthlyPayment) {
                update(a.copy(debtMonthlyPayment = it))
            }
        }
        Question.HasGoal -> {
            Ask("Você tem alguma meta?")
            YesNo(onAnswer = { yes ->
                update(a.copy(hasGoal = yes))
                onAnswerAndNext()
            })
        }
        Question.GoalName -> {
            Ask("Qual é a meta?", "Ex.: moto, celular, viagem, sair do aluguel.")
            OutlinedTextField(
                value = a.goalName,
                onValueChange = { update(a.copy(goalName = it)) },
                label = { Text("Sua meta") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Question.GoalTarget -> {
            Ask("Quanto ela custa?")
            MoneyField("Valor da meta", a.goalTarget) {
                update(a.copy(goalTarget = it))
            }
        }
        Question.GoalMonths -> {
            Ask("Em quanto tempo quer atingir?")
            ChoiceChips(
                listOf(
                    "3" to "3 meses", "6" to "6 meses",
                    "12" to "1 ano", "24" to "2 anos"
                ),
                selected = a.goalMonths.toString(),
                onSelect = {
                    update(a.copy(goalMonths = it.toInt()))
                    onAnswerAndNext()
                }
            )
        }
        Question.GoalSaved -> {
            Ask("Já guardou algum dinheiro para ela? Quanto?")
            MoneyField("Já guardado para a meta", a.goalSaved) {
                update(a.copy(goalSaved = it))
            }
        }
        Question.Emergency -> {
            Ask(
                "Tem algum dinheiro guardado para emergência?",
                "Reserva para imprevisto. Pode ser zero, sem problema."
            )
            MoneyField("Reserva guardada hoje", a.emergencySaved) {
                update(a.copy(emergencySaved = it))
            }
        }
        Question.Feeling -> {
            Ask("Como você se sente com seu dinheiro hoje?")
            ChoiceChips(
                listOf(
                    "apertado" to "Apertado 😖",
                    "ok" to "Mais ou menos 😐",
                    "sobrando" to "Sobrando 😌"
                ),
                selected = a.feeling,
                onSelect = {
                    update(a.copy(feeling = it))
                    onAnswerAndNext()
                }
            )
        }
        Question.Focus -> {
            Ask("O que você mais quer melhorar?")
            ChoiceChips(
                listOf(
                    "Parar de ficar no vermelho" to "Parar de ficar no vermelho",
                    "Guardar para minha meta" to "Guardar para minha meta",
                    "Sair das dívidas" to "Sair das dívidas",
                    "Controlar os gastos do dia a dia" to
                        "Controlar os gastos do dia a dia",
                    "Só organizar e enxergar para onde vai" to
                        "Só organizar e enxergar para onde vai"
                ),
                selected = a.improveFocus,
                onSelect = {
                    update(a.copy(improveFocus = it))
                    onAnswerAndNext()
                }
            )
        }
        Question.Portrait -> PortraitStep(
            answers = a,
            welcome = welcome,
            applyBudgets = applyBudgets,
            onApplyBudgets = onApplyBudgets,
            applyGoal = applyGoal,
            onApplyGoal = onApplyGoal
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
    Ask(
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
