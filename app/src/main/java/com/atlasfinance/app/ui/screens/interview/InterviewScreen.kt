package com.atlasfinance.app.ui.screens.interview

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.AtlasSpeaker
import com.atlasfinance.app.util.InterviewAnswers
import com.atlasfinance.app.util.InterviewFlow
import com.atlasfinance.app.util.InterviewLogic
import com.atlasfinance.app.util.InterviewStep
import com.atlasfinance.app.util.Money
import com.atlasfinance.app.util.ShareText
import com.atlasfinance.app.util.SpokenAnswer
import com.atlasfinance.app.util.VoiceAnswers

/**
 * Entrevista inteligente do Atlas — consultor, não interrogatório.
 *
 * Núcleo enxuto (caminho típico: ~14 telas de pergunta): renda e o
 * que já caiu, saldo de hoje, moradia, comida de verdade separada de
 * lanche/delivery, feira/mercado, transporte, hábito que pesa,
 * cartão já gasto, dívida, meta + como quer conseguir, objetivo.
 * Profundidade (contas detalhadas, assinaturas, fim de semana,
 * família, cuidados, reserva...) é bloco opcional: "Quer que eu te
 * conheça melhor?" — nunca tudo de uma vez na entrada.
 *
 * Dá para pular qualquer pergunta e encerrar a qualquer momento
 * salvando o que já foi respondido. Quem fez a entrevista da 1.3.0
 * só complementa o que falta. Fecha com retrato + plano e alimenta
 * planilha/orçamentos/meta sem duplicar.
 */
private typealias Step = InterviewStep

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InterviewScreen(
    isFirstRun: Boolean,
    onDone: () -> Unit,
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
    viewModel: InterviewViewModel = viewModel()
) {
    val answers by viewModel.answers.collectAsState()
    val loaded by viewModel.loaded.collectAsState()
    val saving by viewModel.saving.collectAsState()
    val welcome by viewModel.welcome.collectAsState()
    val aiConfigured by viewModel.aiConfigured.collectAsState()
    val complement by viewModel.complementMode.collectAsState()
    var currentStep by remember { mutableStateOf(Step.Welcome) }
    var history by remember { mutableStateOf<List<Step>>(emptyList()) }
    var applyBudgets by remember { mutableStateOf(true) }
    var applyGoal by remember { mutableStateOf(true) }
    var optionalAccepted by remember { mutableStateOf(false) }
    var pickedHabits by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pickedBills by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pickedKidsPets by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Pré-marca o que já foi respondido antes (complemento/refazer).
    LaunchedEffect(loaded) {
        if (loaded) {
            pickedHabits = InterviewAnswers.HABITS
                .filter { answers.habitMonthly(it.first) > 0 }
                .map { it.first }.toSet()
            pickedBills = buildSet {
                if (answers.waterBill > 0) add("agua")
                if (answers.energyBill > 0) add("luz")
                if (answers.internetBill > 0) add("internet")
                if (answers.phoneBill > 0) add("celular")
            }
            pickedKidsPets = buildSet {
                if (answers.kidsMonthly > 0) add("filhos")
                if (answers.petsMonthly > 0) add("pets")
            }
        }
    }

    val voiceEnabled by viewModel.voiceEnabled.collectAsState()
    val context = LocalContext.current
    var spokenHeard by remember { mutableStateOf<SpokenAnswer?>(null) }
    var voiceError by remember { mutableStateOf("") }

    // Voz do Atlas: melhor voz pt-BR do aparelho, velocidade e
    // pausas pensadas para não soar robô (ver AtlasSpeaker).
    val preferredVoiceName by viewModel.ttsVoiceName.collectAsState()
    var speakerReady by remember { mutableStateOf(false) }
    val speaker = remember {
        AtlasSpeaker(context, preferredVoiceName) { speakerReady = true }
    }
    DisposableEffect(Unit) {
        onDispose { speaker.shutdown() }
    }
    LaunchedEffect(preferredVoiceName) {
        if (preferredVoiceName.isNotBlank()) {
            speaker.setVoiceByName(preferredVoiceName)
        }
    }

    // Responder falando: reconhecimento do próprio Android, sem
    // gravar nem enviar áudio pelo Atlas e sem permissão de
    // microfone para o app (a tela de escuta é do sistema).
    fun goTo(target: Step) {
        speaker.stop()
        if (target != currentStep) {
            history = history + currentStep
            currentStep = target
        }
    }

    /** Avança pela identidade da tela, com respostas já atualizadas. */
    fun advanceFrom(from: Step, answersAfter: InterviewAnswers) {
        goTo(
            InterviewFlow.nextStep(
                from, answersAfter, complement, optionalAccepted
            )
        )
    }

    fun next() = advanceFrom(currentStep, answers)

    fun jumpToPortrait() = goTo(Step.Portrait)

    fun goBack() {
        speaker.stop()
        val previous = history.lastOrNull()
        if (previous != null) {
            history = history.dropLast(1)
            currentStep = previous
        } else {
            onBack?.invoke()
        }
    }

    /**
     * "Não" (botão ou voz): zera a categoria e continua a conversa
     * na hora — sem valor, sem confirmação, sem caçar o "Continuar".
     */
    fun answerNo(from: Step) {
        speaker.stop()
        if (from == Step.OptionalGate) {
            optionalAccepted = false
            goTo(Step.Portrait)
            return
        }
        val updated = InterviewFlow.applyNo(from, answers)
        viewModel.update(updated)
        when (from) {
            Step.Habit -> pickedHabits = emptySet()
            Step.BillsDetail -> pickedBills = emptySet()
            Step.KidsPets -> pickedKidsPets = emptySet()
            else -> Unit
        }
        advanceFrom(from, updated)
    }


    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                val heard = VoiceAnswers.parse(spoken)
                voiceError = ""
                when {
                    // "Não" falado é resposta completa: zera e avança
                    // na hora, sem card de confirmação.
                    heard.yes == false &&
                        currentStep in InterviewFlow.autoNoSteps -> {
                        answerNo(currentStep)
                    }
                    heard.yes == false -> {
                        voiceError = "Ouvi \"não\", mas nessa pergunta " +
                            "preciso de um pouco mais — usa os botões " +
                            "ou o campo aqui da tela."
                    }
                    heard.yes == null && heard.amount == null &&
                        heard.livesAlone == null -> {
                        voiceError = "Não entendi direito. Tenta de " +
                            "novo ou usa os botões, funciona igual."
                    }
                    else -> spokenHeard = heard
                }
            } else {
                voiceError = "Não ouvi nada. Tenta de novo ou usa os botões."
            }
        }
    }
    fun startListening() {
        speaker.stop()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            voiceError = "Reconhecimento de voz não disponível neste " +
                "aparelho — usa os botões, funciona igual."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                "Pode falar: sim, não ou o valor"
            )
        }
        runCatching { voiceLauncher.launch(intent) }
            .onFailure {
                voiceError = "Reconhecimento de voz não disponível " +
                    "neste aparelho — usa os botões, funciona igual."
            }
    }

    val steps = InterviewFlow.stepsFor(answers, complement, optionalAccepted)
    val step = currentStep
    val safeIndex = steps.indexOf(step).let {
        if (it < 0) steps.lastIndex else it
    }
    val isLast = step == Step.Portrait
    val remaining = (steps.size - 1 - safeIndex).coerceAtLeast(0)
    val mapped = InterviewLogic.mappedPercent(answers)

    LaunchedEffect(step) {
        if (step == Step.Portrait) viewModel.refreshWelcome()
        spokenHeard = null
        voiceError = ""
    }
    LaunchedEffect(step, voiceEnabled, speakerReady) {
        if (voiceEnabled && speakerReady && step != Step.Portrait) {
            speaker.speak(spokenPrompt(step, answers, complement))
        } else if (!voiceEnabled) {
            speaker.stop()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            complement -> "Completar meu perfil"
                            isFirstRun -> "Entrevista inicial"
                            else -> "Meu perfil financeiro"
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (history.isNotEmpty() || onBack != null) {
                        IconButton(onClick = { goBack() }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack, "Voltar",
                                tint = AtlasTextPrimary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            speaker.stop()
                            viewModel.setVoiceEnabled(!voiceEnabled)
                        }
                    ) {
                        Icon(
                            if (voiceEnabled) Icons.Filled.VolumeUp
                            else Icons.Filled.VolumeOff,
                            contentDescription = if (voiceEnabled) {
                                "Desligar voz"
                            } else {
                                "Ligar voz"
                            },
                            tint = if (voiceEnabled) AtlasGreen
                            else AtlasTextSecondary
                        )
                    }
                    if (!isLast && step != Step.Welcome) {
                        TextButton(onClick = { jumpToPortrait() }) {
                            Text("Encerrar e salvar", color = AtlasGreen)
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
                progress = { (safeIndex + 1f) / steps.size },
                modifier = Modifier.fillMaxWidth(),
                color = AtlasGreen,
                trackColor = AtlasCard
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    step.block,
                    color = AtlasCyan,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    when {
                        isLast -> "Pronto!"
                        remaining == 1 -> "Falta 1 pergunta"
                        else -> "Faltam umas $remaining perguntas"
                    },
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (mapped > 0 && !isLast) {
                Text(
                    "Já mapeamos $mapped% dos seus gastos",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StepContent(
                    step = step,
                    a = answers,
                    update = { viewModel.update(it) },
                    complement = complement,
                    aiConfigured = aiConfigured,
                    welcome = welcome,
                    applyBudgets = applyBudgets,
                    onApplyBudgets = { applyBudgets = it },
                    applyGoal = applyGoal,
                    onApplyGoal = { applyGoal = it },
                    pickedHabits = pickedHabits,
                    onPickedHabits = { pickedHabits = it },
                    pickedBills = pickedBills,
                    onPickedBills = { pickedBills = it },
                    pickedKidsPets = pickedKidsPets,
                    onPickedKidsPets = { pickedKidsPets = it },
                    onOptional = { accept ->
                        speaker.stop()
                        optionalAccepted = accept
                        goTo(
                            InterviewFlow.nextStep(
                                Step.OptionalGate, answers, complement, accept
                            )
                        )
                    },
                    onNo = { answerNo(step) },
                    onTap = { speaker.stop() },
                    onOpenSettings = onOpenSettings
                )
            }
            if (voiceError.isNotBlank()) {
                Text(
                    voiceError,
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(8.dp))
            }
            spokenHeard?.let { heard ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = AtlasCardElevated
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Ouvi: \"${heard.raw}\"",
                            color = AtlasTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            describeSpoken(step, heard),
                            color = AtlasTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    speaker.stop()
                                    spokenHeard = null
                                    if (step == Step.OptionalGate) {
                                        // "Sim" falado no gate abre o
                                        // bloco opcional.
                                        optionalAccepted = true
                                        goTo(
                                            InterviewFlow.nextStep(
                                                step, answers,
                                                complement, true
                                            )
                                        )
                                    } else {
                                        val updated =
                                            InterviewFlow.applySpoken(
                                                step, answers, heard
                                            )
                                        viewModel.update(updated)
                                        advanceFrom(step, updated)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AtlasGreen,
                                    contentColor = AtlasBlack
                                ),
                                modifier = Modifier.weight(1f)
                            ) { Text("É isso, continuar") }
                            OutlinedButton(
                                onClick = {
                                    speaker.stop()
                                    spokenHeard = null
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Corrigir") }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (voiceEnabled && !isLast && step != Step.Welcome) {
                OutlinedButton(
                    onClick = { startListening() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Responder falando")
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isFirstRun && !isLast) {
                    TextButton(onClick = {
                        speaker.stop()
                        viewModel.skip(onDone)
                    }) {
                        Text("Fazer depois", color = AtlasTextSecondary)
                    }
                }
                if (step in InterviewFlow.optionalSteps) {
                    TextButton(onClick = { jumpToPortrait() }) {
                        Text("Pular este bloco", color = AtlasTextSecondary)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (!isLast && step != Step.Welcome &&
                    step != Step.OptionalGate
                ) {
                    TextButton(onClick = {
                        speaker.stop()
                        next()
                    }) {
                        Text("Pular", color = AtlasTextSecondary)
                    }
                }
                if (step != Step.OptionalGate) {
                    Button(
                        onClick = {
                            speaker.stop()
                            if (isLast) {
                                viewModel.finish(
                                    applyBudgets, applyGoal, onDone
                                )
                            } else {
                                next()
                            }
                        },
                        enabled = !saving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AtlasGreen,
                            contentColor = AtlasBlack
                        )
                    ) {
                        Text(
                            when {
                                saving -> "Salvando..."
                                step == Step.Welcome -> "Começar"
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
    onTap: () -> Unit = {},
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onTap(); onSelect(value) },
                label = { Text(label) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    onTap: () -> Unit = {},
    onChecked: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onTap(); onChecked(it) }
        )
        Text(label, color = AtlasTextPrimary)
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

@Composable
private fun NumberField(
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
            onValue(raw.replace(',', '.').toDoubleOrNull() ?: 0.0)
        },
        label = { Text(label) },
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

@Composable
private fun Hint(text: String) {
    Text(text, color = AtlasCyan, style = MaterialTheme.typography.bodyMedium)
}

/**
 * Botões Sim/Não bem visíveis e do mesmo tamanho. "Não" é resposta
 * completa: zera a categoria e continua a conversa na hora (1.4.1),
 * sem pedir valor e sem precisar tocar em "Continuar".
 */
@Composable
private fun YesNoRow(
    yesLabel: String = "Sim",
    noLabel: String = "Não",
    onTap: () -> Unit = {},
    onYes: () -> Unit,
    onNo: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = { onTap(); onYes() },
            colors = ButtonDefaults.buttonColors(
                containerColor = AtlasGreen, contentColor = AtlasBlack
            ),
            modifier = Modifier.weight(1f).height(56.dp)
        ) { Text(yesLabel, fontWeight = FontWeight.Bold) }
        OutlinedButton(
            onClick = { onTap(); onNo() },
            modifier = Modifier.weight(1f).height(56.dp)
        ) { Text(noLabel, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun StepContent(
    step: Step,
    a: InterviewAnswers,
    update: (InterviewAnswers) -> Unit,
    complement: Boolean,
    aiConfigured: Boolean,
    welcome: String,
    applyBudgets: Boolean,
    onApplyBudgets: (Boolean) -> Unit,
    applyGoal: Boolean,
    onApplyGoal: (Boolean) -> Unit,
    pickedHabits: Set<String>,
    onPickedHabits: (Set<String>) -> Unit,
    pickedBills: Set<String>,
    onPickedBills: (Set<String>) -> Unit,
    pickedKidsPets: Set<String>,
    onPickedKidsPets: (Set<String>) -> Unit,
    onOptional: (Boolean) -> Unit,
    onNo: () -> Unit,
    onTap: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val reaction = InterviewFlow.reactionFor(step, a)
    if (reaction.isNotBlank() && step != Step.Portrait) {
        Text(
            reaction,
            color = AtlasCyan,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
    when (step) {
        Step.Welcome -> {
            Ask(
                if (complement) "Vamos completar seu perfil?" else "Oi! Eu sou o Atlas 👋",
                if (complement) {
                    "Você já respondeu a entrevista antes. Agora são só " +
                        "umas perguntas novas — comida do dia a dia, feira " +
                        "e como quer atingir sua meta — para eu entender " +
                        "seus gastos de verdade. Rapidinho."
                } else {
                    "Vou te fazer só as perguntas que eu não tenho " +
                        "como descobrir sozinho: seu objetivo, o que " +
                        "entra e já caiu, quanto você tem hoje, o " +
                        "cartão e sua meta. O resto — comida, feira, " +
                        "lanche, hábitos — eu aprendo observando suas " +
                        "movimentações, sem interrogatório. " +
                            "Seus dados nunca saem do seu celular. " +
                        "ficam só no seu celular."
                }
            )
            OutlinedTextField(
                value = a.preferredName,
                onValueChange = { update(a.copy(preferredName = it)) },
                label = { Text("Como você quer ser chamado(a)? (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            AiStatusCard(aiConfigured, onOpenSettings)
        }
        Step.Income -> {
            Ask(
                "De onde vem seu dinheiro?",
                "Salário, bico, benefício, ajuda da família — vale " +
                    "tudo. Se varia mês a mês, pensa no mês mais " +
                    "fraco: é ele que manda no planejamento."
            )
            ChoiceChips(
                listOf(
                    "trabalho" to "Trabalho (salário)",
                    "autonomo" to "Autônomo / MEI (renda varia)",
                    "bicos" to "Bicos / trabalhos avulsos",
                    "beneficio" to "Benefício (bolsa, auxílio...)",
                    "familia" to "Ajuda da família",
                    "outra" to "Outra fonte"
                ),
                selected = when {
                    a.incomeVaries -> "autonomo"
                    a.works -> "trabalho"
                    a.incomeSource == "Bicos" -> "bicos"
                    a.incomeSource == "Benefício" -> "beneficio"
                    a.incomeSource == "Família" -> "familia"
                    else -> "outra"
                },
                onTap = onTap,
                    onSelect = { value ->
                    update(
                        a.copy(
                            works = value == "trabalho" || value == "autonomo",
                            incomeVaries = value == "autonomo",
                            incomeSource = when (value) {
                                "autonomo" -> "Autônomo"
                                "bicos" -> "Bicos"
                                "beneficio" -> "Benefício"
                                "familia" -> "Família"
                                "outra" -> "Outras entradas"
                                else -> "Salário"
                            },
                            extraIncomeLabel = when (value) {
                                "bicos" -> "Bicos"
                                "beneficio" -> "Benefício"
                                "familia" -> "Ajuda da família"
                                else -> "Outras entradas"
                            }
                        )
                    )
                }
            )
            if (a.works) {
                MoneyField(
                    if (a.incomeVaries) {
                        "Renda média por mês (mês fraco, para ser prudente)"
                    } else {
                        "Salário / renda principal"
                    },
                    a.salary
                ) {
                    update(a.copy(salary = it))
                }
                DayField("Que dia o salário cai?", a.salaryDay) {
                    update(a.copy(salaryDay = it))
                }
            } else {
                MoneyField("Quanto entra por mês", a.extraIncome) {
                    update(a.copy(extraIncome = it))
                }
                DayField("Que dia costuma cair?", a.extraIncomeDay) {
                    update(a.copy(extraIncomeDay = it))
                }
            }
        }
        Step.Vouchers -> {
            Ask(
                "Vem algum vale junto?",
                "Vale alimentação ou transporte é dinheiro " +
                    "carimbado: ajuda, mas não paga aluguel. Se não " +
                    "recebe, toca em \"Não recebo\" e a gente segue."
            )
            var hasVoucher by remember {
                mutableStateOf(a.foodVoucher > 0 || a.transportVoucher > 0)
            }
            YesNoRow(
                yesLabel = "Recebo",
                noLabel = "Não recebo",
                onTap = onTap,
                onYes = { hasVoucher = true },
                onNo = onNo
            )
            if (hasVoucher) {
                MoneyField("Vale alimentação por mês", a.foodVoucher) {
                    update(a.copy(foodVoucher = it))
                }
                DayField("Dia que o vale alimentação cai", a.foodVoucherDay) {
                    update(a.copy(foodVoucherDay = it))
                }
                MoneyField("Vale transporte por mês", a.transportVoucher) {
                    update(a.copy(transportVoucher = it))
                }
            }
        }
        Step.ReceivedBalance -> {
            Ask(
                "O que já caiu na sua mão este mês?",
                "Marca o que já entrou e me diz quanto você tem " +
                    "hoje. Assim eu sei o que é seu agora e o que " +
                    "ainda falta cair — sem contar duas vezes."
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
                CheckRow(
                    label = "Já caiu: $source",
                    checked = source in a.receivedThisMonth,
                    onTap = onTap,
                        onChecked = { checked ->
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
            }
            MoneyField("Quanto você tem hoje (conta + vivo)", a.initialBalance) {
                update(a.copy(initialBalance = it))
            }
        }
        Step.Housing -> {
            Ask(
                "E a casa: você mora sozinho?",
                "Aluguel costuma ser o maior custo fixo de todo " +
                    "mundo. Se divide ou mora com a família, me diz " +
                    "só a sua parte."
            )
            ChoiceChips(
                listOf(
                    "sozinho" to "Moro sozinho",
                    "divido" to "Divido com outras pessoas",
                    "familia" to "Moro com a família / não pago aluguel"
                ),
                selected = if (a.livesAlone) "sozinho" else "divido",
                onTap = onTap,
                    onSelect = { value ->
                    update(
                        a.copy(
                            livesAlone = value == "sozinho",
                            housing = if (value == "familia") 0.0 else a.housing
                        )
                    )
                }
            )
            MoneyField(
                if (a.livesAlone) "Aluguel por mês" else "Sua parte da moradia",
                a.housing
            ) { update(a.copy(housing = it)) }
            MoneyField(
                "Contas da casa por mês (luz, água, internet, celular)",
                a.householdBills
            ) { update(a.copy(householdBills = it)) }
            OutlinedButton(
                onClick = { onTap(); onNo() },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Não pago aluguel / moradia", fontWeight = FontWeight.Bold) }
        }
        Step.DailyFood -> {
            Ask(
                "Num dia normal, como você come?",
                "Comida de verdade: marmita, PF, restaurante, " +
                    "comida de casa. Lanche e delivery são outra " +
                    "história — eu pergunto já já, separados."
            )
            ChoiceChips(
                listOf(
                    "casa" to "Em casa (eu cozinho)",
                    "marmita" to "Marmita de casa",
                    "restaurante" to "Restaurante / PF na rua",
                    "trabalho" to "No trabalho",
                    "misto" to "Um pouco de cada"
                ),
                selected = a.dailyFoodWhere,
                onTap = onTap,
                    onSelect = { update(a.copy(dailyFoodWhere = it)) }
            )
            if (a.dailyFoodWhere == "restaurante" ||
                a.dailyFoodWhere == "trabalho" ||
                a.dailyFoodWhere == "misto"
            ) {
                NumberField(
                    "Quantas refeições fora por semana?",
                    a.mealsOutPerWeek
                ) { update(a.copy(mealsOutPerWeek = it)) }
                MoneyField("Quanto custa uma refeição típica?", a.mealTicket) {
                    update(a.copy(mealTicket = it))
                }
                if (InterviewLogic.dailyFoodMonthly(a) > 0) {
                    Hint(
                        "Comida de verdade: cerca de " +
                            "${Money.formatBrl(InterviewLogic.dailyFoodMonthly(a))} " +
                            "por mês."
                    )
                }
            } else if (a.dailyFoodWhere.isNotBlank()) {
                MoneyField(
                    "Quanto sai por dia só de comida de verdade?",
                    a.dailyFoodCost
                ) { update(a.copy(dailyFoodCost = it)) }
                Text(
                    "Estimativa dos ingredientes por dia. Como você " +
                        "cozinha, esse valor já está dentro da feira — " +
                        "não conto duas vezes.",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                if (InterviewLogic.dailyFoodMonthly(a) > 0) {
                    Hint(
                        "Isso dá cerca de " +
                            "${Money.formatBrl(InterviewLogic.dailyFoodMonthly(a))} " +
                            "por mês em comida de verdade."
                    )
                }
            }
        }
        Step.Fair -> {
            Ask(
                "Você faz feira ou mercado pra casa?",
                "Feira livre, mercadinho, atacadão — aquela compra " +
                    "que enche a geladeira. Se quem faz é outra " +
                    "pessoa, toca em \"Não faço\" e seguimos."
            )
            YesNoRow(
                yesLabel = "Faço feira/mercado",
                noLabel = "Não faço",
                onTap = onTap,
                onYes = {
                        if (a.fairFrequency == "nao" ||
                            a.fairFrequency.isBlank()
                        ) {
                            update(a.copy(fairFrequency = "semanal"))
                        }
                    },
                onNo = onNo
            )
            if (a.fairFrequency.isNotBlank() && a.fairFrequency != "nao") {
                Text("Com que frequência?", color = AtlasTextPrimary)
                ChoiceChips(
                    listOf(
                        "semanal" to "Toda semana",
                        "quinzenal" to "A cada 15 dias",
                        "mensal" to "Uma vez por mês"
                    ),
                    selected = a.fairFrequency,
                    onTap = onTap,
                    onSelect = { update(a.copy(fairFrequency = it)) }
                )
                MoneyField("Quanto gasta por vez?", a.fairAmount) {
                    update(a.copy(fairAmount = it))
                }
                Text("Onde você compra?", color = AtlasTextPrimary)
                ChoiceChips(
                    listOf(
                        "feira livre" to "Feira livre",
                        "mercado" to "Mercado",
                        "atacadão" to "Atacadão",
                        "misto" to "Um pouco de cada"
                    ),
                    selected = a.fairWhere,
                    onTap = onTap,
                    onSelect = { update(a.copy(fairWhere = it)) }
                )
                Text("Quem faz as compras da casa?", color = AtlasTextPrimary)
                ChoiceChips(
                    listOf(
                        "eu" to "Eu pago tudo",
                        "dividimos" to "Dividimos",
                        "outra pessoa" to "Outra pessoa paga"
                    ),
                    selected = a.fairWho,
                    onTap = onTap,
                    onSelect = { update(a.copy(fairWho = it)) }
                )
                if (a.fairWho == "dividimos" || a.fairWho == "outra pessoa") {
                    MoneyField(
                        "Quanto sai do seu bolso por vez?",
                        a.fairMyShare
                    ) { update(a.copy(fairMyShare = it)) }
                }
                if (InterviewLogic.fairMonthly(a) > 0) {
                    Hint(
                        "Feira/mercado: cerca de " +
                            "${Money.formatBrl(InterviewLogic.fairMonthly(a))} " +
                            "por mês do seu bolso." +
                            InterviewFlow.incomeShareHint(
                                InterviewLogic.fairMonthly(a), a
                            )
                    )
                }
            }
        }
        Step.SnacksDelivery -> {
            Ask(
                "E o lanche, o iFood da preguiça?",
                "Todo mundo tem um dia de pedir comida pronta. " +
                    "Se você não gasta com isso, fala não sem " +
                    "vergonha — ponto pra você."
            )
            var spends by remember {
                mutableStateOf(
                    a.deliveryTimesPerWeek > 0 || a.snacksMonthly > 0
                )
            }
            YesNoRow(
                yesLabel = "Gasto sim",
                noLabel = "Não gasto com isso",
                onTap = onTap,
                onYes = { spends = true },
                onNo = onNo
            )
            if (spends) {
                Text(
                    "Quantas vezes por semana pede delivery?",
                    color = AtlasTextPrimary
                )
                ChoiceChips(
                    listOf(
                        "0" to "Nunca peço", "1" to "1x", "2" to "2x",
                        "3" to "3x", "5" to "5x", "7" to "Todo dia"
                    ),
                    selected = a.deliveryTimesPerWeek.toInt().toString(),
                    onTap = onTap,
                    onSelect = {
                        update(a.copy(deliveryTimesPerWeek = it.toDouble()))
                    }
                )
                if (a.deliveryTimesPerWeek > 0) {
                    MoneyField("Quanto custa um pedido típico?", a.deliveryTicket) {
                        update(a.copy(deliveryTicket = it))
                    }
                    CheckRow(
                        label = "Quero ajuda para reduzir o delivery",
                        checked = a.reduceDelivery,
                        onTap = onTap,
                        onChecked = { update(a.copy(reduceDelivery = it)) }
                    )
                }
                MoneyField(
                    "Lanches fora do delivery, por mês",
                    a.snacksMonthly
                ) { update(a.copy(snacksMonthly = it)) }
                val total = InterviewLogic.deliveryMonthly(a) + a.snacksMonthly
                if (total > 0) {
                    Hint(
                        "Lanche + delivery: cerca de " +
                            "${Money.formatBrl(total)} por mês." +
                            InterviewFlow.incomeShareHint(total, a)
                    )
                }
            }
        }
        Step.Transport -> {
            Ask(
                "Como você vai e volta todo dia?",
                "Ônibus, moto, carro, aplicativo ou na sola do " +
                    "sapato. Transporte é daqueles gastos que somem " +
                    "sem a gente perceber."
            )
            ChoiceChips(
                listOf(
                    "Ônibus" to "Ônibus / transporte público",
                    "Moto" to "Moto",
                    "Carro" to "Carro",
                    "Aplicativo" to "Aplicativo (Uber etc.)",
                    "A pé/bike" to "A pé / bicicleta (não gasto)"
                ),
                selected = a.transportMode,
                onTap = onTap,
                    onSelect = { mode ->
                    update(
                        a.copy(
                            transportMode = mode,
                            transport = if (mode == "A pé/bike") 0.0
                            else a.transport,
                            transportPerDay = if (mode == "A pé/bike") 0.0
                            else a.transportPerDay,
                            fuelMonthly = if (mode == "A pé/bike") 0.0
                            else a.fuelMonthly
                        )
                    )
                }
            )
            when (a.transportMode) {
                "Ônibus", "Aplicativo" -> {
                    MoneyField("Quanto gasta por dia?", a.transportPerDay) {
                        update(a.copy(transportPerDay = it))
                    }
                    NumberField(
                        "Quantos dias por semana?",
                        a.transportDaysPerWeek
                    ) { update(a.copy(transportDaysPerWeek = it)) }
                }
                "Moto", "Carro" -> {
                    MoneyField("Combustível por mês", a.fuelMonthly) {
                        update(a.copy(fuelMonthly = it))
                    }
                    MoneyField(
                        "Manutenção média por mês (óleo, pneu...)",
                        a.vehicleMaintenanceMonthly
                    ) { update(a.copy(vehicleMaintenanceMonthly = it)) }
                }
                "A pé/bike" -> Hint("Ótimo: transporte zero no orçamento.")
                else -> MoneyField(
                    "Transporte por mês (estimativa)",
                    a.transport
                ) { update(a.copy(transport = it)) }
            }
            if (InterviewLogic.transportMonthly(a) > 0) {
                Hint(
                    "Transporte: cerca de " +
                        "${Money.formatBrl(InterviewLogic.transportMonthly(a))} " +
                        "por mês." +
                        InterviewFlow.incomeShareHint(
                            InterviewLogic.transportMonthly(a), a
                        )
                )
            }
        }
        Step.Habit -> {
            Ask(
                "Tem algum hábito que pesa no bolso?",
                "Cigarro, bebida, aposta, compra por impulso... " +
                    "Sem julgamento, de verdade: consultor bom não " +
                    "briga com você, só mostra o tamanho. Se não " +
                    "tem nenhum, toca em \"Não tenho\"."
            )
            YesNoRow(
                yesLabel = "Tenho algum",
                noLabel = "Não tenho",
                onTap = onTap,
                onYes = { /* mostra a lista de hábitos abaixo */ },
                onNo = onNo
            )
            InterviewAnswers.HABITS
                .filter { it.first != "assinaturas" }
                .forEach { (key, label) ->
                    CheckRow(
                        label = label,
                        checked = key in pickedHabits,
                        onTap = onTap,
                        onChecked = { checked ->
                            onPickedHabits(
                                if (checked) pickedHabits + key
                                else pickedHabits - key
                            )
                            if (!checked) {
                                update(
                                    when (key) {
                                        "cigarro" -> a.copy(smokingMonthly = 0.0)
                                        "bebida" -> a.copy(alcoholMonthly = 0.0)
                                        "apostas" -> a.copy(bettingMonthly = 0.0)
                                        else -> a.copy(impulseMonthly = 0.0)
                                    }
                                )
                            }
                        }
                    )
                    if (key in pickedHabits) {
                        MoneyField(
                            "Quanto gasta com ${label.lowercase()} por mês?",
                            a.habitMonthly(key)
                        ) { value ->
                            update(
                                when (key) {
                                    "cigarro" -> a.copy(smokingMonthly = value)
                                    "bebida" -> a.copy(alcoholMonthly = value)
                                    "apostas" -> a.copy(bettingMonthly = value)
                                    else -> a.copy(impulseMonthly = value)
                                }
                            )
                        }
                        CheckRow(
                            label = "Quero ajuda para reduzir",
                            checked = key in a.reduceHabits,
                            onTap = onTap,
                        onChecked = { checked ->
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
                    }
                }
        }
        Step.Card -> {
            Ask(
                "Você tem cartão de crédito?",
                "Se tem, me conta a real: ele já está gasto? " +
                    "Quero saber seu limite livre de verdade, não o " +
                    "número bonito do aplicativo do banco."
            )
            YesNoRow(
                yesLabel = "Tenho cartão",
                noLabel = "Não tenho",
                onTap = onTap,
                onYes = { update(a.copy(hasCard = true)) },
                onNo = onNo
            )
            if (a.hasCard) {
                MoneyField("Limite total", a.cardLimit) {
                    update(a.copy(cardLimit = it))
                }
                MoneyField("Quanto da fatura já foi gasto?", a.cardInvoice) {
                    update(a.copy(cardInvoice = it))
                }
                MoneyField(
                    "Parcelas futuras já comprometidas (total)",
                    a.cardFutureInstallmentsTotal
                ) { update(a.copy(cardFutureInstallmentsTotal = it)) }
                if (a.cardFutureInstallmentsTotal > 0) {
                    NumberField(
                        "Em quantas parcelas?",
                        a.cardFutureInstallmentsCount.toDouble()
                    ) {
                        update(
                            a.copy(
                                cardFutureInstallmentsCount =
                                    it.toInt().coerceAtLeast(0)
                            )
                        )
                    }
                }
                DayField("Dia que a fatura fecha", a.cardClosingDay) {
                    update(a.copy(cardClosingDay = it))
                }
                DayField("Dia que a fatura vence", a.cardDueDay) {
                    update(a.copy(cardDueDay = it))
                }
                if (a.cardLimit > 0) {
                    Hint(
                        "Livre de verdade: " + Money.formatBrl(
                            maxOf(
                                0.0,
                                a.cardLimit - a.cardInvoice -
                                    a.cardFutureInstallmentsTotal
                            )
                        )
                    )
                }
            }
        }
        Step.Debt -> {
            Ask(
                "E dívida, você tem alguma?",
                "Empréstimo, fiado, parcelamento fora do cartão. " +
                    "Sem vergonha: saber o tamanho exato é o " +
                    "primeiro passo pra sair dela."
            )
            var hasDebt by remember { mutableStateOf(a.debtTotal > 0) }
            YesNoRow(
                yesLabel = "Tenho dívida",
                noLabel = "Não tenho",
                onTap = onTap,
                onYes = { hasDebt = true },
                onNo = onNo
            )
            if (hasDebt) {
                MoneyField("Quanto você deve no total?", a.debtTotal) {
                    update(a.copy(debtTotal = it))
                }
                MoneyField("Quanto paga por mês?", a.debtMonthlyPayment) {
                    update(a.copy(debtMonthlyPayment = it))
                }
            }
        }
        Step.Goal -> {
            Ask(
                "Tem alguma conquista no seu radar?",
                "Uma moto, um celular, uma viagem, sair do " +
                    "aluguel... Se ainda não tem, toca em \"Ainda " +
                    "não\" — a gente descobre junto depois."
            )
            YesNoRow(
                yesLabel = "Tenho uma meta",
                noLabel = "Ainda não",
                onTap = onTap,
                onYes = { update(a.copy(hasGoal = true)) },
                onNo = onNo
            )
            if (a.hasGoal) {
                OutlinedTextField(
                    value = a.goalName,
                    onValueChange = { update(a.copy(goalName = it)) },
                    label = { Text("Qual é a meta? (moto, celular, viagem...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                MoneyField("Quanto ela custa?", a.goalTarget) {
                    update(a.copy(goalTarget = it))
                }
                MoneyField("Já guardou algum dinheiro para ela?", a.goalSaved) {
                    update(a.copy(goalSaved = it))
                }
            }
        }
        Step.GoalPath -> {
            Ask(
                "Como você quer conseguir ${a.goalName.ifBlank { "sua meta" }}?",
                "Juntar à vista, financiar, consórcio: cada " +
                    "caminho tem um preço escondido diferente. Eu " +
                    "monto as contas do seu — sem inventar taxa."
            )
            ChoiceChips(
                listOf(
                    "a_vista" to "Juntar e comprar à vista",
                    "financiamento" to "Financiamento",
                    "consorcio" to "Consórcio",
                    "cartao" to "Parcelado no cartão",
                    "vender" to "Vender algo para ajudar",
                    "renda_extra" to "Com renda extra / bicos",
                    "nao_sei" to "Ainda não sei"
                ),
                selected = a.goalPath,
                onTap = onTap,
                    onSelect = { update(a.copy(goalPath = it)) }
            )
            MoneyField(
                "Quanto você consegue guardar por mês para ela?",
                a.goalMonthlySaving
            ) { update(a.copy(goalMonthlySaving = it)) }
            when (a.goalPath) {
                "financiamento", "consorcio", "cartao" -> {
                    MoneyField(
                        "Entrada que quer dar (além do já guardado)",
                        a.goalDownPayment
                    ) { update(a.copy(goalDownPayment = it)) }
                    NumberField(
                        "Em quantos meses/parcelas?",
                        a.goalInstallmentMonths.toDouble()
                    ) {
                        update(
                            a.copy(
                                goalInstallmentMonths =
                                    it.toInt().coerceAtLeast(0)
                            )
                        )
                    }
                    if (a.goalPath != "cartao") {
                        NumberField(
                            if (a.goalPath == "financiamento") {
                                "Taxa estimada % ao mês (se souber; pode deixar 0)"
                            } else {
                                "Taxa de administração total % (se souber; pode deixar 0)"
                            },
                            a.goalRatePercent
                        ) { update(a.copy(goalRatePercent = it)) }
                        Text(
                            "Taxa é estimativa sua, ajustável depois. " +
                                "Deixando 0, eu mostro a conta sem juros.",
                            color = AtlasTextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                else -> {
                    Text("Em quanto tempo quer atingir?", color = AtlasTextPrimary)
                    ChoiceChips(
                        listOf(
                            "3" to "3 meses", "6" to "6 meses",
                            "12" to "1 ano", "24" to "2 anos"
                        ),
                        selected = a.goalMonths.toString(),
                        onTap = onTap,
                    onSelect = {
                            update(a.copy(goalMonths = it.toInt()))
                        }
                    )
                }
            }
            InterviewLogic.goalPathPlan(a)?.let { plan ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = AtlasCardElevated
                    )
                ) {
                    Text(
                        plan.summary,
                        Modifier.padding(14.dp),
                        color = AtlasTextPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        Step.Objective -> {
            Ask(
                "Antes dos números: o que você quer conquistar?",
                "Pensa no que te tira o sono ou no sonho que você " +
                    "adiou. É pra isso que seu dinheiro devia trabalhar " +
                    "— o resto da conversa serve a esse objetivo."
            )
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
                onTap = onTap,
                    onSelect = { update(a.copy(improveFocus = it)) }
            )
            Text(
                "E hoje, como você se sente com seu dinheiro?",
                color = AtlasTextPrimary
            )
            ChoiceChips(
                listOf(
                    "apertado" to "Apertado 😖",
                    "ok" to "Mais ou menos 😐",
                    "sobrando" to "Sobrando 😌"
                ),
                selected = a.feeling,
                onTap = onTap,
                    onSelect = { update(a.copy(feeling = it)) }
            )
        }
        Step.OptionalGate -> {
            Ask(
                "Quer que eu te conheça melhor?",
                "O essencial eu já entendi. Se topar, são mais " +
                    "umas perguntas rápidas — contas, assinaturas, " +
                    "fim de semana, reserva — e meu retrato fica " +
                    "cirúrgico. Se não, sem problema: a gente vê " +
                    "seu retrato agora e completa depois, aos poucos."
            )
            Button(
                onClick = { onOptional(true) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AtlasGreen, contentColor = AtlasBlack
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(
                    "Quero, vamos lá",
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedButton(
                onClick = { onOptional(false) },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Agora não, ver meu retrato") }
        }
        Step.BillsDetail -> {
            Ask(
                "Quais contas da casa caem no seu nome?",
                "Água, luz, internet, celular — marca só as suas. " +
                    "Se nenhuma é sua, toca em \"Não pago nenhuma\" " +
                    "e a gente segue."
            )
            OutlinedButton(
                onClick = { onTap(); onNo() },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Não pago nenhuma", fontWeight = FontWeight.Bold) }
            listOf(
                "agua" to "Água", "luz" to "Luz",
                "internet" to "Internet", "celular" to "Celular"
            ).forEach { (key, label) ->
                CheckRow(
                    label = label,
                    checked = key in pickedBills,
                    onTap = onTap,
                        onChecked = { checked ->
                        onPickedBills(
                            if (checked) pickedBills + key
                            else pickedBills - key
                        )
                        if (!checked) {
                            update(
                                when (key) {
                                    "agua" -> a.copy(waterBill = 0.0)
                                    "luz" -> a.copy(energyBill = 0.0)
                                    "internet" -> a.copy(internetBill = 0.0)
                                    else -> a.copy(phoneBill = 0.0)
                                }
                            )
                        }
                    }
                )
                if (key in pickedBills) {
                    MoneyField(
                        "$label por mês",
                        when (key) {
                            "agua" -> a.waterBill
                            "luz" -> a.energyBill
                            "internet" -> a.internetBill
                            else -> a.phoneBill
                        }
                    ) { value ->
                        update(
                            when (key) {
                                "agua" -> a.copy(waterBill = value)
                                "luz" -> a.copy(energyBill = value)
                                "internet" -> a.copy(internetBill = value)
                                else -> a.copy(phoneBill = value)
                            }
                        )
                    }
                }
            }
        }
        Step.Subscriptions -> {
            Ask(
                "Tem assinatura pingando todo mês?",
                "Streaming, música, aplicativo esquecido... " +
                    "Aquele débito que você só lembra quando vê o extrato."
            )
            var paysSubs by remember {
                mutableStateOf(a.subscriptionsMonthly > 0)
            }
            YesNoRow(
                yesLabel = "Pago assinaturas",
                noLabel = "Não pago",
                onTap = onTap,
                onYes = { paysSubs = true },
                onNo = onNo
            )
            if (paysSubs) {
                MoneyField(
                    "Assinaturas por mês (soma tudo)",
                    a.subscriptionsMonthly
                ) { update(a.copy(subscriptionsMonthly = it)) }
            }
        }
        Step.Weekend -> {
            Ask(
                "Num fim de semana normal, quanto sai?",
                "Rolê, lanche, transporte do lazer — sem contar " +
                    "o que você já me contou nos hábitos."
            )
            var spendsWeekend by remember {
                mutableStateOf(a.weekendSpend > 0)
            }
            YesNoRow(
                yesLabel = "Gasto no fim de semana",
                noLabel = "Não gasto",
                onTap = onTap,
                onYes = { spendsWeekend = true },
                onNo = onNo
            )
            if (spendsWeekend) {
                MoneyField("Por fim de semana", a.weekendSpend) {
                    update(a.copy(weekendSpend = it))
                }
                Hint(
                    "Isso dá cerca de " +
                        "${Money.formatBrl(InterviewLogic.weekendMonthly(a))} " +
                        "por mês."
                )
            }
        }
        Step.PersonalCare -> {
            Ask(
                "E pra cuidar de você, sai quanto?",
                "Barbeiro, salão, higiene, remédio — o básico pra " +
                    "se sentir bem. Se não sai nada, fala não."
            )
            var hasCare by remember {
                mutableStateOf(
                    a.personalCareMonthly > 0 || a.medicineMonthly > 0
                )
            }
            YesNoRow(
                yesLabel = "Sai sim",
                noLabel = "Não gasto com isso",
                onTap = onTap,
                onYes = { hasCare = true },
                onNo = onNo
            )
            if (hasCare) {
            MoneyField(
                "Barbeiro, higiene, cuidados",
                a.personalCareMonthly
            ) { update(a.copy(personalCareMonthly = it)) }
            MoneyField("Remédios / saúde", a.medicineMonthly) {
                update(a.copy(medicineMonthly = it))
            }
            }
        }
        Step.FamilyChurch -> {
            Ask(
                "Você ajuda alguém todo mês?",
                "Família, presentes, igreja, dízimo — só se fizer " +
                    "sentido pra você. Se não ajuda, fala não sem culpa."
            )
            var helps by remember {
                mutableStateOf(a.familyHelpMonthly > 0 || a.churchMonthly > 0)
            }
            YesNoRow(
                yesLabel = "Ajudo sim",
                noLabel = "Não ajudo",
                onTap = onTap,
                onYes = { helps = true },
                onNo = onNo
            )
            if (helps) {
            MoneyField("Ajuda à família / presentes por mês", a.familyHelpMonthly) {
                update(a.copy(familyHelpMonthly = it))
            }
            MoneyField("Igreja / dízimo por mês", a.churchMonthly) {
                update(a.copy(churchMonthly = it))
            }
            }
        }
        Step.Clothes -> {
            Ask(
                "Roupa e calçado: você compra com que frequência?",
                "Tem gente que compra todo mês, tem gente que só " +
                    "no aniversário. Sem resposta errada."
            )
            var buysClothes by remember {
                mutableStateOf(a.clothesTimesPerYear > 0)
            }
            YesNoRow(
                yesLabel = "Compro de vez em quando",
                noLabel = "Quase nunca",
                onTap = onTap,
                onYes = {
                        buysClothes = true
                        if (a.clothesTimesPerYear == 0.0) {
                            update(a.copy(clothesTimesPerYear = 4.0))
                        }
                    },
                onNo = onNo
            )
            if (buysClothes) {
                NumberField(
                    "Quantas vezes por ano?",
                    a.clothesTimesPerYear
                ) { update(a.copy(clothesTimesPerYear = it)) }
                MoneyField("Quanto gasta por vez?", a.clothesTicket) {
                    update(a.copy(clothesTicket = it))
                }
                if (InterviewLogic.clothesMonthly(a) > 0) {
                    Hint(
                        "Cerca de " +
                            "${Money.formatBrl(InterviewLogic.clothesMonthly(a))} " +
                            "por mês."
                    )
                }
            }
        }
        Step.KidsPets -> {
            Ask(
                "Tem filho ou pet dependendo de você?",
                "Quem tem sabe: é um gasto que não negocia. " +
                    "Se não tem, toca em \"Não tenho\"."
            )
            YesNoRow(
                yesLabel = "Tenho",
                noLabel = "Não tenho",
                onTap = onTap,
                onYes = { /* marca filhos/pets abaixo */ },
                onNo = onNo
            )
            CheckRow(
                label = "Filhos",
                checked = "filhos" in pickedKidsPets,
                onTap = onTap,
                        onChecked = { checked ->
                    onPickedKidsPets(
                        if (checked) pickedKidsPets + "filhos"
                        else pickedKidsPets - "filhos"
                    )
                    if (!checked) update(a.copy(kidsMonthly = 0.0))
                }
            )
            if ("filhos" in pickedKidsPets) {
                MoneyField("Gasto com filhos por mês", a.kidsMonthly) {
                    update(a.copy(kidsMonthly = it))
                }
            }
            CheckRow(
                label = "Pets",
                checked = "pets" in pickedKidsPets,
                onTap = onTap,
                        onChecked = { checked ->
                    onPickedKidsPets(
                        if (checked) pickedKidsPets + "pets"
                        else pickedKidsPets - "pets"
                    )
                    if (!checked) update(a.copy(petsMonthly = 0.0))
                }
            )
            if ("pets" in pickedKidsPets) {
                MoneyField("Gasto com pets por mês", a.petsMonthly) {
                    update(a.copy(petsMonthly = it))
                }
            }
        }
        Step.WorkUnexpected -> {
            Ask(
                "Trabalhar te custa alguma coisa?",
                "Uniforme, ferramenta, lanche no trabalho — e aquele " +
                    "imprevisto que sempre aparece. Se não custa, fala não."
            )
            var hasWorkCosts by remember {
                mutableStateOf(
                    a.workCostsMonthly > 0 || a.unexpectedMonthly > 0
                )
            }
            YesNoRow(
                yesLabel = "Custa sim",
                noLabel = "Não gasto com isso",
                onTap = onTap,
                onYes = { hasWorkCosts = true },
                onNo = onNo
            )
            if (hasWorkCosts) {
            MoneyField("Custos para trabalhar por mês", a.workCostsMonthly) {
                update(a.copy(workCostsMonthly = it))
            }
            MoneyField("Imprevistos por mês (média)", a.unexpectedMonthly) {
                update(a.copy(unexpectedMonthly = it))
            }
            }
        }
        Step.Emergency -> {
            Ask(
                "Se der um imprevisto amanhã, você se segura?",
                "Algum dinheiro guardado pra emergência. Pode " +
                    "ser zero, sem problema — é pra isso que a " +
                    "gente vai montar um plano."
            )
            var hasReserve by remember {
                mutableStateOf(a.emergencySaved > 0)
            }
            YesNoRow(
                yesLabel = "Tenho guardado",
                noLabel = "Ainda não",
                onTap = onTap,
                onYes = { hasReserve = true },
                onNo = onNo
            )
            if (hasReserve) {
                MoneyField("Reserva guardada hoje", a.emergencySaved) {
                    update(a.copy(emergencySaved = it))
                }
            }
        }
        Step.Portrait -> PortraitStep(
            answers = a,
            welcome = welcome,
            aiConfigured = aiConfigured,
            applyBudgets = applyBudgets,
            onApplyBudgets = onApplyBudgets,
            applyGoal = applyGoal,
            onApplyGoal = onApplyGoal,
            onOpenSettings = onOpenSettings
        )
    }
}

@Composable
private fun AiStatusCard(aiConfigured: Boolean, onOpenSettings: () -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                if (aiConfigured) {
                    "🤖 IA do Atlas: ligada"
                } else {
                    "🤖 IA do Atlas: desligada (opcional)"
                },
                color = if (aiConfigured) AtlasGreen else AtlasTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (aiConfigured) {
                    "No fim da entrevista eu comento seu retrato e o " +
                        "caminho da sua meta em linguagem humana, e você " +
                        "pode me perguntar qualquer coisa na aba IA."
                } else {
                    "Sem IA, tudo já funciona com as regras do app. " +
                        "Com a IA ligada, eu comento seu retrato, " +
                        "sugiro o melhor caminho para sua meta e " +
                        "respondo dúvidas sobre seus gastos. É grátis: " +
                        "1) crie uma chave em console.groq.com/keys; " +
                        "2) cole a chave só nas Configurações do app " +
                        "(nunca mande por chat); 3) ela fica criptografada " +
                        "neste aparelho."
                },
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            if (!aiConfigured) {
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Colar minha chave nas Configurações") }
            }
        }
    }
}

@Composable
private fun PortraitStep(
    answers: InterviewAnswers,
    welcome: String,
    aiConfigured: Boolean,
    applyBudgets: Boolean,
    onApplyBudgets: (Boolean) -> Unit,
    applyGoal: Boolean,
    onApplyGoal: (Boolean) -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = InterviewLogic.portrait(answers)
    val context = LocalContext.current
    var hideValues by remember { mutableStateOf(true) }
    Ask(
        if (answers.preferredName.isNotBlank()) {
            "Seu retrato financeiro, ${answers.preferredName}"
        } else {
            "Seu retrato financeiro"
        },
        "Com base no que você me contou. Ao entrar, eu já deixo o " +
            "app montado com isso: planilha, contas recorrentes, " +
            "orçamentos e meta — sem você digitar tudo de novo."
    )
    if (welcome.isNotBlank()) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = AtlasCardElevated)
        ) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    if (aiConfigured) "🤖 A IA comentou seu retrato"
                    else "Resumo do Atlas (sem IA)",
                    color = AtlasGreen,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    welcome,
                    color = AtlasTextPrimary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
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
            if (p.income <= 0) {
                Text(
                    "Você pulou a parte da renda, então ainda não " +
                        "consigo montar o retrato completo. Sem " +
                        "problema: conforme lançar receitas e gastos, " +
                        "eu vou entendendo seu mês. Dá para completar " +
                        "depois em Configurações → Meu perfil financeiro.",
                    color = AtlasTextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            PortraitRow("Entra por mês", p.income, null, AtlasGreen)
            PortraitRow(
                "Essencial (moradia, contas, transporte, feira)",
                p.essential,
                InterviewLogic.percentLabel(p.essentialPercent), AtlasCyan
            )
            if (p.fair > 0) {
                PortraitRow(
                    "  Feira/mercado", p.fair,
                    InterviewLogic.percentLabel(p.fairPercent),
                    AtlasTextSecondary
                )
            }
            if (p.dailyFood > 0) {
                PortraitRow(
                    "Comida de verdade", p.dailyFood,
                    InterviewLogic.percentLabel(p.dailyFoodPercent),
                    AtlasCyan
                )
            }
            if (p.snacksDelivery > 0) {
                PortraitRow(
                    "Lanche + delivery", p.snacksDelivery,
                    InterviewLogic.percentLabel(p.snacksDeliveryPercent),
                    AtlasViolet
                )
            }
            if (p.habits > 0) {
                PortraitRow(
                    "Hábitos", p.habits,
                    InterviewLogic.percentLabel(p.habitsPercent), AtlasViolet
                )
            }
            if (p.lifestyle > 0) {
                PortraitRow(
                    "Dia a dia (cuidados, lazer, família...)",
                    p.lifestyle,
                    InterviewLogic.percentLabel(p.lifestylePercent),
                    AtlasViolet
                )
            }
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
            Text(
                "Já mapeamos ${InterviewLogic.mappedPercent(answers)}% " +
                    "dos seus gastos. O resto eu aprendo com o uso, " +
                    "uma pergunta de cada vez no check-in do mês.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCardElevated)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Gostou do retrato? Compartilha",
                color = AtlasTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Por padrão os valores vão ocultos, só os " +
                    "percentuais. Você escolhe se quer mostrar.",
                color = AtlasTextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Ocultar valores",
                    color = AtlasTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = hideValues,
                    onCheckedChange = { hideValues = it }
                )
            }
            Button(
                onClick = {
                    shareText(
                        context,
                        ShareText.portraitShare(answers, hideValues)
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AtlasGreen, contentColor = AtlasBlack
                ),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Compartilhar meu retrato", fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { shareText(context, ShareText.INVITE_TEXT) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Indicar o Atlas pra um amigo") }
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

    AiStatusCard(aiConfigured, onOpenSettings)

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
            CheckRow(
                label = "Criar orçamentos por categoria a partir das respostas" +
                    if (answers.reduceDelivery || answers.reduceHabits.isNotEmpty()) {
                        " (com teto menor no que você quer reduzir)"
                    } else {
                        ""
                    },
                checked = applyBudgets,
                onChecked = onApplyBudgets
            )
            CheckRow(
                label = "Criar minha meta e a reserva de emergência",
                checked = applyGoal,
                onChecked = onApplyGoal
            )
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

/** Compartilha texto pelo Android, para onde a pessoa quiser. */
private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(intent, "Compartilhar")
        )
    }
}

/**
 * Pergunta lida em voz alta: texto de conversa, não o texto curto
 * da tela. Começa reagindo à resposta anterior e termina dizendo
 * como responder — inclusive que "não" é resposta completa.
 */
private fun spokenPrompt(
    step: Step,
    a: InterviewAnswers,
    complement: Boolean
): String {
    val reaction = InterviewFlow.reactionFor(step, a)
    val question = when (step) {
        Step.Welcome -> if (complement) {
            "Vamos completar seu perfil? São só umas perguntas " +
                "novas, rapidinho, e eu já te mostro o retrato " +
                "atualizado."
        } else {
            "Oi, eu sou o Atlas. Sou o assistente financeiro que " +
                "te conhece por conversa, sabe quanto você tem e " +
                "quanto falta entrar, e guarda seus dados só no " +
                "seu celular. Vou te fazer poucas perguntas, uma " +
                "de cada vez. Pode responder tocando na tela, ou " +
                "falando no microfone."
        }
        Step.Objective ->
            "Antes dos números, me conta: o que você quer " +
                "conquistar? O que te tira o sono, ou o sonho que " +
                "você adiou? Escolhe na tela a opção que mais " +
                "parece com você."
        Step.Income ->
            "De onde vem seu dinheiro? Salário, bico, benefício, " +
                "ajuda da família, vale tudo. Escolhe na tela e me " +
                "diz quanto entra por mês, mais ou menos."
        Step.Vouchers ->
            "Junto disso, vem algum vale? Vale alimentação, ou " +
                "vale transporte? Se não recebe, é só falar não, " +
                "que a gente segue."
        Step.ReceivedBalance ->
            "Agora me conta o que já caiu na sua mão neste mês, " +
                "e quanto você tem hoje, mais ou menos. Assim eu " +
                "sei o que já é seu, e o que ainda falta entrar."
        Step.Housing ->
            "E a casa, você mora sozinho? Se mora, quanto é o " +
                "aluguel? Se divide com alguém, me diz só a sua " +
                "parte. Se não paga moradia, fala não."
        Step.DailyFood ->
            "Num dia normal, como você come? Comida de verdade, " +
                "tá? Marmita, prato feito, restaurante, ou comida " +
                "de casa. Lanche e delivery a gente separa já já."
        Step.Fair ->
            "Você faz feira, ou mercado, pra casa? Se faz, com " +
                "que frequência, e quanto gasta por vez? Se quem " +
                "faz é outra pessoa, fala não faço."
        Step.SnacksDelivery ->
            "E o lanche, o iFood da preguiça? Você gasta com " +
                "isso? Se não gasta, fala não gasto, sem vergonha, " +
                "que eu já sigo pra próxima."
        Step.Transport ->
            "Como você vai e volta todo dia? Ônibus, moto, " +
                "carro, aplicativo, ou a pé? E quanto isso te " +
                "custa, mais ou menos?"
        Step.Habit ->
            "Agora uma pergunta sem julgamento, prometo. Tem " +
                "algum hábito que pesa no seu bolso? Cigarro, " +
                "bebida, aposta, compra por impulso? Se não tem " +
                "nenhum, fala não tenho."
        Step.Card ->
            "Você tem cartão de crédito? Se tem, me conta a " +
                "real: ele já está gasto? Quanto do limite já " +
                "foi? Se não tem cartão, fala não tenho."
        Step.Debt ->
            "E dívida, você tem alguma? Empréstimo, fiado, " +
                "parcelamento fora do cartão. Se não deve nada, " +
                "fala não tenho, que é uma ótima notícia."
        Step.Goal ->
            "Tem alguma conquista no seu radar? Uma moto, um " +
                "celular, uma viagem, sair do aluguel? Se ainda " +
                "não tem, fala ainda não, sem problema."
        Step.GoalPath ->
            "E como você imagina conseguir isso? Juntando pra " +
                "comprar à vista, financiamento, consórcio, ou " +
                "outro jeito? Cada caminho tem um preço escondido, " +
                "e eu monto as contas pra você."
        Step.OptionalGate ->
            "Pronto, o essencial eu já entendi. Quer que eu te " +
                "conheça melhor, com mais umas perguntas rápidas? " +
                "Ou prefere ver seu retrato agora? Pode falar sim, " +
                "ou não."
        Step.BillsDetail ->
            "Quais contas da casa caem no seu nome? Água, luz, " +
                "internet, celular. Se nenhuma é sua, fala não " +
                "pago nenhuma."
        Step.Subscriptions ->
            "Tem assinatura pingando todo mês? Streaming, " +
                "música, aplicativo esquecido. Se não paga nada " +
                "disso, fala não pago."
        Step.Weekend ->
            "Num fim de semana normal, quanto sai do seu bolso? " +
                "Rolê, lanche, transporte do lazer. Se não gasta, " +
                "fala não gasto."
        Step.PersonalCare ->
            "E pra cuidar de você, sai quanto? Barbeiro, salão, " +
                "higiene, remédio. Se não sai nada, fala não gasto."
        Step.FamilyChurch ->
            "Você ajuda alguém todo mês? Família, presentes, " +
                "igreja. Se não ajuda, fala não ajudo, sem culpa."
        Step.Clothes ->
            "Roupa e calçado, você compra com que frequência? " +
                "Se quase nunca compra, fala não."
        Step.KidsPets ->
            "Tem filho, ou pet, dependendo de você? Se não tem, " +
                "fala não tenho."
        Step.WorkUnexpected ->
            "Trabalhar te custa alguma coisa? Uniforme, " +
                "ferramenta, lanche no trabalho. Se não custa, " +
                "fala não gasto."
        Step.Emergency ->
            "Última pergunta. Se der um imprevisto amanhã, você " +
                "tem algum dinheiro guardado pra se segurar? Se " +
                "ainda não tem, fala ainda não, que a gente monta " +
                "esse plano juntos."
        Step.Portrait -> "Seu retrato financeiro ficou pronto."
    }
    return listOf(reaction, question)
        .filter { it.isNotBlank() }
        .joinToString(" ")
}

/** O que a resposta falada vai preencher, para confirmar na tela. */
private fun describeSpoken(step: Step, heard: SpokenAnswer): String {
    val amount = heard.amount
    return when {
        heard.yes == false ->
            "Entendi como NÃO nesta pergunta: a categoria fica zerada " +
                "e a gente segue para a próxima."
        heard.livesAlone != null && step == Step.Housing ->
            if (heard.livesAlone) "Entendi: você mora sozinho."
            else "Entendi: você divide a casa."
        amount != null && amount > 0 ->
            "Entendi o valor ${Money.formatBrl(amount)} para esta pergunta."
        heard.yes == true -> "Entendi como SIM nesta pergunta."
        else -> "Não entendi direito. Você pode corrigir nos botões " +
            "ou tentar falar de novo."
    }
}
