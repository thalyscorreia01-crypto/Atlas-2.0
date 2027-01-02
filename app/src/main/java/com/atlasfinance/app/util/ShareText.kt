package com.atlasfinance.app.util

/**
 * Compartilhamento orgânico (preparação de produto, 1.4.1).
 *
 * O retrato financeiro é o momento "uau" da entrevista: a pessoa
 * pode compartilhar um resumo bonito como texto. Por padrão os
 * valores sensíveis ficam OCULTOS (só percentuais e a sobra em
 * faixa); mostrar valores é escolha explícita dela. Nada é enviado
 * a servidor nem rastreado: é o compartilhamento do próprio
 * Android, para onde ela quiser.
 */
object ShareText {

    const val INVITE_TEXT =
        "Estou usando o Atlas Finance para organizar meu dinheiro: " +
            "ele faz uma entrevista rápida, monta meu retrato " +
            "financeiro e me diz quanto posso gastar por dia. " +
            "Meus dados ficam só no meu celular. Vale testar!"

    fun portraitShare(a: InterviewAnswers, hideValues: Boolean = true): String {
        val p = InterviewLogic.portrait(a)
        fun value(amount: Double): String =
            if (hideValues) "•••" else Money.formatBrl(amount)
        fun line(label: String, amount: Double, percent: Double): String =
            if (amount <= 0) "" else
                "• $label: ${value(amount)} " +
                    "(${InterviewLogic.percentLabel(percent)} do que entra)\n"
        val leftoverLine = when {
            p.income <= 0 -> "Estou mapeando meus gastos com o Atlas."
            p.leftover >= 0 ->
                "Sobram ${value(p.leftover)} por mês no meu ritmo atual" +
                    if (hideValues) "." else
                        " — teto de ${Money.formatBrl(p.dailyAllowance)} por dia."
            else ->
                "Hoje sai mais do que entra, e já tenho um plano " +
                    "para fechar esse buraco."
        }
        return buildString {
            append("Meu retrato financeiro no Atlas Finance 📊\n\n")
            if (p.income > 0) {
                append("• Entra por mês: ${value(p.income)}\n")
            }
            append(line("Essencial", p.essential, p.essentialPercent))
            append(line("Comida de verdade", p.dailyFood, p.dailyFoodPercent))
            append(
                line(
                    "Lanche + delivery", p.snacksDelivery,
                    p.snacksDeliveryPercent
                )
            )
            append(line("Hábitos", p.habits, p.habitsPercent))
            append(line("Dia a dia", p.lifestyle, p.lifestylePercent))
            append("\n").append(leftoverLine)
            if (a.hasGoal && a.goalName.isNotBlank()) {
                append("\nMinha meta: ${a.goalName}.")
            }
            append(
                "\n\nFeito com o Atlas Finance — meus dados ficam " +
                    "só no meu celular."
            )
        }
    }
}

/**
 * Estrutura para monetização FUTURA — só desenho, nada ativo.
 *
 * Decisão do dono (2027-01-02): ainda não publicar, sem conta de
 * desenvolvedor, sem paywall e sem travar nada que hoje é gratuito.
 * Quando/se ele decidir, um plano premium poderia incluir:
 * - IA integrada sem a pessoa precisar da própria chave;
 * - relatórios avançados e histórico longo;
 * - backup criptografado na nuvem (opt-in).
 * O núcleo (entrevista, retrato, teto diário, detecção por
 * notificações, coach local) continuaria gratuito: é o que gera
 * confiança e indicação. Hoje existe apenas a tela discreta
 * "Atlas Premium (em breve)" nas Configurações, com registro de
 * interesse salvo só neste aparelho — sem coletar e-mail, sem
 * enviar nada, sem tela de pagamento.
 */
object PremiumPlan {
    const val ENABLED = false
    val futureFeatures = listOf(
        "IA integrada, sem precisar da sua própria chave",
        "Relatórios avançados do seu dinheiro",
        "Backup criptografado na nuvem (opcional)"
    )
}
