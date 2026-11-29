package com.wl.pacebeat.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import com.wl.pacebeat.data.CountdownConfig
import com.wl.pacebeat.data.CountdownSound
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/** Countdown audio follows the workout clock; it never advances or extends a segment. */
class CountdownAudio(
    private val context: Context,
    private val onError: (String) -> Unit = {}
) {
    private var config = CountdownConfig(enabled = false)
    private var track: AudioTrack? = null
    private var media: MediaPlayer? = null
    private var prepared = false
    private var paused = false
    private var lastSecond = -1
    private var remainingMs = 0L
    private var volume = 0.7f
    private var ttsReady = false
    private var ttsInitialized = false
    private var tts: TextToSpeech? = null
    var isActive = false
        private set

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsInitialized = true
            if (status == TextToSpeech.SUCCESS) {
                val result = tts?.setLanguage(Locale.SIMPLIFIED_CHINESE)
                ttsReady = result != null && result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
                tts?.setSpeechRate(1.12f)
            }
        }
    }

    fun start(value: CountdownConfig, remaining: Long, soundVolume: Float, loopFile: Boolean = false) {
        stop()
        if (value.remainingSecond(remaining) == null) return
        config = value
        remainingMs = remaining
        volume = soundVolume.coerceIn(0f, 1f)
        isActive = true
        when (config.sound) {
            CountdownSound.VOICE -> {
                if (ttsInitialized && !ttsReady) fallback("系统中文语音不可用，已改用提示音")
            }
            CountdownSound.MUSIC -> runCatching {
                playPcm(CountdownSynth.music(config.seconds))
            }.onFailure { fallback("短音乐无法播放，已改用提示音") }
            CountdownSound.FILE -> playFile(loopFile)
            else -> Unit
        }
        tick(remaining)
    }

    fun tick(remaining: Long) {
        if (!isActive || paused) return
        remainingMs = remaining
        val second = config.remainingSecond(remaining) ?: run { stop(); return }
        if (second == lastSecond) return
        lastSecond = second
        when (config.sound) {
            CountdownSound.VOICE -> {
                if (ttsReady) {
                    val words = listOf("零", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十")
                    val parameters = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume) }
                    val result = tts?.speak(words[second.coerceIn(1, 10)], TextToSpeech.QUEUE_FLUSH, parameters, "countdown_$second")
                    if (result == TextToSpeech.ERROR) fallback("系统中文语音无法播放，已改用提示音")
                } else {
                    playTone(second)
                }
            }
            CountdownSound.TONE -> playTone(second)
            else -> Unit
        }
    }

    private fun playTone(second: Int) {
        runCatching { playPcm(CountdownSynth.tone(if (second == 1) 1100.0 else 780.0)) }
    }

    private fun playFile(loop: Boolean) {
        runCatching {
            val name = config.audioFile ?: error("missing file")
            val file = LocalAudioStore.file(context, name)
            require(file.isFile && file.length() > 0)
            val player = MediaPlayer()
            media = player
            player.setAudioAttributes(attributes())
            player.setDataSource(file.absolutePath)
            player.isLooping = loop
            player.setVolume(volume, volume)
            player.setOnPreparedListener {
                if (media === player && isActive) {
                    prepared = true
                    if (!paused) player.start()
                }
            }
            player.setOnErrorListener { _, _, _ ->
                if (media === player && isActive) fallback("自定义音频无法播放，已改用提示音")
                true
            }
            player.prepareAsync()
        }.onFailure { fallback("自定义音频无法读取，已改用提示音") }
    }

    private fun fallback(message: String) {
        runCatching { media?.release() }
        media = null
        prepared = false
        config = config.copy(sound = CountdownSound.TONE)
        lastSecond = -1
        onError(message)
        tick(remainingMs)
    }

    private fun playPcm(pcm: ShortArray) {
        runCatching { track?.stop() }
        runCatching { track?.release() }
        track = null
        val created = AudioTrack.Builder()
            .setAudioAttributes(attributes())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(CountdownSynth.SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(maxOf(pcm.size * 2, AudioTrack.getMinBufferSize(
                CountdownSynth.SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)))
            .build()
        track = created
        created.write(pcm, 0, pcm.size)
        created.setVolume(volume)
        created.play()
    }

    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
        runCatching { track?.setVolume(volume) }
        runCatching { media?.setVolume(volume, volume) }
        if (volume == 0f) runCatching { tts?.stop() }
    }

    fun pause() {
        if (!isActive) return
        paused = true
        runCatching { track?.pause() }
        if (prepared) runCatching { media?.pause() }
        runCatching { tts?.stop() }
    }

    fun resume() {
        if (!isActive || !paused) return
        paused = false
        lastSecond = -1
        if (config.sound == CountdownSound.MUSIC) runCatching { track?.play() }
        if (prepared) runCatching { media?.start() }
    }

    fun stop() {
        isActive = false
        paused = false
        lastSecond = -1
        prepared = false
        runCatching { track?.stop() }
        runCatching { track?.release() }
        track = null
        runCatching { media?.release() }
        media = null
        runCatching { tts?.stop() }
    }

    fun close() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }

    private fun attributes() = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
}

/** Original, locally synthesized cues; no downloaded music is needed. */
object CountdownSynth {
    const val SAMPLE_RATE = 22050
    fun tone(frequency: Double): ShortArray = ShortArray((SAMPLE_RATE * 0.16).toInt()) { i ->
        val t = i.toDouble() / SAMPLE_RATE
        (sin(2 * PI * frequency * t) * 12000 * (1 - t / 0.16) * minOf(1.0, t / 0.006)).toInt().toShort()
    }

    fun music(seconds: Int): ShortArray {
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        return ShortArray(SAMPLE_RATE * seconds.coerceIn(1, 10)) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val within = t % 0.5
            val frequency = notes[((t / 0.5).toInt()) % notes.size]
            val envelope = minOf(1.0, within / 0.008) * (1 - within / 0.5)
            ((sin(2 * PI * frequency * t) + sin(2 * PI * frequency * 2 * t) * 0.18) * envelope * 10000).toInt().toShort()
        }
    }
}
