package com.atlasfinance.app.ui.screens.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlasfinance.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    onOpenSettings: () -> Unit = {},
    viewModel: AiChatViewModel = viewModel()
) {
    val messages by viewModel.messages.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val aiConfigured by viewModel.aiConfigured.collectAsState()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Psychology, null, tint = AtlasGreen)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Inteligência Atlas", fontWeight = FontWeight.Bold)
                            Text(
                                if (aiConfigured) {
                                    "IA ligada · análise das suas finanças"
                                } else {
                                    "Respondo com seus dados reais, " +
                                        "mesmo sem IA"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AtlasTextSecondary
                            )
                        }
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
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        WelcomeCard(aiConfigured, onOpenSettings)
                    }
                }
                items(messages) { msg ->
                    ChatBubble(role = msg.role, content = msg.content)
                }
                if (isLoading) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Card(
                                shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp),
                                colors = CardDefaults.cardColors(containerColor = AtlasCard)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = AtlasGreen,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Analisando suas finanças...", color = AtlasTextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            error?.let {
                Text(
                    it,
                    color = AtlasRed,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Perguntas prontas: respondidas com seus dados reais,
            // mesmo sem chave de IA.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                com.atlasfinance.app.util.LocalChat.suggestions
                    .forEach { suggestion ->
                        SuggestionChip(
                            onClick = {
                                if (!isLoading) {
                                    viewModel.sendMessage(suggestion)
                                }
                            },
                            label = { Text(suggestion) },
                            colors = SuggestionChipDefaults
                                .suggestionChipColors(
                                    labelColor = AtlasGreen
                                )
                        )
                    }
                SuggestionChip(
                    onClick = { input = "Vale a pena comprar " },
                    label = { Text("Vale a pena comprar…?") },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        labelColor = AtlasCyan
                    )
                )
            }

            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AtlasDarkSurface)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Pergunte sobre suas finanças...", color = AtlasTextTertiary) },
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AtlasGreen,
                        unfocusedBorderColor = AtlasTextTertiary.copy(0.4f),
                        focusedTextColor = AtlasTextPrimary,
                        unfocusedTextColor = AtlasTextPrimary,
                        cursorColor = AtlasGreen
                    ),
                    maxLines = 4
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        if (input.isNotBlank() && !isLoading) {
                            val text = input
                            input = ""
                            viewModel.sendMessage(text)
                        }
                    },
                    enabled = input.isNotBlank() && !isLoading,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = AtlasGreen,
                        contentColor = AtlasBlack,
                        disabledContainerColor = AtlasTextTertiary.copy(0.3f)
                    )
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Enviar")
                }
            }
        }
    }
}

@Composable
private fun WelcomeCard(aiConfigured: Boolean, onOpenSettings: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AtlasCard)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                "Olá, eu sou o ATLAS",
                style = MaterialTheme.typography.titleLarge,
                color = AtlasGreen,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Posso analisar suas receitas e despesas, identificar gastos desnecessários, " +
                        "prever saldo, sugerir estratégias de economia e ajudar a organizar dívidas.\n\n" +
                        "Exemplos:\n" +
                        "• Vale a pena comprar um celular de R$ 2.500 em 10x?\n" +
                        "• Onde estou gastando demais?\n" +
                        "• Monte um plano para quitar minhas dívidas\n" +
                        "• Preveja meu saldo no final do mês",
                style = MaterialTheme.typography.bodyMedium,
                color = AtlasTextSecondary
            )
            Spacer(Modifier.height(8.dp))
            if (aiConfigured) {
                Text(
                    "IA ligada ✓ Pergunte sobre seus gastos, sua meta " +
                            "ou se vale a pena uma compra. Ao conversar, " +
                            "um resumo financeiro mínimo vai para o " +
                            "provedor que você escolheu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AtlasGreen
                )
            } else {
                Text(
                    "A IA está desligada. Para ligar (grátis): crie " +
                            "uma chave em console.groq.com/keys e cole " +
                            "nas Configurações, só no app — nunca " +
                            "mande a chave por chat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AtlasYellow
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AtlasGreen,
                        contentColor = AtlasBlack
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Colar minha chave nas Configurações") }
            }
        }
    }
}

@Composable
private fun ChatBubble(role: String, content: String) {
    val isUser = role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) AtlasGreen.copy(0.2f) else AtlasCard
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Text(
                content,
                modifier = Modifier.padding(14.dp),
                color = AtlasTextPrimary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
