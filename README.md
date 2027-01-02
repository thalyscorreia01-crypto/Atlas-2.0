# ATLAS FINANCE

Assistente financeiro pessoal inteligente, analítico e estratégico para Android.

**Versão:** 1.5.0  
**Linguagem:** Kotlin  
**UI:** Jetpack Compose + Material 3 (tema dark vibrante: azul-noite, verde neon, ciano e violeta)  
**Arquitetura:** MVVM + Room + DataStore + Retrofit  

---

## Funcionalidades implementadas

### 0. Observar em vez de perguntar (novo na 1.5.0)
- **Cartão correto na raiz** (`Ledger`): compra no cartão é o gasto,
  no momento da compra e na categoria certa. Pagar a fatura é
  transferência — baixa o dinheiro da conta e libera limite, sem
  entrar em total de despesa, orçamento, retrato, teto ou previsão.
  Compra de R$ 100 + pagamento de R$ 100 = R$ 100 de gasto no mês.
  O saldo estimado é saldo em dinheiro: compra no cartão não baixa
  a conta; o pagamento da fatura baixa.
- **Importar extrato do banco (OFX/CSV)**: o "Open Finance possível"
  sem instituição regulada nem agregador pago. Prévia antes de
  confirmar ("achei 42 movimentações, 3 já existiam"), dedup contra
  notificação/manual/importação anterior, categorização que aprende
  do histórico, pagamento de fatura importado vira transferência e
  o saldo do extrato ancora o saldo estimado ("saldo conferido em
  02/01 pelo extrato"). Tudo no aparelho; o arquivo nunca sai daqui.
  PDF não é aceito (cada banco monta o seu; sem biblioteca pesada
  não dá para ler com segurança) — a tela explica e pede OFX/CSV.
- **Por que não conecta direto no banco**: tela clara, sem
  juridiquês — Open Finance exige instituição regulada ou
  intermediário pago (ex.: Pierre/CloudWalk); o Atlas não finge.
  No lugar: notificações em tempo real + extrato importado +
  agentes, com dados só no celular como diferencial.
- **Agentes nomeados** (ligáveis/desligáveis, um aviso por vez, sem
  spam e sem culpa): Vigia de cobranças (duplicada, assinatura
  esquecida, preço que subiu), Vigia do futuro (o que sai nos
  próximos dias, com total) e Vigia do padrão (gasto fora do
  normal, categoria estourando antes do fim do mês).
- **Conversa simples com dados reais**: "tô gastando muito?",
  "quanto gastei com comida?", "o que vai sair da minha conta?" —
  respondidas no aparelho com números conferíveis, mesmo sem chave
  de IA. Perguntas prontas na tela da IA; com a chave da pessoa, a
  IA responde o resto.
- **Entrevista mínima de verdade**: só objetivo, rendas e o que já
  caiu, saldo de hoje, cartão já gasto e meta com caminho. Comida,
  feira, lanche e hábitos o app aprende pelo uso. Quem já fez não
  refaz nem complementa.
- **Voz honesta**: desligada por padrão na entrevista (a voz
  gratuita do Android é robótica); texto e botões são o caminho
  principal, responder falando continua disponível para quem
  quiser. Voz neural futura entraria com a chave de IA da própria
  pessoa, sem custo embutido nem chave no código.
- **Futuro mapeado**: "o que vem pela frente" com parcelas,
  assinaturas, boletos e faturas dos próximos 60 dias, total por
  mês, e o teto de hoje já desconta o comprometido do mês.

### 0. Conversa de verdade, voz natural e cara de produto (novo na 1.4.1)
- **Posicionamento em uma frase**: o assistente financeiro que te
  conhece por conversa, sabe quanto você tem e quanto falta entrar,
  e guarda seus dados só no seu celular. Diferenciais: entrevista
  conversada com voz, renda por fonte ("já caiu / falta cair"),
  cartão já gasto entendido, privacidade local e gratuito — contra
  concorrentes que cobram assinatura e guardam dados em servidor.
- **Bug do "não" corrigido**: responder "Não" (botão ou voz) agora
  zera a categoria e continua a conversa na hora, sem pedir valor,
  sem confirmação e sem precisar tocar em "Continuar". O avanço é
  pela identidade da tela com as respostas já atualizadas
  (`InterviewFlow`, testado tela a tela), então inserir/remover
  telas (meta sim/não, bloco opcional, complemento) não quebra a
  fila. "Não" explícito também em contas da casa, cuidados,
  família/igreja e custos de trabalho.
- **Perguntas de consultor, não formulário**: a entrevista começa
  pelo que a pessoa quer conquistar, reage à resposta anterior
  ("Então o da alimentação já caiu e falta o salário — entendi seu
  mês"), usa exemplos de vida real e mostra na hora o que cada
  resposta revela (custo mensal e % da renda). Mesmo número de
  telas: interessante não é sinônimo de mais perguntas.
- **Voz menos robótica**: escolhe a melhor voz pt-BR do aparelho
  (qualidade alta e voz de rede/neural quando existe), com escolha
  manual e "ouvir exemplo" em Configurações; fala um pouco mais
  devagar, com pausas entre frases e números por extenso ("mil e
  quinhentos reais"). Texto falado é conversacional, diferente do
  texto curto da tela; tocar em qualquer botão para a fala na hora.
  Limite honesto: TTS do Android não vira voz humana perfeita sem
  serviço pago — é o melhor que o aparelho oferece de graça, sem
  chave embutida e sem enviar áudio pelo app.
- **Retrato compartilhável**: no fim da entrevista, compartilhar o
  retrato como texto bonito, com valores ocultos por padrão (só
  percentuais) e convite para indicar a um amigo — pelo
  compartilhamento do Android, sem rastreamento nem servidor.
- **Confiança e identidade**: tela "Seus dados ficam no seu
  celular" (o que lê, o que nunca sai, o que só sai com a IA ligada
  pela chave da pessoa), "Sobre o Atlas" com a frase de
  posicionamento, home com hero na identidade dark vibrante
  (teto de hoje + falta entrar em destaque) e backup
  exportável em Ferramentas (ninguém fica refém do app).
- **Monetização futura, só estrutura** (`PremiumPlan`, desligado):
  onde entraria um premium um dia (IA integrada sem chave própria,
  relatórios avançados, backup criptografado na nuvem opcional),
  sem cobrança, sem tela de pagamento e sem travar nada que hoje é
  gratuito. Em Configurações, "Atlas Premium (em breve)" só registra
  interesse localmente — sem coletar e-mail nem enviar nada.
  Publicar na Play continua decisão do dono ("ainda não"): ver
  `LOJA.md` para o rascunho documental de descrição e capturas.

### 0. Entrevista aprofundada, voz e IA visível (novo na 1.4.0)
- **Enxuta, sem interrogatório**: núcleo de ~14 telas de pergunta
  (renda/fontes e o que já caiu, saldo de hoje, moradia, comida,
  feira, transporte, hábito, cartão, dívida, meta, objetivo), uma
  pergunta por tela com condicionais, progresso honesto ("faltam
  umas X perguntas"), barra "já mapeamos X% dos seus gastos", pular
  qualquer pergunta e **encerrar a qualquer momento salvando** o que
  já foi respondido. Profundidade (contas detalhadas, assinaturas,
  fim de semana típico, família/igreja, cuidados pessoais, roupas,
  filhos/pets, custos para trabalhar, imprevistos, reserva) é bloco
  opcional "Quer que eu te conheça melhor?", pulável inteiro.
- **Comida de verdade ≠ lanche**: onde come (casa, marmita,
  restaurante, trabalho), quanto sai por dia ou refeições fora por
  semana x valor típico; **feira/mercado** com frequência
  (semanal/quinzenal/mensal), valor por vez, onde compra e quem
  paga/quanto sai do bolso. Retrato mostra comida diária, feira e
  lanche+delivery separados, sem contar duas vezes quem cozinha.
- **Meta com caminho**: como quer conseguir (à vista, financiamento,
  consórcio, parcelado no cartão, vender algo, renda extra, ainda
  não sei), quanto consegue guardar/mês, entrada, prazo/parcelas e
  taxa estimada **editável** (o app não inventa juros: sem taxa
  informada, a conta é sem juros). O plano mostra parcela, total
  pago, juros estimados e se a parcela cabe na sobra.
- **"Não" bem visível**: toda pergunta de gasto/hábito tem botão
  claro de "Não gasto com isso" / "Não tenho", tão fácil quanto o
  sim; responder não zera a categoria e segue sem pedir valor.
- **Voz no app**: o Atlas lê cada pergunta em voz alta (TTS pt-BR)
  e a pessoa pode responder falando ("sim", "não", "gasto uns
  300", "moro sozinho"), com confirmação na tela antes de avançar
  e botões/campo sempre como alternativa. Voz opcional, com botão
  de som na entrevista e interruptor nas Configurações; o
  reconhecimento é do próprio Android — nada de áudio gravado ou
  enviado pelo app. Sem TTS/STT no aparelho, degrada para texto.
- **IA integrada e visível**: estado da IA (ligada/desligada) na
  tela inicial, na entrevista e no chat, com passo a passo curto
  para colar a chave gratuita da Groq só nas Configurações (nunca
  por chat, nunca embutida no app). Com chave, a IA comenta o
  retrato e o caminho da meta; sem chave, tudo funciona com regras
  locais. Quem fez a entrevista da 1.3.0 só **complementa o que
  falta** (comida, feira, caminho da meta), sem repetir o resto.
- Pensado para outros perfis também: autônomo/MEI com renda que
  varia, benefício, família dividindo contas, sem cartão, com
  filhos/pets, nome preferido opcional, botões grandes e estados
  vazios explicados.

### 0. Entrevista inicial inteligente + coach (1.3.0)
- **Entrevista inicial**: antes da página principal, uma conversa
  passo a passo (quem já usa não é forçado; fica em Configurações →
  Meu perfil financeiro). Pergunta renda e dia de recebimento, gastos
  essenciais, alimentação fora (delivery/lanches), hábitos do dia a
  dia (cigarro, bebida, apostas, assinaturas, compras por impulso —
  sem julgamento, com opção de acompanhar/reduzir), cartão e dívidas,
  meta (o quê, quanto custa, prazo, quanto já guardou), reserva de
  emergência e como a pessoa se sente com o dinheiro.
- **Retrato + plano de ação**: fecha com entra/sai/sobra em valores e
  percentuais, teto diário estimado e plano concreto (guardar X por
  semana atinge a meta em Y meses; reduzir delivery libera Z/mês;
  dívida acaba em N meses; reserva ideal de 3 meses do essencial).
  Com IA configurada, o texto de boas-vindas é personalizado a partir
  do retrato; sem chave, texto local por regras. Nenhum número é
  inventado: tudo vem das respostas, que ficam só no aparelho.
- Ao concluir, a entrevista **alimenta o app inteiro sem duplicar**:
  planilha montada, contas recorrentes automáticas, orçamentos por
  categoria (com teto menor no que a pessoa quer reduzir, se ela
  aceitar), meta criada com o valor já guardado e reserva de
  emergência como meta própria.
- **Detector de vazamento** (Ferramentas): os 3 gastos pequenos e
  frequentes que mais somam no mês, com economia ao cortar metade.
- **Plano para sair das dívidas**: ordem de pagamento avalanche
  (maior juros primeiro), data prevista para ficar livre e juros
  economizados vs. pagar a menor primeiro.
- **Check-in do mês**: como foi o mês anterior (entrou/saiu/sobrou,
  maior gasto) com atalho para refazer a entrevista ou ajustar a
  planilha quando algo mudou.
- **Cartões inteligentes**: ao cadastrar/editar (tela de cartões,
  entrevista ou planilha) dá para informar a situação real — limite
  total, quanto já está gasto (fatura atual), parcelas futuras já
  comprometidas (total e nº de parcelas), fechamento e vencimento.
  O app mostra barra de uso do limite, limite realmente livre
  (limite − fatura − parcelas futuras), próxima fatura estimada,
  dias até fechar/vencer e alertas (perto do limite, fatura
  vencendo/fechando). Compras no crédito detectadas ou lançadas
  abatem do limite livre e somam na fatura; registrar pagamento da
  fatura libera limite na hora (sem lançar despesa duplicada). O
  veredito de compra da IA considera só o limite realmente livre.
  Na entrevista, a pergunta é explícita: "seu cartão já está gasto?
  quanto da fatura/limite já foi?".
- Extras em Ferramentas: **"sobrou dinheiro"** (divisão sugerida de
  receita extra entre meta/dívida/livre + efeito de renda extra na
  meta), **projeção de estouro de orçamento** (dia em que acaba no
  ritmo atual), **dias no azul** (sequência dentro do teto diário com
  recorde) e **carta do eu do futuro** (projeção de 1 ano só com
  números reais do app).


### 0. Minha planilha + automação (novo na 1.2.0)
- **Planilha inicial**: antes da parte principal, uma tela-planilha para
  montar receitas, despesas fixas (valor + vencimento + categoria),
  cartões e dívidas, com totais e sobra mensal na hora. Quem já usa o
  app não é forçado: a planilha fica editável em Configurações →
  Minha planilha, e editar atualiza sem duplicar.
- Ao salvar, a planilha alimenta o app: receitas/despesas viram
  **contas recorrentes com lançamento automático** no dia certo,
  despesas viram **orçamentos por categoria**, e cartões/dívidas são
  criados/atualizados. Teto diário, previsão e alertas já nascem certos.
- **Categorização inteligente**: aprende com o histórico (descrição
  parecida → mesma categoria) em lançamentos automáticos, por voz e
  como sugestão no lançamento manual, com valor típico.
- **Fila de revisão rápida**: lançamento automático aparece na tela
  inicial para confirmar/excluir com um toque (e editar na aba
  Movimentações, filtro "Para confirmar").
- **Fatura do cartão automática**: compra no crédito detectada soma na
  fatura e reduz o limite; editar/excluir reverte.
- **Atalhos de um toque** na tela inicial para despesas frequentes e
  **aporte de meta sugerido** quando entra receita no mês.
- **Orçamentos sugeridos pelo histórico** (botão em Ferramentas) e
  **assinatura detectada → lançamento automático** com um toque.
- **Relatório semanal automático** a cada 7 dias com notificação e
  **fechamento automático do mês** no dia 1º, com comparativo.
- **Alertas proativos**: orçamento em 80%/estourado, cartão fechando
  amanhã, gasto incomum, fatura/contas vencendo.
- Interruptores de automação em Configurações. Auditoria completa na
  1.2.0 corrigiu, entre outros: backup antigo/vazio, backup do Android
  levando o banco para a nuvem, classificação de Pix invertida, teto
  diário/previsão, chave de IA apagada continuando ativa e URL inválida
  derrubando o app.

### 1. Dashboard
- Saldo atual em tempo real
- Resumo de receitas e despesas
- Lista das movimentações recentes

### 2. Inteligência Atlas (IA)
- Chat conversacional real via API compatível com OpenAI, com a chave do próprio usuário
- Preset padrão gratuito: **Groq** (`https://api.groq.com/openai/v1/`, modelo `openai/gpt-oss-120b`); base URL e modelo editáveis (OpenAI, OpenRouter, Gemini…)
- Resumo financeiro mínimo enviado ao provedor escolhido ao conversar (saldos, fatura/limite, dívidas, metas e últimas categorias — sem descrições)
- Análise de gastos, previsões, organização de dívidas e veredito de compra ("vale a pena / não vale / espera")
- Histórico de conversa persistente

### 3. Movimentações
- Cadastro de receitas e despesas
- Categorias padrão + personalizáveis
- Filtros por tipo
- Marcação de lançamentos vindos de notificação

### 4. Cartões
- Controle de cartões de crédito
- Limite, fatura atual e limite disponível
- Dias de fechamento e vencimento

### 5. Planejamento
- Metas financeiras **criadas pelo usuário** (sem metas predefinidas)
- Cadastro e acompanhamento de dívidas

### 6. Relatórios
- Saldo líquido, receitas, despesas e taxa de poupança
- Despesas agrupadas por categoria

### 7. Configurações
- API Key do usuário criptografada no aparelho (Android Keystore, AES-GCM) e fora do backup
- Base URL e modelo configuráveis (padrão Groq; OpenAI, OpenRouter, Gemini…)
- Ativação do monitoramento de notificações
- Atalho para permissão de Notification Listener

### 8. Ferramentas (novo na 1.1.0)
- **Teto diário de gasto** ("quanto posso gastar hoje") e **previsão de
  fim de mês** pelo ritmo de gasto, com alerta se o mês fechar no vermelho
  (também no Dashboard)
- **Alerta de gasto incomum** por categoria (mês atual vs. média dos
  3 meses anteriores), no Dashboard, em Ferramentas e por notificação local
- **Relatório semanal**: resumo dos últimos 7 dias gerado pela IA
  configurada; sem chave, relatório local por regras
- **"Posso comprar isso?" com foto**: escolha uma foto do produto/preço;
  se o modelo de IA tiver visão (Gemini, GPT-4o, Llama vision), a foto é
  analisada com seu contexto financeiro; sem visão, descreva o produto e
  o preço e a análise é pelo texto
- **Lançamento rápido por voz**: "gastei 30 no mercado", "recebi 1.500
  de salário" (reconhecimento de voz do Android, em pt-BR)
- **Orçamento por categoria**: limite mensal com barra de progresso e
  alerta de estouro
- **Assinaturas detectadas**: cobranças recorrentes semelhantes mês a
  mês, com total mensal/anual
- **Meta com previsão** (aba Planejamento): prazo em meses, quanto
  guardar por semana/mês, ritmo atual e aportes
- **Desafio de economia**: ex. "7 dias sem delivery", com dias limpos e
  dias quebrados a partir dos lançamentos
- **Calendário de vencimentos**: contas recorrentes cadastradas +
  faturas/fechamentos de cartão + dívidas com dia de vencimento
- **Lembrete de fatura e contas**: notificação local 2 dias antes do
  vencimento (WorkManager; ative as notificações do app)
- **Calculadoras**: preço por uso, à vista vs. parcelado (com juros) e
  simulador "e se" (guardar X/mês com rendimento editável)
- **Exportar/importar backup** em JSON pelo seletor de arquivos do
  Android (não inclui a chave de IA; importar substitui os dados)
- **Widget na tela inicial**: saldo do mês e teto diário
- **Ícone próprio** (A neon com órbita) e **tema que reage ao saldo**:
  os acentos ficam verdes com folga no mês e quentes quando aperta

### 9. Monitoramento de notificações (com limitações)
- `NotificationListenerService` restrito a apps de banco/fintech conhecidos
- Detecta Pix recebido/enviado, compra no crédito e débito/pagamento, com deduplicação
- Parser de valores brasileiro (`R$ 1.234,56` = mil duzentos e trinta e quatro reais e cinquenta e seis centavos), o mesmo usado nos lançamentos manuais
- Heurística: depende do texto que o banco coloca na notificação; revise os lançamentos automáticos
- **O usuário deve autorizar explicitamente** em Configurações do sistema
- **Não acessa** apps bancários protegidos, senhas ou telas privadas
- **Não realiza** nenhuma operação financeira

---

## Limitações técnicas (transparentes)

| Recurso | Status |
|---------|--------|
| Integração bancária oficial (Open Banking / API de bancos) | Não implementado — requer credenciais e contratos com instituições |
| Leitura de senhas ou telas de apps bancários | **Impossível e proibido** |
| Execução de Pix / pagamentos | **Proibido por design** |
| Detecção 100% precisa de notificações | Heurística — depende do texto que o banco envia |
| Gráficos avançados com MPAndroidChart | Removido da dependência para simplificar build; relatórios usam listas e indicadores |

---

## Requisitos

- Android 8.0 (API 26) ou superior  
- Testado mentalmente para Samsung Galaxy A55 (API 34/35)  
- Internet apenas para a IA  
- Funcionalidades básicas funcionam offline  

---

## Como abrir e gerar o APK

### 1. Abrir no Android Studio
1. Abra o Android Studio → **Open** → selecione a pasta raiz do projeto
   (a que contém `settings.gradle.kts` e `app/`).
2. Aguarde o Gradle Sync.
3. Se pedir, aceite a instalação do SDK 35 e do JDK 17.

### 2. Gerar APK de debug pelo GitHub Actions (recomendado)
Com o código descompactado na raiz do repositório, todo push na `main`
(ou execução manual em **Actions → Build ATLAS FINANCE APK → Run workflow**)
roda os testes unitários e gera o APK de debug como artefato
`ATLAS-FINANCE-debug-apk`. Baixe o artefato, descompacte e instale o APK.

### 3. Gerar APK localmente
O repositório ainda não tem `gradlew`/`gradle-wrapper.jar`. Com Gradle 8.9
e JDK 17 instalados:
```bash
gradle testDebugUnitTest
gradle assembleDebug
```
O APK estará em `app/build/outputs/apk/debug/app-debug.apk`.
Para gerar o wrapper de uma vez (e commitar `gradlew` +
`gradle/wrapper/gradle-wrapper.jar`):
```bash
gradle wrapper --gradle-version 8.9
./gradlew assembleDebug
```

### 4. Gerar APK de release (assinado)
1. Crie um keystore (ou use o seu) — **nunca commite o keystore nem senhas**
   (o `.gitignore` já bloqueia `*.jks`/`*.keystore`).
2. Configure `signingConfigs` no `app/build.gradle.kts` lendo as senhas de
   variáveis de ambiente ou de um arquivo local fora do Git.
3. Execute `gradle assembleRelease` (ou `./gradlew assembleRelease`).

### 5. Instalar no celular
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Configuração da Inteligência Artificial

O app **não tem chave embutida**: você usa a sua própria chave.
O padrão é a Groq, que tem plano gratuito.

1. Crie uma chave gratuita em **console.groq.com/keys**.
2. Abra o app → Configurações e cole a chave **somente no app**
   (nunca mande a chave por chat, mensagem ou e-mail).
3. Confira a **Base URL** e o **modelo** (padrão Groq):
   - Groq: `https://api.groq.com/openai/v1/` — modelo `openai/gpt-oss-120b`
   - OpenAI: `https://api.openai.com/v1/`
   - OpenRouter: `https://openrouter.ai/api/v1/`
   - Gemini: `https://generativelanguage.googleapis.com/v1beta/openai/`
   Ao trocar de provedor, troque também o modelo para um válido nele.
4. Salve.
5. Vá para a aba **Atlas IA** e converse (ex.: "Vale a pena comprar…?").

A chave fica criptografada neste aparelho e fora do backup.
Ao usar o chat, um resumo financeiro mínimo é enviado ao provedor
que você escolheu — é assim que a IA responde com seus números.
Nada é enviado se você não usar o chat.

---

## Estrutura no GitHub

O código-fonte vai **descompactado na raiz do repositório**
(`settings.gradle.kts`, `app/`, `.github/`, `README.md` etc. na raiz),
não dentro de um ZIP. É isso que permite ao GitHub mostrar o código,
revisar mudanças e compilar o APK no Actions. ZIPs, APKs, keystores e
arquivos `.env` estão no `.gitignore` e não devem ser commitados.

---

## Estrutura do projeto

```
(raiz do repositório)
├── .github/workflows/build-apk.yml   # testes + APK de debug no Actions
├── app/
│   ├── src/main/
│   │   ├── java/com/atlasfinance/app/
│   │   │   ├── data/          # Room, Repositories, AI remote
│   │   │   ├── service/       # NotificationListener (Pix/cartão)
│   │   │   ├── ui/            # Screens, Theme, Navigation
│   │   │   ├── util/          # Money (parser de valores em R$)
│   │   │   ├── AtlasApplication.kt
│   │   │   └── MainActivity.kt
│   │   ├── res/
│   │   └── AndroidManifest.xml
│   ├── src/test/              # testes unitários (MoneyTest, FinanceInsightsTest)
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

---

## Ativar a detecção automática de Pix e compras

Para o ATLAS registrar sozinho o que sai do seu bolso (Pix enviado,
compra no crédito/débito) a partir das notificações do banco:

1. No app, abra **Configurações → Monitoramento de Notificações** e
   ligue **Ativar monitoramento**.
2. Toque em **Abrir permissão de notificações do sistema**.
3. Na lista do Android, habilite **ATLAS - Monitor de Notificações
   Financeiras** e confirme o aviso do sistema.
4. Garanta que o app do seu banco está com as notificações de
   Pix/compra ativadas (sem notificação, o ATLAS não tem o que ler).
5. Faça um Pix ou compra de teste e confira o lançamento automático
   (marcado com "[Auto]") na aba de movimentações.

Limites honestos: só apps de banco/fintech conhecidos são lidos;
a classificação depende do texto da notificação e pode errar ou
não capturar (banco que oculta valor, notificação desligada etc.).
Revise os lançamentos automáticos. O ATLAS **não** acessa sua conta
bancária, senhas ou telas de outros apps, e não faz operações.

## Privacidade

- Lançamentos, cartões, dívidas e metas ficam no banco local do app,
  neste aparelho. Não há servidor do ATLAS.
- A chave de IA é sua, fica criptografada no aparelho (Android
  Keystore) e fora do backup. Nunca envie a chave por chat/mensagem.
- Ao usar o chat de IA, um resumo financeiro mínimo (saldos,
  fatura/limite, dívidas, metas e últimas categorias, sem descrições
  de lançamentos) é enviado ao provedor que você configurou
  (padrão: Groq). Sem usar o chat, nada é enviado.
- O texto das notificações bancárias não é gravado em log; só o
  lançamento resultante (valor, categoria e descrição curta) é salvo.
- O backup do Android pode incluir o banco financeiro local, mas
  **não** o arquivo de configurações onde fica a chave de IA.

## Melhorias futuras sugeridas

- Open Banking (quando disponível para o usuário)
- Backup criptografado em nuvem
- Exportação CSV/PDF
- Gráficos interativos (Compose Charts)
- Biometria para desbloqueio
- Modo múltiplas contas

---

**ATLAS FINANCE** — Analisa. Recomenda. Você decide.


## Brasil real, essencial grátis e peso do app (1.5.0)

- **App do brasileiro real**: bico, dinheiro vivo e fiado com um toque
  (valor típico aprendido), renda em pedaços com vale carimbado, meta
  com caminho em destaque na home, "vale a pena comprar?" antes do
  gasto ligado a saldo/contas/limite livre real/meta, coach de hábito
  sem culpa (meta semanal pequena) e dividir conta sem exigir conta
  de ninguém.
- **Privacidade como bandeira**: "Seus dados nunca saem do seu
  celular." A única exceção é a IA opcional com a chave da própria
  pessoa, que recebe só um resumo mínimo quando ela pergunta.
- **Essencial grátis de verdade**: nada do núcleo (observar,
  agentes, cartão sem dupla contagem, meta, vale, informal) fica
  atrás de promessa premium. Premium, se um dia existir, é extra.
- **Peso com inteligência**: o app pode crescer em qualidade
  percebida (animações, gráficos, acabamento), sem biblioteca
  inútil e sem travar abertura/rolagem. Parser de PDF e modelo de
  IA local pequeno ficam como estrutura futura documentada — sem
  baixar modelo gigante nem embutir custo sem decisão da pessoa.
