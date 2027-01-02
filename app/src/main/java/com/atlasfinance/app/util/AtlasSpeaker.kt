package com.atlasfinance.app.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

/**
 * Voz do Atlas (TTS do próprio Android, sem serviço pago e sem
 * chave embutida).
 *
 * Melhorias da 1.4.1 contra a voz "robotizada" da 1.4.0, que usava
 * a voz padrão do aparelho, na velocidade padrão, lendo dígitos:
 * - escolhe a melhor voz pt-BR disponível (qualidade alta e, quando
 *   existe, voz de rede/neural), ou a que a pessoa escolheu nas
 *   Configurações;
 * - fala um pouco mais devagar que o padrão, com tom natural;
 * - quebra o texto em trechos com pausa curta entre eles e fala
 *   números por extenso (ver [SpokenText]);
 * - para na hora quando a pessoa toca em qualquer botão ou começa
 *   a responder falando — nunca fala por cima dela.
 *
 * Limite honesto: TTS do Android não vira voz humana perfeita sem
 * serviço pago; isto é o melhor que o aparelho oferece de graça.
 */
class AtlasSpeaker(
    context: Context,
    private val preferredVoiceName: String = "",
    private val onReady: (List<VoiceOption>) -> Unit = {}
) {
    data class VoiceOption(
        val name: String,
        val label: String,
        val networkRequired: Boolean,
        val quality: Int
    )

    private var engine: TextToSpeech? = null
    private var ready = false
    private var pendingText: String? = null
    private var options: List<VoiceOption> = emptyList()

    init {
        var created: TextToSpeech? = null
        created = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine = created
                configure(created)
                ready = true
                options = voiceOptions(created)
                onReady(options)
                pendingText?.let { speak(it) }
                pendingText = null
            }
        }
        engine = created
    }

    private fun configure(tts: TextToSpeech?) {
        tts ?: return
        val ptBr = Locale("pt", "BR")
        tts.language = ptBr
        // Um pouco mais devagar que o padrão soa bem menos robótico;
        // tom natural, sem afinar nem engrossar.
        tts.setSpeechRate(SPEECH_RATE)
        tts.setPitch(1.0f)
        val voices = runCatching { tts.voices }.getOrNull().orEmpty()
        val chosen = voices.firstOrNull { it.name == preferredVoiceName }
            ?: bestVoice(voices)
        if (chosen != null) {
            runCatching { tts.voice = chosen }
        }
    }

    private fun localeMatch(voice: Voice): Int {
        val locale = voice.locale ?: return 0
        return when {
            locale.language == "pt" && locale.country == "BR" -> 2
            locale.language == "pt" -> 1
            else -> 0
        }
    }

    private fun bestVoice(voices: Set<Voice>): Voice? =
        voices.filter { localeMatch(it) > 0 }
            .maxByOrNull {
                SpokenText.voiceScore(
                    quality = it.quality,
                    latency = it.latency,
                    networkRequired = it.isNetworkConnectionRequired,
                    localeMatch = localeMatch(it)
                )
            }

    /** Vozes pt disponíveis, da melhor para a pior, sem duplicar nome. */
    fun voiceOptions(tts: TextToSpeech? = engine): List<VoiceOption> {
        val voices = runCatching { tts?.voices }.getOrNull().orEmpty()
        return voices
            .filter { localeMatch(it) > 0 }
            .sortedByDescending {
                SpokenText.voiceScore(
                    quality = it.quality,
                    latency = it.latency,
                    networkRequired = it.isNetworkConnectionRequired,
                    localeMatch = localeMatch(it)
                )
            }
            .distinctBy { it.name }
            .take(10)
            .map {
                VoiceOption(
                    name = it.name,
                    label = SpokenText.friendlyVoiceName(it.name),
                    networkRequired = it.isNetworkConnectionRequired,
                    quality = it.quality
                )
            }
    }

    fun setVoiceByName(name: String) {
        val tts = engine ?: return
        val voice = runCatching { tts.voices }.getOrNull()
            ?.firstOrNull { it.name == name } ?: return
        runCatching { tts.voice = voice }
    }

    /**
     * Fala o texto em trechos curtos com pausa entre eles. Se o
     * motor ainda está ligando, guarda e fala assim que ficar pronto.
     */
    fun speak(text: String) {
        val chunks = SpokenText.chunks(text)
        if (chunks.isEmpty()) return
        val tts = engine
        if (!ready || tts == null) {
            pendingText = text
            return
        }
        tts.stop()
        chunks.forEachIndexed { index, chunk ->
            val mode = if (index == 0) {
                TextToSpeech.QUEUE_FLUSH
            } else {
                TextToSpeech.QUEUE_ADD
            }
            tts.speak(chunk, mode, null, "atlas-$index")
            if (index < chunks.lastIndex) {
                tts.playSilentUtterance(
                    PAUSE_MS, TextToSpeech.QUEUE_ADD, "atlas-pause-$index"
                )
            }
        }
    }

    fun speakSample() {
        speak(
            "Oi, eu sou o Atlas. É assim que eu vou conversar com " +
                "você na entrevista, uma pergunta de cada vez."
        )
    }

    /** Para de falar na hora (toque em botão, resposta por voz...). */
    fun stop() {
        pendingText = null
        runCatching { engine?.stop() }
    }

    fun shutdown() {
        stop()
        runCatching { engine?.shutdown() }
        engine = null
        ready = false
    }

    companion object {
        const val SPEECH_RATE = 0.92f
        const val PAUSE_MS = 220L
    }
}
