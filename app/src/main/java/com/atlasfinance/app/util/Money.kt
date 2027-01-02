package com.atlasfinance.app.util

import java.text.NumberFormat
import java.util.Locale

/**
 * Parser/formatador de valores monetários em formato brasileiro.
 *
 * Aceita, entre outros:
 *  - "1.234,56"   (milhar com ponto, decimal com vírgula)
 *  - "1.234.567,89"
 *  - "1234,56" e "1234.56"
 *  - "R$ 1.234,56"
 *  - "0,99", "10", "10,5"
 *  - "1.234"      (milhar sem centavos)
 *
 * Rejeita texto vazio, letras, separadores malformados (ex.: "12.34,56",
 * "1,2,3") e valores não finitos. Retorna null nesses casos.
 *
 * Observação: os valores continuam sendo Double nesta versão; a migração
 * para centavos inteiros fica como trabalho futuro (ver CHANGES.md).
 */
object Money {

    private val ptBr: Locale = Locale("pt", "BR")

    // Valor precedido de R$ dentro de um texto maior (notificações).
    // O lookahead evita truncar valor malformado ("R$ 12.34,56" não
    // vira 12,34; "R$ 10,999" não vira 10,99): ou casa inteiro ou nada.
    private val amountInTextRegex = Regex(
        """(?i)(-)?\s*R\$\s*(\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?|\d+(?:[.,]\d{1,2})?)(?![\d.,])"""
    )

    fun parseBrl(raw: String?): Double? {
        if (raw == null) return null
        var s = raw.trim()
            .replace("\u00A0", "")
            .replace("\u202F", "")
            .replace(" ", "")
        if (s.isEmpty()) return null

        // Remove prefixo de moeda, se houver.
        s = s.replace(Regex("(?i)^R\\$"), "")
        if (s.isEmpty()) return null

        // Sinal opcional.
        var sign = 1.0
        when {
            s.startsWith("-") -> {
                sign = -1.0
                s = s.drop(1)
            }
            s.startsWith("+") -> s = s.drop(1)
        }
        if (s.isEmpty() || s.any { !it.isDigit() && it != '.' && it != ',' }) return null

        val normalized: String = when {
            // Tem vírgula: ela é o separador decimal; pontos são milhar.
            s.contains(',') -> {
                val parts = s.split(',')
                if (parts.size != 2) return null
                val intPart = parts[0]
                val fracPart = parts[1]
                if (fracPart.isEmpty() || fracPart.length > 2 || !fracPart.all { it.isDigit() }) return null
                val intDigits = parseGroupedInteger(intPart) ?: return null
                "$intDigits.$fracPart"
            }
            // Só ponto(s): decide entre milhar e decimal.
            s.contains('.') -> {
                val parts = s.split('.')
                when {
                    // "1.234" / "1.234.567": grupos de milhar, sem centavos.
                    parts.size > 1 && parts.drop(1).all { it.length == 3 } &&
                        parts[0].length in 1..3 && parts.all { p -> p.all { it.isDigit() } } ->
                        parts.joinToString("")
                    // "1234.56" / "10.5": ponto decimal.
                    parts.size == 2 && parts[0].isNotEmpty() &&
                        parts[1].length in 1..2 &&
                        parts.all { p -> p.all { it.isDigit() } } ->
                        s
                    else -> return null
                }
            }
            else -> s // só dígitos
        }

        val value = normalized.toDoubleOrNull() ?: return null
        if (!value.isFinite()) return null
        return sign * value
    }

    /** Valida a parte inteira, aceitando grupos de milhar com ponto. */
    private fun parseGroupedInteger(intPart: String): String? {
        if (intPart.isEmpty()) return null
        if (!intPart.contains('.')) {
            return if (intPart.all { it.isDigit() }) intPart else null
        }
        val groups = intPart.split('.')
        if (groups[0].length !in 1..3) return null
        if (groups.drop(1).any { it.length != 3 }) return null
        if (groups.any { g -> g.isEmpty() || !g.all { it.isDigit() } }) return null
        return groups.joinToString("")
    }

    /**
     * Extrai o primeiro valor monetário precedido de "R$" em um texto
     * (ex.: notificação bancária). Retorna null se não encontrar.
     */
    fun extractBrl(text: String): Double? {
        val match = amountInTextRegex.find(text) ?: return null
        val value = parseBrl(match.groupValues[2]) ?: return null
        return if (match.groupValues[1] == "-") -value else value
    }

    fun formatBrl(value: Double): String =
        if (value.isFinite()) {
            NumberFormat.getCurrencyInstance(ptBr).format(value)
        } else {
            "R$ 0,00"
        }
}
