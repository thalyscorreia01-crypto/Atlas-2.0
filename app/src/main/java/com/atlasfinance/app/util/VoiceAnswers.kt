package com.atlasfinance.app.util

import java.text.Normalizer

/**
 * Interpretador de respostas faladas da entrevista (pt-BR).
 *
 * Entende respostas simples: "sim", "não", "não gasto com isso",
 * "gasto uns 300", "dois mil e quinhentos", "moro sozinho",
 * "divido as contas". É cálculo puro e testável: o reconhecimento
 * em si é do próprio Android (nada de áudio gravado ou enviado
 * para servidor pelo Atlas), e a pessoa confirma na tela antes
 * de avançar — botões e campo continuam sempre disponíveis.
 */
data class SpokenAnswer(
    val raw: String,
    /** true = sim, false = não, null = não deu para saber. */
    val yes: Boolean?,
    /** Valor em dinheiro citado, se houver. */
    val amount: Double?,
    /** Mora sozinho (true) / divide a casa (false), se citado. */
    val livesAlone: Boolean?
)

object VoiceAnswers {

    private val noPhrases = listOf(
        "nao gasto", "nao tenho", "nao uso", "nao peco", "nao faco",
        "nao compro", "nao bebo", "nao fumo", "nao jogo", "nao pago",
        "nunca", "nenhum", "nenhuma", "zero", "nada"
    )

    private val yesWords = setOf(
        "sim", "tenho", "gasto", "uso", "peco", "faco", "compro",
        "bebo", "fumo", "jogo", "pago", "quero", "moro", "divido",
        "compartilho", "trabalho"
    )

    private val units = mapOf(
        "um" to 1.0, "uma" to 1.0, "dois" to 2.0, "duas" to 2.0,
        "tres" to 3.0, "quatro" to 4.0, "cinco" to 5.0, "seis" to 6.0,
        "sete" to 7.0, "oito" to 8.0, "nove" to 9.0, "dez" to 10.0,
        "onze" to 11.0, "doze" to 12.0, "treze" to 13.0,
        "quatorze" to 14.0, "quinze" to 15.0, "dezesseis" to 16.0,
        "dezessete" to 17.0, "dezoito" to 18.0, "dezenove" to 19.0,
        "vinte" to 20.0, "trinta" to 30.0, "quarenta" to 40.0,
        "cinquenta" to 50.0, "sessenta" to 60.0, "setenta" to 70.0,
        "oitenta" to 80.0, "noventa" to 90.0,
        "cem" to 100.0, "cento" to 100.0, "duzentos" to 200.0,
        "trezentos" to 300.0, "quatrocentos" to 400.0,
        "quinhentos" to 500.0, "seiscentos" to 600.0,
        "setecentos" to 700.0, "oitocentos" to 800.0,
        "novecentos" to 900.0
    )

    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9., ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun parse(raw: String): SpokenAnswer {
        val text = normalize(raw)
        if (text.isBlank()) return SpokenAnswer(raw, null, null, null)
        val words = text.split(" ")

        val livesAlone = when {
            "sozinho" in words || "sozinha" in words -> true
            "divido" in words || "compartilho" in words ||
                "familia" in words && "moro" in words -> false
            else -> null
        }

        val amount = parseAmount(text, words)

        val isNo = words.firstOrNull() == "nao" ||
            noPhrases.any { text.contains(it) }
        val yes = when {
            isNo -> false
            words.any { it in yesWords } -> true
            amount != null && amount > 0 -> true
            else -> null
        }
        return SpokenAnswer(
            raw = raw,
            yes = yes,
            // "não gasto" zera a categoria: é resposta válida.
            amount = if (yes == false) 0.0 else amount,
            livesAlone = livesAlone
        )
    }

    /**
     * Valor citado: dígitos ("300", "1.500", "2,50") ou por extenso
     * ("trezentos", "dois mil e quinhentos", "mil e duzentos").
     */
    fun parseAmount(text: String, words: List<String>): Double? {
        // Dígitos primeiro (formato brasileiro).
        Regex("""\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?|\d+(?:,\d{1,2})?""")
            .find(text)?.value?.let { digits ->
                Money.parseBrl(digits)?.let { return it }
            }
        // Por extenso.
        var total = 0.0
        var current = 0.0
        var found = false
        for (word in words) {
            when {
                word == "mil" -> {
                    current = if (current == 0.0) 1000.0 else current * 1000.0
                    total += current
                    current = 0.0
                    found = true
                }
                word in units -> {
                    current += units.getValue(word)
                    found = true
                }
                word == "e" || word == "reais" || word == "real" ||
                    word == "uns" || word == "umas" || word == "cerca" ||
                    word == "de" -> Unit
                else -> {
                    if (found) break
                }
            }
        }
        val value = total + current
        return if (found && value > 0) value else null
    }
}
