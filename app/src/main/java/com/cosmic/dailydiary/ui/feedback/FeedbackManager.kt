package com.cosmic.dailydiary.ui.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.Keep
import androidx.compose.runtime.staticCompositionLocalOf
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

@Keep
enum class FeedbackEvent(val durationMs: Int, val fileName: String) {
    TAP(25, "ui_tap_v1.wav"),
    SAVE_CHIME(140, "ui_save_chime_v1.wav"),
    RECORD_START(45, "ui_rec_start_v1.wav"),
    RECORD_STOP(45, "ui_rec_stop_v1.wav"),
    DELETE(60, "ui_delete_v1.wav"),
    ERROR(70, "ui_error_v1.wav")
}

interface FeedbackController {
    val hapticsEnabled: Boolean
    val soundEffectsEnabled: Boolean

    fun play(event: FeedbackEvent, view: View? = null)
    fun playHapticOnly(event: FeedbackEvent, view: View?)
    fun playSoundOnly(event: FeedbackEvent)
    fun willPlaySoundNow(): Boolean
    fun previewHaptics(view: View?)
    fun previewSound()
    fun release()
}

object NoOpFeedbackController : FeedbackController {
    override val hapticsEnabled: Boolean = false
    override val soundEffectsEnabled: Boolean = false
    override fun play(event: FeedbackEvent, view: View?) = Unit
    override fun playHapticOnly(event: FeedbackEvent, view: View?) = Unit
    override fun playSoundOnly(event: FeedbackEvent) = Unit
    override fun willPlaySoundNow(): Boolean = false
    override fun previewHaptics(view: View?) = Unit
    override fun previewSound() = Unit
    override fun release() = Unit
}

val LocalFeedbackManager = staticCompositionLocalOf<FeedbackController> { NoOpFeedbackController }

/**
 * Pure-JVM procedural 16-bit mono PCM/WAV synthesizer producing soft, warm UI sound effects
 * with zero bundled audio assets and zero third-party dependencies.
 */
object ProceduralSoundSynth {
    const val SAMPLE_RATE_HZ = 22_050
    const val WAV_HEADER_BYTES = 44
    const val MAX_AMPLITUDE = 0.34 // Keep subtle and well below clipping

    fun synthesizePcm(event: FeedbackEvent, sampleRateHz: Int = SAMPLE_RATE_HZ): ShortArray {
        val totalSamples = ((sampleRateHz * event.durationMs) / 1000.0).toInt().coerceAtLeast(1)
        val out = ShortArray(totalSamples)
        when (event) {
            FeedbackEvent.TAP -> renderTap(out, sampleRateHz)
            FeedbackEvent.SAVE_CHIME -> renderSaveChime(out, sampleRateHz)
            FeedbackEvent.RECORD_START -> renderSweepPop(out, sampleRateHz, startHz = 360.0, endHz = 620.0, amp = 0.24)
            FeedbackEvent.RECORD_STOP -> renderSweepPop(out, sampleRateHz, startHz = 600.0, endHz = 330.0, amp = 0.22)
            FeedbackEvent.DELETE -> renderDeleteThud(out, sampleRateHz)
            FeedbackEvent.ERROR -> renderErrorDoublePulse(out, sampleRateHz)
        }
        return out
    }

    fun synthesizeWav(event: FeedbackEvent, sampleRateHz: Int = SAMPLE_RATE_HZ): ByteArray =
        encodeWav(synthesizePcm(event, sampleRateHz), sampleRateHz)

    fun encodeWav(samples: ShortArray, sampleRateHz: Int = SAMPLE_RATE_HZ): ByteArray {
        val dataSize = samples.size * 2
        val byteRate = sampleRateHz * 2
        val buf = ByteBuffer.allocate(WAV_HEADER_BYTES + dataSize).order(ByteOrder.LITTLE_ENDIAN)

        buf.put('R'.code.toByte()).put('I'.code.toByte()).put('F'.code.toByte()).put('F'.code.toByte())
        buf.putInt(36 + dataSize)
        buf.put('W'.code.toByte()).put('A'.code.toByte()).put('V'.code.toByte()).put('E'.code.toByte())
        buf.put('f'.code.toByte()).put('m'.code.toByte()).put('t'.code.toByte()).put(' '.code.toByte())
        buf.putInt(16) // PCM fmt chunk size
        buf.putShort(1) // AudioFormat = PCM
        buf.putShort(1) // Mono
        buf.putInt(sampleRateHz)
        buf.putInt(byteRate)
        buf.putShort(2) // BlockAlign = NumChannels * BitsPerSample / 8
        buf.putShort(16) // BitsPerSample
        buf.put('d'.code.toByte()).put('a'.code.toByte()).put('t'.code.toByte()).put('a'.code.toByte())
        buf.putInt(dataSize)

        samples.forEach { sample -> buf.putShort(sample) }
        return buf.array()
    }

    private fun renderTap(out: ShortArray, sampleRateHz: Int) {
        val n = out.size
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toDouble() / (n - 1).coerceAtLeast(1)
            val env = smoothAttackDecay(u, attackRatio = 0.12) * exp(-4.8 * u)
            // Gentle downward wooden pitch drop
            val freq = 560.0 - 160.0 * u
            phase += 2.0 * PI * freq / sampleRateHz
            val raw = 0.80 * sin(phase) + 0.20 * sin(2.0 * phase)
            out[i] = toSample(raw * env * 0.24)
        }
    }

    private fun renderSaveChime(out: ShortArray, sampleRateHz: Int) {
        val n = out.size
        val note1Freq = 523.25 // C5
        val note2Freq = 783.99 // G5 (warm perfect fifth)
        val note2StartSec = 0.055
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRateHz
            val totalSec = n.toDouble() / sampleRateHz
            val note1U = (t / 0.085).coerceIn(0.0, 1.0)
            val note1Env = if (t <= 0.085) {
                smoothAttackDecay(note1U, attackRatio = 0.08) * exp(-3.4 * note1U)
            } else {
                0.0
            }
            val note1 = (0.82 * sin(2.0 * PI * note1Freq * t) + 0.18 * sin(4.0 * PI * note1Freq * t)) * note1Env

            val note2 = if (t >= note2StartSec) {
                val nt = t - note2StartSec
                val dur = (totalSec - note2StartSec).coerceAtLeast(0.01)
                val u2 = (nt / dur).coerceIn(0.0, 1.0)
                val env2 = smoothAttackDecay(u2, attackRatio = 0.08) * exp(-2.9 * u2)
                (0.84 * sin(2.0 * PI * note2Freq * nt) + 0.16 * sin(4.0 * PI * note2Freq * nt)) * env2
            } else {
                0.0
            }

            // Fade final 8ms smoothly to zero so buffer ends silently
            val tailFade = if (i > n - (sampleRateHz * 0.008).toInt()) {
                val rem = (n - 1 - i).coerceAtLeast(0).toDouble()
                (rem / (sampleRateHz * 0.008).coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
            } else {
                1.0
            }

            out[i] = toSample((note1 * 0.85 + note2) * 0.25 * tailFade)
        }
    }

    private fun renderSweepPop(
        out: ShortArray,
        sampleRateHz: Int,
        startHz: Double,
        endHz: Double,
        amp: Double
    ) {
        val n = out.size
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toDouble() / (n - 1).coerceAtLeast(1)
            val freq = startHz + (endHz - startHz) * u
            phase += 2.0 * PI * freq / sampleRateHz
            val env = sin(PI * u) * (1.0 - 0.18 * u)
            out[i] = toSample(sin(phase) * env * amp)
        }
    }

    private fun renderDeleteThud(out: ShortArray, sampleRateHz: Int) {
        val n = out.size
        var phase = 0.0
        for (i in 0 until n) {
            val u = i.toDouble() / (n - 1).coerceAtLeast(1)
            val freq = 185.0 - 100.0 * u
            phase += 2.0 * PI * freq / sampleRateHz
            val env = smoothAttackDecay(u, attackRatio = 0.10) * exp(-3.6 * u)
            val raw = 0.86 * sin(phase) + 0.14 * sin(2.0 * phase)
            out[i] = toSample(raw * env * 0.30)
        }
    }

    private fun renderErrorDoublePulse(out: ShortArray, sampleRateHz: Int) {
        val n = out.size
        val pulse1End = (n * 0.32).toInt()
        val pulse2Start = (n * 0.66).toInt()
        for (i in 0 until n) {
            val sample = when {
                i < pulse1End -> {
                    val u = i.toDouble() / (pulse1End - 1).coerceAtLeast(1)
                    val env = sin(PI * u)
                    val t = i.toDouble() / sampleRateHz
                    (0.85 * sin(2.0 * PI * 235.0 * t) + 0.15 * sin(2.0 * PI * 352.0 * t)) * env * 0.23
                }
                i >= pulse2Start -> {
                    val len = (n - pulse2Start - 1).coerceAtLeast(1)
                    val u = (i - pulse2Start).toDouble() / len
                    val env = sin(PI * u)
                    val t = (i - pulse2Start).toDouble() / sampleRateHz
                    (0.85 * sin(2.0 * PI * 195.0 * t) + 0.15 * sin(2.0 * PI * 292.0 * t)) * env * 0.25
                }
                else -> 0.0
            }
            out[i] = toSample(sample)
        }
    }

    private fun smoothAttackDecay(u: Double, attackRatio: Double): Double {
        if (u <= 0.0 || u >= 1.0) return 0.0
        val attack = if (u < attackRatio) {
            val a = u / attackRatio
            0.5 * (1.0 - kotlin.math.cos(PI * a))
        } else {
            1.0
        }
        val releaseStart = 0.72
        val release = if (u > releaseStart) {
            val r = (u - releaseStart) / (1.0 - releaseStart)
            0.5 * (1.0 + kotlin.math.cos(PI * r))
        } else {
            1.0
        }
        return attack * release
    }

    private fun toSample(value: Double): Short {
        val clamped = value.coerceIn(-MAX_AMPLITUDE, MAX_AMPLITUDE)
        return (clamped * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
}

/**
 * Pure-JVM policy helper for ringer-mode gating, API-safe haptic constants, and event routing.
 */
object FeedbackPolicy {
    const val RECORD_START_GUARD_MS = 85L

    fun shouldPlaySound(soundEnabled: Boolean, ringerMode: Int): Boolean =
        soundEnabled && ringerMode == AudioManager.RINGER_MODE_NORMAL

    @android.annotation.SuppressLint("InlinedApi")
    fun resolveHapticConstant(event: FeedbackEvent, sdkInt: Int): Int = when (event) {
        FeedbackEvent.TAP -> HapticFeedbackConstants.CLOCK_TICK
        FeedbackEvent.SAVE_CHIME -> if (sdkInt >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        FeedbackEvent.RECORD_START -> if (sdkInt >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        FeedbackEvent.RECORD_STOP -> if (sdkInt >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_END
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        FeedbackEvent.DELETE -> HapticFeedbackConstants.LONG_PRESS
        FeedbackEvent.ERROR -> if (sdkInt >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
    }

    fun recordStartGuardDelayMs(willPlaySound: Boolean, willPlayHaptic: Boolean): Long = when {
        willPlaySound -> RECORD_START_GUARD_MS
        willPlayHaptic -> 30L
        else -> 0L
    }
}

/**
 * Centralized haptic & subtle procedural sound engine.
 * - Uses `View.performHapticFeedback` with API-safe `HapticFeedbackConstants`
 * - Uses `SoundPool` with `USAGE_ASSISTANCE_SONIFICATION` and NO audio focus requests
 * - Automatically mutes sounds when `AudioManager.ringerMode != RINGER_MODE_NORMAL`
 */
class FeedbackManager(
    context: Context,
    initialHapticsEnabled: Boolean = true,
    initialSoundEffectsEnabled: Boolean = true
) : FeedbackController {

    private val appContext = context.applicationContext
    private val audioManager = runCatching {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()

    @Volatile
    override var hapticsEnabled: Boolean = initialHapticsEnabled

    @Volatile
    override var soundEffectsEnabled: Boolean = initialSoundEffectsEnabled

    @Volatile
    private var released = false

    private val soundIds = ConcurrentHashMap<FeedbackEvent, Int>()
    private val loadedIds = ConcurrentHashMap<Int, Boolean>()
    private val loaderExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "DailyDiary-SoundInit").apply { isDaemon = true }
    }

    private val soundPool: SoundPool? = runCatching {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder()
            .setMaxStreams(3)
            .setAudioAttributes(attrs)
            .build()
            .apply {
                setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        loadedIds[sampleId] = true
                    }
                }
            }
    }.getOrNull()

    init {
        if (soundPool != null) {
            loaderExecutor.execute {
                prepareAndLoadSounds()
            }
        }
    }

    fun updatePreferences(haptics: Boolean, soundEffects: Boolean) {
        hapticsEnabled = haptics
        soundEffectsEnabled = soundEffects
    }

    override fun willPlaySoundNow(): Boolean {
        val ringerMode = runCatching { audioManager?.ringerMode }.getOrNull()
            ?: AudioManager.RINGER_MODE_SILENT
        return FeedbackPolicy.shouldPlaySound(soundEffectsEnabled, ringerMode)
    }

    override fun play(event: FeedbackEvent, view: View?) {
        playHapticOnly(event, view)
        playSoundOnly(event)
    }

    override fun playHapticOnly(event: FeedbackEvent, view: View?) {
        if (released || !hapticsEnabled || view == null) return
        val constant = FeedbackPolicy.resolveHapticConstant(event, Build.VERSION.SDK_INT)
        runCatching {
            view.performHapticFeedback(constant)
        }
    }

    override fun playSoundOnly(event: FeedbackEvent) {
        if (released || !willPlaySoundNow()) return
        val pool = soundPool ?: return
        val sampleId = soundIds[event] ?: return
        if (loadedIds[sampleId] != true) return
        val volume = if (event == FeedbackEvent.TAP) 0.55f else 0.72f
        runCatching {
            pool.play(sampleId, volume, volume, 1, 0, 1.0f)
        }
    }

    override fun previewHaptics(view: View?) {
        if (released || view == null) return
        val constant = FeedbackPolicy.resolveHapticConstant(FeedbackEvent.SAVE_CHIME, Build.VERSION.SDK_INT)
        runCatching {
            view.performHapticFeedback(constant)
        }
    }

    override fun previewSound() {
        if (released) return
        val ringerMode = runCatching { audioManager?.ringerMode }.getOrNull()
            ?: AudioManager.RINGER_MODE_SILENT
        if (ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val pool = soundPool ?: return
        val sampleId = soundIds[FeedbackEvent.SAVE_CHIME] ?: return
        if (loadedIds[sampleId] != true) return
        runCatching {
            pool.play(sampleId, 0.72f, 0.72f, 1, 0, 1.0f)
        }
    }

    private fun prepareAndLoadSounds() {
        val pool = soundPool ?: return
        val dir = File(appContext.cacheDir, SOUND_CACHE_DIR).apply { mkdirs() }
        FeedbackEvent.entries.forEach { event ->
            if (released) return
            runCatching {
                val wavFile = File(dir, event.fileName)
                val expectedBytes = ProceduralSoundSynth.WAV_HEADER_BYTES +
                    ((ProceduralSoundSynth.SAMPLE_RATE_HZ * event.durationMs) / 1000.0).toInt().coerceAtLeast(1) * 2
                if (!wavFile.isFile || wavFile.length().toInt() != expectedBytes) {
                    val bytes = ProceduralSoundSynth.synthesizeWav(event)
                    val tmp = File(dir, "${event.fileName}.tmp")
                    FileOutputStream(tmp).use { out ->
                        out.write(bytes)
                        out.flush()
                    }
                    if (!tmp.renameTo(wavFile)) {
                        tmp.copyTo(wavFile, overwrite = true)
                        tmp.delete()
                    }
                }
                val id = pool.load(wavFile.absolutePath, 1)
                if (id > 0) {
                    soundIds[event] = id
                }
            }
        }
    }

    override fun release() {
        if (released) return
        released = true
        runCatching { loaderExecutor.shutdownNow() }
        runCatching { soundPool?.release() }
        soundIds.clear()
        loadedIds.clear()
    }

    companion object {
        private const val SOUND_CACHE_DIR = "ui_sounds"
    }
}
