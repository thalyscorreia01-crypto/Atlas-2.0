package com.atlasfinance.app.util

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Texto pensado para ser FALADO (1.4.1): o TTS do Android soa
 * robotizado quando lê dígitos, "R$", "%" e frases longas sem pausa.
 * Aqui os números viram palavras ("mil e quinhentos reais"), a
 * pontuação vira pausa de verdade e o texto é quebrado em trechos
 * curtos para o motor respirar entre eles. Lógica pura e testável.
 */
object SpokenText {

    private val units = arrayOf(
        "zero", "um", "dois", "três", "quatro", "cinco", "seis",
        "sete", "oito", "nove", "dez", "onze", "doze", "treze",
        "quatorze", "quinze", "dezesseis", "dezessete", "dezoito",
        "dezenove"
    )
    private val tens = arrayOf(
        "", "", "vinte", "trinta", "quarenta", "cinquenta",
        "sessenta", "setenta", "oitenta", "noventa"
    )
    private val hundreds = arrayOf(
        "", "cento", "duzentos", "trezentos", "quatrocentos",
        "quinhentos", "seiscentos", "setecentos", "oitocentos",
        "novecentos"
    )

    /** Número inteiro por extenso em pt-BR (0 até milhões). */
    fun numberToWords(value: Long): String {
        if (value < 0) return "menos " + numberToWords(-value)
        if (value < 20) return units[value.toInt()]
        if (value < 100) {
            val rest = (value % 10).toInt()
            return tens[(value / 10).toInt()] +
                if (rest > 0) " e " + units[rest] else ""
        }
        if (value < 1000) {
            if (value == 100L) return "cem"
            val rest = value % 100
            return hundreds[(value / 100).toInt()] +
                if (rest > 0) " e " + numberToWords(rest) else ""
        }
        if (value < 1_000_000) {
            val thousands = value / 1000
            val rest = value % 1000
            val head = if (thousands == 1L) "mil"
            else numberToWords(thousands) + " mil"
            return head + when {
                rest == 0L -> ""
                rest < 100 || rest % 100 == 0L ->
                    " e " + numberToWords(rest)
                else -> " " + numberToWords(rest)
            }
        }
        val millions = value / 1_000_000
        val rest = value % 1_000_000
        val head = if (millions == 1L) "um milhão"
        else numberToWords(millions) + " milhões"
        return head + if (rest > 0) " e " + numberToWords(rest) else ""
    }

    /** "mil e quinhentos reais", "um real", "dois reais e cinquenta centavos". */
    fun moneyToWords(value: Double): String {
        val cents = (abs(value) * 100).roundToLong()
        val reais = cents / 100
        val centavos = (cents % 100).toInt()
        val sign = if (value < 0) "menos " else ""
        val reaisPart = when {
            reais == 0L && centavos > 0 -> ""
            reais == 1L -> "um real"
            else -> numberToWords(reais) + " reais"
        }
        val centPart = when {
            centavos == 0 -> ""
            centavos == 1 -> "um centavo"
            else -> numberToWords(centavos.toLong()) + " centavos"
        }
        return sign + listOf(reaisPart, centPart)
            .filter { it.isNotBlank() }
            .joinToString(" e ")
            .ifBlank { "zero reais" }
    }

    /**
     * Converte texto de tela em texto falável: R$ vira valor por
     * extenso, % vira "por cento", números soltos viram palavras,
     * emojis e símbolos somem.
     */
    fun speakable(text: String): String {
        var result = text
        // R$ 1.234,56 / R$ 300 / R$ 2,50
        result = Regex("""R\$\s*([\d.]+(?:,\d{1,2})?)""")
            .replace(result) { match ->
                val value = Money.parseBrl(match.groupValues[1]) ?: 0.0
                moneyToWords(value)
            }
        // 18% -> dezoito por cento
        result = Regex("""(\d+(?:,\d+)?)\s*%""").replace(result) { match ->
            val raw = match.groupValues[1].replace(',', '.')
            val value = raw.toDoubleOrNull() ?: 0.0
            if (value == value.toLong().toDouble()) {
                numberToWords(value.toLong()) + " por cento"
            } else {
                speakDecimal(value) + " por cento"
            }
        }
        // 3x -> três vezes
        result = Regex("""\b(\d+)\s*x\b""").replace(result) { match ->
            numberToWords(match.groupValues[1].toLong()) + " vezes"
        }
        // Números restantes (1.500, 300, 2,5)
        result = Regex("""\b\d{1,3}(?:\.\d{3})+(?:,\d+)?\b|\b\d+,\d+\b|\b\d+\b""")
            .replace(result) { match ->
                val value = Money.parseBrl(match.value)
                when {
                    value == null -> match.value
                    value == value.toLong().toDouble() ->
                        numberToWords(value.toLong())
                    else -> speakDecimal(value)
                }
            }
        result = result
            .replace("👋", "").replace("🤖", "").replace("😖", "")
            .replace("😐", "").replace("😌", "").replace("•", ",")
            .replace("/", " ou ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return result
    }

    private fun speakDecimal(value: Double): String {
        val whole = value.toLong()
        val fraction = ((value - whole) * 100).roundToLong()
        return if (fraction == 0L) {
            numberToWords(whole)
        } else {
            numberToWords(whole) + " vírgula " + numberToWords(fraction)
        }
    }

    /**
     * Quebra o texto falável em trechos curtos (frases e, se a frase
     * for longa, nas vírgulas) para o TTS pausar entre eles em vez de
     * despejar tudo de uma vez.
     */
    fun chunks(text: String, maxLength: Int = 110): List<String> {
        val spoken = speakable(text)
        if (spoken.isBlank()) return emptyList()
        val sentences = Regex("""[^.!?…]+[.!?…]*""")
            .findAll(spoken)
            .map { it.value.trim() }
            .filter { it.isNotBlank() }
            .toList()
        val result = mutableListOf<String>()
        for (sentence in sentences) {
            if (sentence.length <= maxLength) {
                result += sentence
            } else {
                var current = ""
                for (part in sentence.split(Regex("""(?<=,|;|—|–)\s+"""))) {
                    val piece = part.trim()
                    if (piece.isBlank()) continue
                    current = when {
                        current.isBlank() -> piece
                        current.length + 1 + piece.length <= maxLength ->
                            "$current $piece"
                        else -> {
                            result += current
                            piece
                        }
                    }
                }
                if (current.isNotBlank()) result += current
            }
        }
        return result.ifEmpty { listOf(spoken) }
    }

    /**
     * Pontuação de uma voz do aparelho: qualidade manda, voz de rede
     * (geralmente neural) ganha bônus, latência alta perde. Usado
     * para escolher a melhor voz pt-BR automaticamente e ordenar a
     * lista nas Configurações.
     */
    fun voiceScore(
        quality: Int,
        latency: Int,
        networkRequired: Boolean,
        localeMatch: Int
    ): Int {
        // quality/latency do Android: 100..500 (maior qualidade = melhor,
        // maior latência = pior). localeMatch: 2 = pt-BR, 1 = pt, 0 = outro.
        var score = quality * 2 - latency / 2 + localeMatch * 1000
        if (networkRequired) score += 150
        return score
    }

    /** Nome amigável de uma voz ("pt-br-x-afs#female_1-local" -> "afs"). */
    fun friendlyVoiceName(rawName: String): String {
        val cleaned = rawName.lowercase()
            .removePrefix("pt-br-").removePrefix("pt_br_")
            .removePrefix("pt-").removePrefix("pt_")
            .substringBefore("#")
            .removePrefix("x-").removePrefix("x_")
            .removeSuffix("-local").removeSuffix("-network")
            .removeSuffix("_local").removeSuffix("_network")
            .replace('-', ' ').replace('_', ' ')
            .trim()
        return cleaned.ifBlank { rawName }
    }
}
