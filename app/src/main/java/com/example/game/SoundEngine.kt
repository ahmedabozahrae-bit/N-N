package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Procedural PCM audio synthesizer reproducing the Hijaz Maqam plucks,
 * frame-drum thumps, reed-pen brush noise sweeps, and brass bells from the original WebAudio engine.
 */
class SoundEngine(private val storage: GameStorage) {
    private val sampleRate = 22050
    private val twoPi = (2.0 * PI).toFloat()

    @Volatile
    private var muted: Boolean = storage.loadMuted()

    @Volatile
    private var running = true

    private sealed class Voice(
        val delaySamples: Int,
        val durationSamples: Int
    ) {
        var samplePos: Int = -delaySamples

        abstract fun nextSample(): Float
        fun isFinished(): Boolean = samplePos >= durationSamples
    }

    private class PluckVoice(
        delaySamples: Int,
        durationSamples: Int,
        private val freq: Float,
        private val volume: Float,
        private val brightness: Float,
        private val sr: Int
    ) : Voice(delaySamples, durationSamples) {
        private var phase1 = 0f
        private var phase2 = 0f
        private var lpState = 0f
        private val twoPi = (2.0 * PI).toFloat()

        override fun nextSample(): Float {
            val pos = samplePos++
            if (pos < 0) return 0f
            val t = pos.toFloat() / durationSamples.toFloat()
            val attack = min(1f, pos / (0.008f * sr))
            val env = attack * exp(-t * 5.2f)
            val harmEnv = exp(-t * 7.5f) * 0.28f

            phase1 += twoPi * freq / sr
            if (phase1 > twoPi) phase1 -= twoPi
            phase2 += twoPi * (freq * 2f) / sr
            if (phase2 > twoPi) phase2 -= twoPi

            // Triangle approximation + 2nd harmonic
            val normP = phase1 / twoPi
            val tri = 1f - 4f * kotlin.math.abs(normP - 0.5f)
            val raw = tri + sin(phase2) * harmEnv

            // Sweeping lowpass
            val cutoffStart = min(freq * brightness, 6400f)
            val cutoffEnd = max(freq * 1.15f, 220f)
            val cutoff = cutoffStart * exp((-t * kotlin.math.ln((cutoffStart / cutoffEnd).toDouble())).toFloat())
            val alpha = (twoPi * cutoff / sr).let { it / (it + 1f) }
            lpState += alpha * (raw - lpState)

            return lpState * env * volume
        }
    }

    private class DrumVoice(
        delaySamples: Int,
        durationSamples: Int,
        private val startFreq: Float,
        private val endFreq: Float,
        private val volume: Float,
        private val sr: Int
    ) : Voice(delaySamples, durationSamples) {
        private var phase = 0f
        private val twoPi = (2.0 * PI).toFloat()

        override fun nextSample(): Float {
            val pos = samplePos++
            if (pos < 0) return 0f
            val t = pos.toFloat() / durationSamples.toFloat()
            val attack = min(1f, pos / (0.006f * sr))
            val env = attack * exp(-t * 5.6f)
            val freq = startFreq * exp((-t * kotlin.math.ln((startFreq / max(40f, endFreq)).toDouble())).toFloat())
            phase += twoPi * freq / sr
            if (phase > twoPi) phase -= twoPi
            return sin(phase) * env * volume
        }
    }

    private class BrushNoiseVoice(
        delaySamples: Int,
        durationSamples: Int,
        private val freqStart: Float,
        private val freqEnd: Float,
        private val volume: Float,
        private val q: Float,
        private val sr: Int
    ) : Voice(delaySamples, durationSamples) {
        private var prevNoise = 0f
        private var bpOut = 0f
        private var lpOut = 0f
        private val twoPi = (2.0 * PI).toFloat()

        override fun nextSample(): Float {
            val pos = samplePos++
            if (pos < 0) return 0f
            val t = pos.toFloat() / durationSamples.toFloat()
            val attack = min(1f, pos / (0.014f * sr))
            val env = attack * exp(-t * 4.8f)

            val white = Random.nextFloat() * 2f - 1f
            prevNoise = prevNoise * 0.45f + white * 0.55f

            val freq = freqStart * exp((-t * kotlin.math.ln((freqStart / max(80f, freqEnd)).toDouble())).toFloat())
            val w0 = (twoPi * freq / sr).coerceIn(0.02f, 1.4f)
            lpOut += w0 * (prevNoise - lpOut)
            bpOut = (prevNoise - lpOut) * (0.65f + q * 0.15f)
            return bpOut * env * volume
        }
    }

    private class SineGlideVoice(
        delaySamples: Int,
        durationSamples: Int,
        private val startFreq: Float,
        private val endFreq: Float,
        private val volume: Float,
        private val isSquare: Boolean,
        private val sr: Int
    ) : Voice(delaySamples, durationSamples) {
        private var phase = 0f
        private val twoPi = (2.0 * PI).toFloat()

        override fun nextSample(): Float {
            val pos = samplePos++
            if (pos < 0) return 0f
            val t = pos.toFloat() / durationSamples.toFloat()
            val attack = min(1f, pos / (0.008f * sr))
            val env = attack * exp(-t * 5.2f)
            val freq = startFreq + (endFreq - startFreq) * t
            phase += twoPi * freq / sr
            if (phase > twoPi) phase -= twoPi
            val wave = if (isSquare) {
                if (phase < PI) 0.55f else -0.55f
            } else {
                sin(phase)
            }
            return wave * env * volume
        }
    }

    private val pendingVoices = ConcurrentLinkedQueue<Voice>()
    private val activeVoices = ArrayList<Voice>(64)
    private var audioTrack: AudioTrack? = null

    init {
        startMixerThread()
    }

    private fun startMixerThread() {
        thread(isDaemon = true, name = "NunAudioSynth") {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val chunkSamples = 512
            val bufferBytes = max(minBuf, chunkSamples * 2 * 2)
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                null
            } ?: return@thread

            audioTrack = track
            try {
                track.play()
            } catch (_: Exception) {
                return@thread
            }

            val pcm = ShortArray(chunkSamples)
            while (running) {
                while (true) {
                    val v = pendingVoices.poll() ?: break
                    if (activeVoices.size < 48) {
                        activeVoices.add(v)
                    }
                }

                if (activeVoices.isEmpty() || muted) {
                    if (muted) activeVoices.clear()
                    try {
                        Thread.sleep(16)
                    } catch (_: InterruptedException) {
                        break
                    }
                    continue
                }

                for (i in 0 until chunkSamples) {
                    var sum = 0f
                    var j = activeVoices.size - 1
                    while (j >= 0) {
                        val v = activeVoices[j]
                        sum += v.nextSample()
                        if (v.isFinished()) {
                            activeVoices.removeAt(j)
                        }
                        j--
                    }
                    val softClipped = tanh(sum.toDouble()).toFloat()
                    pcm[i] = (softClipped * 30000f).toInt().coerceIn(-32767, 32767).toShort()
                }
                track.write(pcm, 0, pcm.size)
            }

            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    fun isMuted(): Boolean = muted

    fun setMuted(value: Boolean) {
        muted = value
        storage.saveMuted(value)
    }

    fun toggleMuted(): Boolean {
        setMuted(!muted)
        if (!muted) {
            playUiTap()
        }
        return muted
    }

    fun dispose() {
        running = false
    }

    private fun pluck(freq: Float, delaySec: Float, durSec: Float, vol: Float, brightness: Float = 2.6f) {
        if (muted) return
        pendingVoices.add(
            PluckVoice(
                (delaySec * sampleRate).toInt(),
                max(64, (durSec * sampleRate).toInt()),
                freq,
                vol * 1.6f,
                brightness,
                sampleRate
            )
        )
    }

    private fun drum(delaySec: Float, startFreq: Float, endFreq: Float, durSec: Float, vol: Float) {
        if (muted) return
        pendingVoices.add(
            DrumVoice(
                (delaySec * sampleRate).toInt(),
                max(64, (durSec * sampleRate).toInt()),
                startFreq,
                endFreq,
                vol * 1.5f,
                sampleRate
            )
        )
    }

    private fun brush(delaySec: Float, durSec: Float, freqStart: Float, freqEnd: Float, vol: Float, q: Float = 1.6f) {
        if (muted) return
        pendingVoices.add(
            BrushNoiseVoice(
                (delaySec * sampleRate).toInt(),
                max(64, (durSec * sampleRate).toInt()),
                freqStart,
                freqEnd,
                vol * 1.6f,
                q,
                sampleRate
            )
        )
    }

    private fun glide(delaySec: Float, startFreq: Float, endFreq: Float, durSec: Float, vol: Float, isSquare: Boolean = false) {
        if (muted) return
        pendingVoices.add(
            SineGlideVoice(
                (delaySec * sampleRate).toInt(),
                max(64, (durSec * sampleRate).toInt()),
                startFreq,
                endFreq,
                vol * 1.4f,
                isSquare,
                sampleRate
            )
        )
    }

    fun playUiTap() {
        pluck(587.33f, 0f, 0.11f, 0.08f, 2.0f)
    }

    fun playLaunch(power: Float = 1f) {
        brush(0f, 0.14f, 520f, 1950f * power, 0.09f, 1.8f)
        drum(0f, 175f * power, 78f, 0.15f, 0.14f)
        pluck(293.66f, 0f, 0.34f, 0.09f, 2.2f)
        pluck(440.0f, 0.028f, 0.32f, 0.08f, 2.8f)
    }

    fun playSnapWhoosh() {
        brush(0f, 0.11f, 680f, 2400f, 0.08f, 2.1f)
        drum(0f, 210f, 120f, 0.075f, 0.06f)
    }

    fun playCradleCatch() {
        drum(0f, 150f, 92f, 0.12f, 0.09f)
        brush(0f, 0.08f, 900f, 380f, 0.05f, 1.5f)
    }

    fun playCupBounce(combo: Int) {
        val lift = min(combo, 10) * 14f
        drum(0f, 185f + lift, 86f, 0.14f, 0.14f)
        val freq = GameConstants.HIJAZ_FREQS[min(combo, 7).coerceAtLeast(0)]
        pluck(freq * 0.5f, 0f, 0.22f, 0.08f, 1.9f)
    }

    fun playPerfectSnap() {
        drum(0f, 240f, 68f, 0.24f, 0.22f)
        brush(0f, 0.16f, 1100f, 4200f, 0.11f, 2.4f)
        pluck(587.33f, 0f, 0.48f, 0.11f, 3.8f)
        pluck(739.99f, 0.018f, 0.46f, 0.095f, 4.0f)
        pluck(880.0f, 0.036f, 0.52f, 0.10f, 4.2f)
        glide(0f, 1760f, 1760f, 0.36f, 0.06f)
    }

    fun playWallTap(speedRatio: Float) {
        val vol = 0.028f + min(1f, speedRatio) * 0.034f
        drum(0f, 310f, 190f, 0.055f, vol)
    }

    fun playTileHit(chain: Int, kind: TileKind, destroyed: Boolean) {
        val idx = chain.coerceIn(0, GameConstants.HIJAZ_FREQS.lastIndex)
        val freq = GameConstants.HIJAZ_FREQS[idx]

        if (kind == TileKind.CRIMSON && !destroyed) {
            glide(0f, 196f, 142f, 0.095f, 0.08f, isSquare = true)
            return
        }
        if (kind == TileKind.JADE && !destroyed) {
            pluck(freq * 1.5f, 0f, 0.14f, 0.09f, 4.2f)
            brush(0f, 0.05f, 2800f, 4800f, 0.05f, 3.2f)
            return
        }
        if (kind == TileKind.SHAMSA) {
            drum(0f, 190f, 74f, 0.22f, 0.16f)
            brush(0f, 0.19f, 900f, 2600f, 0.09f, 1.3f)
            pluck(freq, 0f, 0.5f, 0.11f, 3.4f)
            pluck(GameConstants.HIJAZ_FREQS[min(GameConstants.HIJAZ_FREQS.lastIndex, idx + 2)], 0.025f, 0.48f, 0.09f, 3.6f)
            pluck(GameConstants.HIJAZ_FREQS[min(GameConstants.HIJAZ_FREQS.lastIndex, idx + 4)], 0.05f, 0.54f, 0.085f, 3.8f)
            return
        }
        if (kind == TileKind.CRIMSON && destroyed) {
            drum(0f, 260f, 62f, 0.24f, 0.2f)
            brush(0f, 0.17f, 1600f, 560f, 0.12f, 1.5f)
            pluck(freq, 0f, 0.4f, 0.11f, 4.4f)
            pluck(freq * 1.5f, 0.02f, 0.42f, 0.09f, 4.6f)
            return
        }
        pluck(freq, 0f, 0.32f, if (kind == TileKind.JADE) 0.105f else 0.09f, if (kind == TileKind.JADE) 3.5f else 2.7f)
        brush(0f, 0.065f, 1100f, 1900f, 0.04f, 1.8f)
    }

    fun playInkDrop(fillRatio: Float) {
        val base = 660f + min(1f, fillRatio) * 520f
        glide(0f, base, base * 1.34f, 0.14f, 0.065f)
    }

    fun playVesselReady() {
        listOf(587.33f, 739.99f, 880.0f, 1174.66f).forEachIndexed { i, f ->
            pluck(f, i * 0.055f, 0.55f, 0.07f, 3.6f)
        }
    }

    fun playFaydActivate() {
        drum(0f, 200f, 58f, 0.34f, 0.22f)
        brush(0f, 0.28f, 700f, 3800f, 0.1f, 1.4f)
        val notes = listOf(293.66f, 369.99f, 440.0f, 587.33f, 739.99f, 880.0f, 1174.66f)
        notes.forEachIndexed { i, f ->
            pluck(f, i * 0.036f, 0.72f, 0.085f, 4.0f)
        }
    }

    fun playDripParry() {
        pluck(880f, 0f, 0.3f, 0.1f, 4.5f)
        pluck(1318.5f, 0.02f, 0.36f, 0.085f, 4.5f)
        brush(0f, 0.12f, 1600f, 4400f, 0.08f, 2.2f)
    }

    fun playWaveClear() {
        val flourish = listOf(440.0f, 554.37f, 587.33f, 739.99f, 880.0f)
        flourish.forEachIndexed { i, f ->
            pluck(f, i * 0.058f, 0.58f, 0.085f, 3.2f)
        }
    }

    fun playLifeLost() {
        drum(0f, 155f, 42f, 0.38f, 0.24f)
        brush(0f, 0.28f, 820f, 190f, 0.12f, 1.1f)
        pluck(311.13f, 0.03f, 0.42f, 0.09f, 1.6f)
        pluck(220.0f, 0.12f, 0.54f, 0.095f, 1.4f)
    }

    fun playGameOver() {
        val cadence = listOf(440.0f, 392.0f, 369.99f, 311.13f, 293.66f)
        cadence.forEachIndexed { i, f ->
            pluck(f, i * 0.11f, 0.85f, 0.085f, 2.0f)
        }
        drum(0.44f, 146.83f, 55f, 0.55f, 0.16f)
    }

    fun playEquip() {
        pluck(587.33f, 0f, 0.18f, 0.07f, 2.8f)
        pluck(880.0f, 0.032f, 0.24f, 0.075f, 3.2f)
    }

    fun playPurchase() {
        brush(0f, 0.12f, 1200f, 3400f, 0.06f, 2.0f)
        listOf(587.33f, 739.99f, 880.0f, 1174.66f).forEachIndexed { i, f ->
            pluck(f, i * 0.04f, 0.42f, 0.09f, 3.8f)
        }
    }

    fun playCodeSuccess() {
        drum(0f, 196f, 62f, 0.34f, 0.2f)
        brush(0f, 0.28f, 900f, 4400f, 0.09f, 1.8f)
        val fanfare = listOf(293.66f, 369.99f, 440.0f, 587.33f, 739.99f, 880.0f, 1108.73f, 1174.66f)
        fanfare.forEachIndexed { i, f ->
            pluck(f, i * 0.042f, 0.72f, 0.09f, 4.4f)
        }
    }

    fun playCodeError() {
        drum(0f, 175f, 110f, 0.12f, 0.11f)
        drum(0.1f, 140f, 88f, 0.16f, 0.12f)
    }

    fun playRarityPreview(rarity: CosmeticRarity) {
        when (rarity) {
            CosmeticRarity.CLASSIC -> pluck(440f, 0f, 0.22f, 0.065f, 2.2f)
            CosmeticRarity.RARE -> {
                pluck(587.33f, 0f, 0.26f, 0.075f, 2.8f)
                pluck(739.99f, 0.045f, 0.30f, 0.07f, 3.0f)
            }
            CosmeticRarity.EPIC -> {
                brush(0f, 0.10f, 900f, 2600f, 0.05f, 1.8f)
                listOf(440f, 587.33f, 880f).forEachIndexed { i, f ->
                    pluck(f, i * 0.04f, 0.36f, 0.08f, 3.4f)
                }
            }
            CosmeticRarity.MYTHIC -> {
                drum(0f, 190f, 76f, 0.22f, 0.12f)
                listOf(587.33f, 739.99f, 880f, 1174.66f).forEachIndexed { i, f ->
                    pluck(f, i * 0.038f, 0.44f, 0.085f, 4.0f)
                }
            }
            CosmeticRarity.LEGENDARY -> {
                drum(0f, 220f, 64f, 0.30f, 0.16f)
                brush(0f, 0.22f, 800f, 4000f, 0.08f, 2.0f)
                listOf(440f, 587.33f, 739.99f, 880f, 1174.66f).forEachIndexed { i, f ->
                    pluck(f, i * 0.042f, 0.62f, 0.09f, 4.3f)
                }
                glide(0.08f, 880f, 1760f, 0.32f, 0.045f)
            }
        }
    }

    fun playChestTick() {
        drum(0f, 240f, 140f, 0.055f, 0.08f)
        pluck(587.33f, 0f, 0.07f, 0.045f, 2.6f)
    }

    fun playChestReveal(rarity: CosmeticRarity) {
        playRarityPreview(rarity)
    }

    fun playGiftClaim() {
        listOf(587.33f, 739.99f, 880f, 1108.73f, 1174.66f).forEachIndexed { i, f ->
            pluck(f, i * 0.05f, 0.48f, 0.08f, 3.8f)
        }
    }
}
