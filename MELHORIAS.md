# Lista de melhorias e configurações — ATLAS FINANCE v1.0.0

> **Documento histórico da v1.0.0.** Parte do que está abaixo já mudou
> (tema dark vibrante, IA com preset Groq e modelo configurável, chave
> criptografada, detecção de Pix/cartão com deduplicação, parser de
> valores corrigido). Para o estado atual, veja o `README.md`.

## Implementado nesta versão

1. Projeto Android completo em Kotlin + Jetpack Compose
2. Tema dark premium (preto + verde vivo #00E676)
3. Navegação inferior com 5 abas principais + Relatórios e Configurações
4. Room Database com entidades: Transaction, Debt, CreditCard, Goal, Category, ChatMessage
5. Seed automático de categorias financeiras
6. Dashboard com saldo, receitas, despesas e lista recente
7. Cadastro completo de receitas e despesas com categorias
8. Controle de cartões de crédito (limite, fatura, vencimento)
9. Metas personalizadas criadas pelo usuário
10. Cadastro e visualização de dívidas
11. Relatórios: saldo líquido, taxa de poupança, despesas por categoria
12. Chat com IA real (Retrofit + OpenAI-compatible API)
13. Contexto financeiro injetado na IA automaticamente
14. Histórico de chat persistente
15. Configuração segura de API Key e Base URL via DataStore
16. NotificationListenerService com parser heurístico de Pix/compras
17. Tela de configurações com permissões e avisos de segurança
18. Autonomia total do usuário (nenhuma operação financeira executada pelo app)
19. Persistência offline de todas as funcionalidades básicas
20. README completo com instruções de build, GitHub e API

## Configurações necessárias após instalar

1. **API Key de IA**  
   Configurações → colar chave → Salvar

2. **Permissão de notificações (opcional)**  
   Configurações do app → Ativar monitoramento → Abrir permissão do sistema → habilitar “ATLAS - Monitor de Notificações Financeiras”

3. **POST_NOTIFICATIONS** (Android 13+)  
   O sistema solicitará na primeira execução se necessário.

## O que NÃO foi implementado (e por quê)

- Integração oficial Open Banking / APIs de bancos brasileiros → exige contrato e credenciais com cada instituição.
- Acesso a dados internos de apps bancários → tecnicamente bloqueado pelo Android e ilegal sem autorização.
- Realização de Pix, boletos ou transferências → proibido pela especificação do usuário e por segurança.
- Gráficos com biblioteca externa (MPAndroidChart) → removido para evitar dependência de JitPack e facilitar o build; relatórios usam indicadores nativos.

## Compatibilidade

- minSdk 26 (Android 8.0)
- targetSdk / compileSdk 35
- Compatível com Samsung Galaxy A55 e a grande maioria dos dispositivos modernos.
