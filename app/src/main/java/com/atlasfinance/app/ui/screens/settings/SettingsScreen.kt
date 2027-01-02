package com.atlasfinance.app.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.ui.theme.*
import com.atlasfinance.app.util.AtlasSpeaker
import com.atlasfinance.app.util.PremiumPlan
import com.atlasfinance.app.util.ShareText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenSpreadsheet: () -> Unit = {},
    onOpenInterview: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel()
) {
    val apiKey by viewModel.apiKey.collectAsState()
    val apiBaseUrl by viewModel.apiBaseUrl.collectAsState()
    val aiModel by viewModel.aiModel.collectAsState()
    val notifEnabled by viewModel.notificationEnabled.collectAsState()
    val billReminders by viewModel.billRemindersEnabled.collectAsState()
    val autoCategorize by viewModel.autoCategorizeEnabled.collectAsState()
    val autoWeeklyReport by viewModel.autoWeeklyReportEnabled.collectAsState()
    val proactiveAlerts by viewModel.proactiveAlertsEnabled.collectAsState()
    val agentCharges by viewModel.agentChargesEnabled.collectAsState()
    val agentFuture by viewModel.agentFutureEnabled.collectAsState()
    val agentPattern by viewModel.agentPatternEnabled.collectAsState()
    val monthClose by viewModel.monthCloseEnabled.collectAsState()
    val simpleMode by viewModel.simpleMode.collectAsState()
    val voiceInterview by viewModel.voiceInterviewEnabled.collectAsState()
    val ttsVoiceName by viewModel.ttsVoiceName.collectAsState()
    val premiumInterest by viewModel.premiumInterest.collectAsState()
    val initialBalance by viewModel.initialBalance.collectAsState()
    var balanceInput by remember { mutableStateOf("") }
    var voiceOptions by remember {
        mutableStateOf<List<AtlasSpeaker.VoiceOption>>(emptyList())
    }
    var keyInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var modelInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val speaker = remember {
        AtlasSpeaker(context) { options -> voiceOptions = options }
    }
    DisposableEffect(Unit) {
        onDispose { speaker.shutdown() }
    }
    val listenerGranted = remember {
        NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    LaunchedEffect(apiKey) { if (keyInput.isEmpty()) keyInput = apiKey }
    LaunchedEffect(apiBaseUrl) { if (urlInput.isEmpty()) urlInput = apiBaseUrl }
    LaunchedEffect(aiModel) { if (modelInput.isEmpty()) modelInput = aiModel }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configurações", fontWeight = FontWeight.Bold) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // AI Section
            SectionHeader(Icons.Default.SmartToy, "Inteligência Artificial")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (apiKey.isNotBlank()) {
                            "🤖 IA do Atlas: ligada"
                        } else {
                            "🤖 IA do Atlas: desligada (opcional)"
                        },
                        color = if (apiKey.isNotBlank()) AtlasGreen
                        else AtlasTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Para ligar (grátis): 1) crie uma chave em " +
                            "console.groq.com/keys; 2) cole a chave no " +
                            "campo abaixo, só aqui no app; 3) toque em " +
                            "Salvar. Com a IA ligada, ela comenta seu " +
                            "retrato da entrevista, sugere o caminho da " +
                            "meta e responde dúvidas sobre seus gastos. " +
                            "Sem chave, tudo continua funcionando com as " +
                            "regras do app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    Text(
                        "O ATLAS usa a SUA chave de IA — não há chave embutida no app. " +
                                "O padrão é a Groq, que é gratuita: crie uma chave em console.groq.com/keys " +
                                "e cole SOMENTE aqui no app (nunca mande a chave por chat ou mensagem). " +
                                "A chave fica criptografada neste aparelho. " +
                                "Ao usar o chat, um resumo financeiro mínimo (saldos, fatura, dívidas e metas, " +
                                "sem descrições) é enviado ao provedor que você escolher.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("API Key") },
                        visualTransformation = if (showKey) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showKey = !showKey }) {
                                Text(if (showKey) "Ocultar" else "Mostrar", color = AtlasGreen)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors()
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("Base URL (padrão Groq)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors(),
                        placeholder = { Text("https://api.groq.com/openai/v1/") }
                    )
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        label = { Text("Modelo de IA") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors(),
                        placeholder = { Text("openai/gpt-oss-120b") }
                    )
                    Text(
                        "Outros provedores: OpenAI https://api.openai.com/v1/ • " +
                                "OpenRouter https://openrouter.ai/api/v1/ • " +
                                "Gemini https://generativelanguage.googleapis.com/v1beta/openai/ " +
                                "(troque também o modelo para um válido no provedor).",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextTertiary
                    )
                    Button(
                        onClick = {
                            viewModel.saveAiConfig(
                                key = keyInput.trim(),
                                baseUrl = urlInput.trim()
                                    .ifBlank { "https://api.groq.com/openai/v1/" },
                                model = modelInput.trim()
                                    .ifBlank { "openai/gpt-oss-120b" }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AtlasGreen, contentColor = AtlasBlack),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Salvar configuração da IA")
                    }
                    if (apiKey.isNotBlank()) {
                        Text("✓ API Key configurada", color = AtlasGreen, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Notifications
            SectionHeader(Icons.Default.Notifications, "Monitoramento de Notificações")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Com sua autorização, o ATLAS lê as notificações dos apps de banco/fintech " +
                                "para registrar Pix e compras no crédito/débito automaticamente, " +
                                "sem você precisar lançar à mão. Só funciona com o texto que o banco " +
                                "coloca na notificação: se ele não notificar ou ocultar o valor, " +
                                "nada é registrado, e a classificação pode errar — revise os " +
                                "lançamentos automáticos. Não acessa sua conta, senhas nem realiza operações.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ativar monitoramento", color = AtlasTextPrimary, modifier = Modifier.weight(1f))
                        Switch(
                            checked = notifEnabled,
                            onCheckedChange = {
                                viewModel.setNotificationEnabled(it)
                                if (it) requestNotificationPermissionIfNeeded()
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = AtlasGreen, checkedTrackColor = AtlasGreen.copy(0.4f))
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Lembrete de fatura e contas (2 dias antes)",
                            color = AtlasTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = billReminders,
                            onCheckedChange = {
                                viewModel.setBillReminders(it)
                                if (it) requestNotificationPermissionIfNeeded()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AtlasGreen,
                                checkedTrackColor = AtlasGreen.copy(0.4f)
                            )
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_APP_NOTIFICATION_SETTINGS
                                ).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AtlasCyan)
                    ) {
                        Text("Permitir notificações do Atlas (lembretes)")
                    }
                    if (notifEnabled && !listenerGranted) {
                        Text(
                            "⚠ O monitoramento está ligado no app, mas falta " +
                                "autorizar o acesso a notificações no sistema " +
                                "(botão abaixo). Sem isso, nada é capturado.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AtlasOrange
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
                                )
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AtlasGreen)
                    ) {
                        Text("Abrir permissão de notificações do sistema")
                    }
                }
            }

            // Modo simples / completo
            SectionHeader(Icons.Default.Bolt, "Modo do app")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Modo simples",
                                color = AtlasTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Tela inicial limpa e só o essencial na " +
                                    "navegação. Desligue para o modo " +
                                    "completo, com todas as telas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AtlasTextSecondary
                            )
                        }
                        Switch(
                            checked = simpleMode,
                            onCheckedChange = { viewModel.setSimpleMode(it) }
                        )
                    }
                }
            }

            // Entrevista inicial / perfil financeiro
            SectionHeader(Icons.Default.Psychology, "Meu perfil financeiro")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Entrevista mínima: só o que o Atlas não tem " +
                            "como observar — objetivo, rendas e o que " +
                            "já caiu, saldo de hoje, cartão já gasto e " +
                            "meta com caminho. Comida, feira, lanche e " +
                            "hábitos ele aprende pelo uso (notificação " +
                            "e extrato), sem interrogatório. As " +
                            "respostas ficam só neste aparelho.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    Text(
                        "Corrigir meu saldo: quanto você tem hoje " +
                            "(conta + dinheiro vivo). Isso ancora o " +
                            "saldo estimado sem virar lançamento falso.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = balanceInput,
                            onValueChange = { balanceInput = it },
                            label = {
                                Text(
                                    "Saldo de hoje (atual: " +
                                        com.atlasfinance.app.util.Money
                                            .formatBrl(initialBalance) + ")"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                com.atlasfinance.app.util.Money
                                    .parseBrl(balanceInput)
                                    ?.let { viewModel.setInitialBalance(it) }
                                balanceInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AtlasGreen,
                                contentColor = AtlasBlack
                            )
                        ) { Text("Salvar") }
                    }
                    Button(
                        onClick = onOpenInterview,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AtlasGreen, contentColor = AtlasBlack
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Refazer entrevista mínima") }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Voz na entrevista",
                                color = AtlasTextPrimary
                            )
                            Text(
                                "Desligada por padrão: a voz gratuita " +
                                    "do Android é robótica, então texto e " +
                                    "botões são o caminho principal. Se " +
                                    "ligar, o Atlas lê as perguntas e você " +
                                    "pode responder falando. Nada de áudio " +
                                    "é gravado ou enviado pelo app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AtlasTextSecondary
                            )
                        }
                        Switch(
                            checked = voiceInterview,
                            onCheckedChange = {
                                viewModel.setVoiceInterview(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AtlasGreen,
                                checkedTrackColor = AtlasGreen.copy(0.4f)
                            )
                        )
                    }
                }
            }

            // Voz do Atlas: escolher a melhor do aparelho
            if (voiceInterview) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AtlasCard)
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Voz do Atlas",
                            color = AtlasTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "O Atlas já escolhe a melhor voz em " +
                                "português do seu celular. Se quiser, " +
                                "ouve as opções e escolhe a sua " +
                                "favorita — a voz é do próprio Android, " +
                                "sem custo e sem enviar áudio pra ninguém.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AtlasTextSecondary
                        )
                        if (voiceOptions.isEmpty()) {
                            Text(
                                "Procurando vozes em português neste " +
                                    "aparelho...",
                                style = MaterialTheme.typography.bodySmall,
                                color = AtlasTextSecondary
                            )
                        }
                        voiceOptions.forEach { option ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Voz ${option.label}" +
                                            (if (option.networkRequired) {
                                                " (rede)"
                                            } else {
                                                ""
                                            }),
                                        color = AtlasTextPrimary
                                    )
                                    if (ttsVoiceName == option.name) {
                                        Text(
                                            "Escolhida",
                                            color = AtlasGreen,
                                            style = MaterialTheme.typography
                                                .bodySmall
                                        )
                                    }
                                }
                                OutlinedButton(onClick = {
                                    viewModel.setTtsVoiceName(option.name)
                                    speaker.setVoiceByName(option.name)
                                    speaker.speakSample()
                                }) { Text("Ouvir exemplo") }
                            }
                        }
                        if (ttsVoiceName.isNotBlank()) {
                            TextButton(onClick = {
                                viewModel.setTtsVoiceName("")
                            }) {
                                Text(
                                    "Voltar para a voz automática",
                                    color = AtlasCyan
                                )
                            }
                        }
                    }
                }
            }

            // Minha planilha + Automação
            SectionHeader(Icons.Default.TableChart, "Minha planilha")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Sua planilha de receitas e despesas fixas. Editar aqui " +
                            "atualiza as contas recorrentes automáticas e os " +
                            "orçamentos, sem duplicar nada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    Button(
                        onClick = onOpenSpreadsheet,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AtlasGreen, contentColor = AtlasBlack
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Abrir minha planilha") }
                }
            }

            SectionHeader(Icons.Default.Bolt, "Automação")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "O Atlas trabalhando sozinho para você digitar menos. " +
                            "Tudo acontece neste aparelho.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    AutomationToggle(
                        "Categorização inteligente",
                        "Aprende com seu histórico (ex.: iFood → Alimentação)",
                        autoCategorize
                    ) { viewModel.setAutoCategorize(it) }
                    AutomationToggle(
                        "Relatório semanal automático",
                        "Gera sozinho a cada 7 dias e avisa",
                        autoWeeklyReport
                    ) { viewModel.setAutoWeeklyReport(it) }
                    AutomationToggle(
                        "Alertas proativos",
                        "Orçamento perto de estourar, fechamento do cartão, gasto incomum",
                        proactiveAlerts
                    ) { viewModel.setProactiveAlerts(it) }
                    AutomationToggle(
                        "👀 Vigia de cobranças",
                        "Duplicada, assinatura esquecida, preço que subiu",
                        agentCharges
                    ) { viewModel.setAgentCharges(it) }
                    AutomationToggle(
                        "👀 Vigia do futuro",
                        "Parcelas, boletos e faturas dos próximos dias",
                        agentFuture
                    ) { viewModel.setAgentFuture(it) }
                    AutomationToggle(
                        "👀 Vigia do padrão",
                        "Gasto fora do normal, categoria estourando",
                        agentPattern
                    ) { viewModel.setAgentPattern(it) }
                    AutomationToggle(
                        "Fechamento automático do mês",
                        "Resumo do mês anterior no dia 1º, com comparativo",
                        monthClose
                    ) { viewModel.setMonthClose(it) }
                }
            }

            // Security note
            SectionHeader(Icons.Default.Security, "Segurança e autonomia")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "O ATLAS NUNCA realiza Pix, pagamentos, transferências ou qualquer movimentação financeira. " +
                                "Todas as decisões permanecem sob seu controle. Dados ficam apenas no seu dispositivo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                }
            }

            // Privacidade como diferencial: dados no aparelho
            SectionHeader(Icons.Default.Security, "Seus dados nunca saem do seu celular")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Diferente dos apps que guardam seu dinheiro " +
                            "em servidor, o Atlas guarda tudo neste " +
                            "aparelho: entrevista, gastos, metas e " +
                            "cartões não saem daqui.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    Text(
                        "• Notificações: só se você autorizar, o Atlas " +
                            "lê as notificações do banco para registrar " +
                            "Pix e compras sozinho. Ele não acessa sua " +
                            "conta, não sabe sua senha e nunca movimenta " +
                            "dinheiro. Dá para desligar quando quiser.\n" +
                            "• Voz: o reconhecimento é do próprio " +
                            "Android; o Atlas não grava nem envia áudio.\n" +
                            "• IA: só sai um resumo mínimo (saldos, " +
                            "fatura, metas, sem descrições) se você " +
                            "ligar a IA com a sua própria chave. Sem " +
                            "chave, nada sai.\n" +
                            "• Backup: você pode exportar e importar " +
                            "seus dados em Ferramentas → Backup. Ninguém " +
                            "fica refém do app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                }
            }

            // Premium futuro: só estrutura, nada cobrado nem travado
            SectionHeader(Icons.Default.Bolt, "Atlas Premium (em breve)")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Um dia, quem quiser poderá assinar um plano " +
                            "premium com: " +
                            PremiumPlan.futureFeatures.joinToString("; ") +
                            ". Hoje não existe cobrança, não tem tela " +
                            "de pagamento e nada do que você usa fica " +
                            "travado — o Atlas continua gratuito.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Tenho interesse",
                                color = AtlasTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Fica registrado só neste celular. " +
                                    "Não coletamos seu e-mail nem " +
                                    "enviamos nada.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AtlasTextSecondary
                            )
                        }
                        Switch(
                            checked = premiumInterest,
                            onCheckedChange = {
                                viewModel.setPremiumInterest(it)
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT, ShareText.INVITE_TEXT
                                )
                            }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(
                                        intent, "Indicar o Atlas"
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Indicar o Atlas pra um amigo") }
                }
            }

            // Sobre: cara de produto
            SectionHeader(Icons.Default.Psychology, "Sobre o Atlas")
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AtlasCard)
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "Atlas Finance",
                        color = AtlasTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "O assistente financeiro que te conhece por " +
                            "conversa, sabe quanto você tem e quanto " +
                            "falta entrar, e guarda seus dados só no " +
                            "seu celular.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                    Text(
                        "Entrevista conversada com voz, renda por " +
                            "fonte (já caiu / falta cair), cartão já " +
                            "gasto entendido, teto de gasto de hoje e " +
                            "um plano com os seus números — gratuito, " +
                            "sem conta e sem servidor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasTextSecondary
                    )
                }
            }

            Text(
                "ATLAS FINANCE v1.5.0",
                style = MaterialTheme.typography.bodySmall,
                color = AtlasTextTertiary,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun SectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = AtlasGreen, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = AtlasTextPrimary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AtlasGreen, unfocusedBorderColor = AtlasTextTertiary,
    focusedLabelColor = AtlasGreen, unfocusedLabelColor = AtlasTextSecondary,
    focusedTextColor = AtlasTextPrimary, unfocusedTextColor = AtlasTextPrimary, cursorColor = AtlasGreen
)


@Composable
private fun AutomationToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = AtlasTextPrimary)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = AtlasTextTertiary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AtlasGreen,
                checkedTrackColor = AtlasGreen.copy(0.4f)
            )
        )
    }
}
