# Atlas Finance — rascunho de loja (documental, nada publicado)

> Preparação apenas documental, a pedido do dono em 2027-01-02.
> Ele decidiu **ainda não** publicar: sem conta de desenvolvedor,
> sem release assinado, sem enviar nada. Este arquivo só deixa o
> caminho pronto para quando ele decidir. Sem promessa de receita
> nem de prazo.

## Posicionamento (uma frase)

O assistente financeiro que observa seu dinheiro em vez de te
interrogar: sabe quanto você tem, quanto falta entrar e o que vem
pela frente — e guarda seus dados só no seu celular.

## Diferenciais frente ao mercado

- **Observa em vez de perguntar**: notificações do banco em tempo
  real + importação de extrato OFX/CSV com prévia e dedup, sem
  conectar em servidor nenhum. Entrevista mínima (só o que não dá
  para observar) em vez de questionário — Mobills/Organizze pedem
  lançamento e categorização na mão; Pierre conecta via Open
  Finance, mas os dados vivem no servidor dele.
- **Renda por fonte com "já caiu / falta cair"**: salário, vale
  alimentação, bicos — o app sabe quanto a pessoa tem agora e o
  que ainda entra no mês.
- **Cartão já gasto entendido e sem dupla contagem**: limite,
  fatura atual, parcelas futuras, limite livre de verdade — e
  pagar a fatura nunca conta como gasto de novo.
- **Agentes que avisam sozinhos**: Vigia de cobranças, do futuro e
  do padrão, um aviso por vez, linguagem sem culpa.
- **Privacidade local**: dados só no aparelho, sem conta e sem
  servidor; IA opcional com a chave da própria pessoa. Concorrentes
  (assinatura + nuvem) guardam os dados fora do celular.
- **Gratuito**, sem paywall travando o essencial.

## Descrição curta (rascunho, até 80 caracteres)

> Quanto você pode gastar hoje — sem entregar seus dados a ninguém.

## Descrição longa (rascunho)

Você sabe quanto pode gastar hoje sem apertar o mês? O Atlas sabe.

O Atlas Finance te conhece por conversa: uma entrevista rápida,
uma pergunta de cada vez — tocando ou falando — sobre sua renda
(salário, vale, bicos e o que já caiu), comida do dia a dia
separada de lanche e delivery, feira, hábitos sem julgamento,
cartão já gasto, dívidas e sua meta com o caminho para conseguir
(à vista, financiamento, consórcio). No fim, seu retrato
financeiro e um plano com os seus números.

Depois, ele trabalha sozinho: detecta Pix e compras pelas
notificações do banco (só com sua permissão), sabe quanto falta
entrar no mês, mostra seu teto de gasto de hoje, avisa antes da
fatura fechar e aponta onde seu dinheiro vaza.

E o principal: seus dados ficam só no seu celular. Sem conta,
sem servidor, sem assinatura para o essencial. A IA é opcional e
usa a sua própria chave gratuita.

## Capturas ideais (lista para um dia)

1. Home simples: teto de hoje grande + "falta entrar: salário".
2. Entrevista: pergunta conversada com botões Sim/Não grandes.
3. Retrato financeiro final (valores ocultos ou de exemplo).
4. Cartão inteligente: barra de limite usado/livre real.
5. Detector de vazamento / plano de dívidas.
6. Tela de privacidade "Seus dados nunca saem do seu celular".

## O que dependeria de decisão do dono depois

- Conta de desenvolvedor Google Play (US$ 25, única) + verificação
  de identidade.
- Release assinado (AAB) com chave própria guardada com segurança.
- Teste fechado obrigatório para contas pessoais novas
  (12 testadores por 14 dias, regra atual da Play).
- Política de privacidade pública e declaração da permissão de
  acesso a notificações (justificativa: detectar movimentações
  para controle pessoal, processado no aparelho; risco de recusa
  existe — alternativa é publicar sem detecção automática).
- Modelo de cobrança, se um dia houver premium (estrutura já
  desenhada no código, desligada: ver `PremiumPlan`).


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
