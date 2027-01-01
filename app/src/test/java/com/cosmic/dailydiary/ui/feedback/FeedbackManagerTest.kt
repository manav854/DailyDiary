package com.cosmic.dailydiary.ui.feedback

import android.media.AudioManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import com.cosmic.dailydiary.data.FakeSharedPreferences
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.mockAppContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class FeedbackManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun synthesizeWav_producesValidRiffHeaderExpectedDurationAndNonClippingAmplitude() {
        val maxAllowedShort = (ProceduralSoundSynth.MAX_AMPLITUDE * Short.MAX_VALUE).toInt() + 1
        FeedbackEvent.entries.forEach { event ->
            val pcm = ProceduralSoundSynth.synthesizePcm(event)
            val expectedSamples = ((ProceduralSoundSynth.SAMPLE_RATE_HZ * event.durationMs) / 1000.0).toInt()
            assertEquals("Sample count mismatch for $event", expectedSamples, pcm.size)

            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue("Event $event must be audible (peak > 500), got $peak", peak > 500)
            assertTrue("Event $event clipped: peak=$peak > $maxAllowedShort", peak <= maxAllowedShort)
            assertTrue("Event $event must stay well below Short.MAX_VALUE", peak < Short.MAX_VALUE / 2)

            // Smooth start/end envelope avoids clicks and pops
            assertTrue("Event $event start sample should be soft", abs(pcm.first().toInt()) < 200)
            assertTrue("Event $event end sample should be soft", abs(pcm.last().toInt()) < 200)

            val wav = ProceduralSoundSynth.synthesizeWav(event)
            assertEquals(ProceduralSoundSynth.WAV_HEADER_BYTES + pcm.size * 2, wav.size)

            val buf = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
            val riff = ByteArray(4).also { buf.get(it) }.toString(Charsets.US_ASCII)
            val chunkSize = buf.int
            val wave = ByteArray(4).also { buf.get(it) }.toString(Charsets.US_ASCII)
            val fmt = ByteArray(4).also { buf.get(it) }.toString(Charsets.US_ASCII)
            val subchunk1Size = buf.int
            val audioFormat = buf.short.toInt()
            val numChannels = buf.short.toInt()
            val sampleRate = buf.int
            val byteRate = buf.int
            val blockAlign = buf.short.toInt()
            val bitsPerSample = buf.short.toInt()
            val dataTag = ByteArray(4).also { buf.get(it) }.toString(Charsets.US_ASCII)
            val dataSize = buf.int

            assertEquals("RIFF", riff)
            assertEquals(36 + pcm.size * 2, chunkSize)
            assertEquals("WAVE", wave)
            assertEquals("fmt ", fmt)
            assertEquals(16, subchunk1Size)
            assertEquals(1, audioFormat)
            assertEquals(1, numChannels)
            assertEquals(ProceduralSoundSynth.SAMPLE_RATE_HZ, sampleRate)
            assertEquals(ProceduralSoundSynth.SAMPLE_RATE_HZ * 2, byteRate)
            assertEquals(2, blockAlign)
            assertEquals(16, bitsPerSample)
            assertEquals("data", dataTag)
            assertEquals(pcm.size * 2, dataSize)
        }
    }

    @Test
    fun recordStartAscendsRecordStopDescendsAndErrorHasDoublePulseGap() {
        val recStart = ProceduralSoundSynth.synthesizePcm(FeedbackEvent.RECORD_START)
        val recStop = ProceduralSoundSynth.synthesizePcm(FeedbackEvent.RECORD_STOP)
        assertTrue(
            "RECORD_START should ascend in pitch",
            zeroCrossings(recStart, recStart.size / 2, recStart.size) > zeroCrossings(recStart, 0, recStart.size / 2)
        )
        assertTrue(
            "RECORD_STOP should descend in pitch",
            zeroCrossings(recStop, recStop.size / 2, recStop.size) < zeroCrossings(recStop, 0, recStop.size / 2)
        )

        val err = ProceduralSoundSynth.synthesizePcm(FeedbackEvent.ERROR)
        val gapSlice = err.sliceArray((err.size * 0.35).toInt() until (err.size * 0.62).toInt())
        assertTrue("ERROR gap must be silent between pulses", gapSlice.all { it.toInt() == 0 })
        val pulse1Peak = err.sliceArray(0 until (err.size * 0.32).toInt()).maxOf { abs(it.toInt()) }
        val pulse2Peak = err.sliceArray((err.size * 0.66).toInt() until err.size).maxOf { abs(it.toInt()) }
        assertTrue(pulse1Peak > 500 && pulse2Peak > 500)
    }

    @Test
    fun shouldPlaySound_gatesOnPreferenceAndNormalRingerMode() {
        assertTrue(FeedbackPolicy.shouldPlaySound(soundEnabled = true, ringerMode = AudioManager.RINGER_MODE_NORMAL))
        assertFalse(FeedbackPolicy.shouldPlaySound(soundEnabled = true, ringerMode = AudioManager.RINGER_MODE_SILENT))
        assertFalse(FeedbackPolicy.shouldPlaySound(soundEnabled = true, ringerMode = AudioManager.RINGER_MODE_VIBRATE))
        assertFalse(FeedbackPolicy.shouldPlaySound(soundEnabled = false, ringerMode = AudioManager.RINGER_MODE_NORMAL))
    }

    @Test
    fun resolveHapticConstant_usesModernConstantsOnApi30PlusAndSafeFallbacksBelow() {
        // API 30+
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.TAP, Build.VERSION_CODES.R))
        assertEquals(HapticFeedbackConstants.CONFIRM, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.SAVE_CHIME, Build.VERSION_CODES.R))
        assertEquals(HapticFeedbackConstants.GESTURE_START, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.RECORD_START, Build.VERSION_CODES.R))
        assertEquals(HapticFeedbackConstants.GESTURE_END, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.RECORD_STOP, Build.VERSION_CODES.R))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.DELETE, Build.VERSION_CODES.R))
        assertEquals(HapticFeedbackConstants.REJECT, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.ERROR, Build.VERSION_CODES.R))

        // API 29 fallback
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.TAP, Build.VERSION_CODES.Q))
        assertEquals(HapticFeedbackConstants.CONTEXT_CLICK, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.SAVE_CHIME, Build.VERSION_CODES.Q))
        assertEquals(HapticFeedbackConstants.CONTEXT_CLICK, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.RECORD_START, Build.VERSION_CODES.Q))
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.RECORD_STOP, Build.VERSION_CODES.Q))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.DELETE, Build.VERSION_CODES.Q))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, FeedbackPolicy.resolveHapticConstant(FeedbackEvent.ERROR, Build.VERSION_CODES.Q))
    }

    @Test
    fun recordStartGuardDelay_exceedsClipDurationWhenSoundPlays() {
        val withSound = FeedbackPolicy.recordStartGuardDelayMs(willPlaySound = true, willPlayHaptic = true)
        assertTrue("Guard delay ($withSound ms) must exceed RECORD_START duration", withSound > FeedbackEvent.RECORD_START.durationMs)
        assertEquals(30L, FeedbackPolicy.recordStartGuardDelayMs(willPlaySound = false, willPlayHaptic = true))
        assertEquals(0L, FeedbackPolicy.recordStartGuardDelayMs(willPlaySound = false, willPlayHaptic = false))
    }

    @Test
    fun feedbackPreferences_defaultTrueAndPersistChanges() {
        val prefsStorage = FakeSharedPreferences()
        val ctx = mockAppContext(
            prefs = prefsStorage,
            filesDir = tempFolder.newFolder("files"),
            externalDir = tempFolder.newFolder("ext"),
            cacheDir = tempFolder.newFolder("cache")
        )
        val prefs = PreferencesManager(ctx)
        assertTrue(prefs.hapticsEnabled)
        assertTrue(prefs.soundEffectsEnabled)

        prefs.hapticsEnabled = false
        prefs.soundEffectsEnabled = false

        val reloaded = PreferencesManager(ctx)
        assertFalse(reloaded.hapticsEnabled)
        assertFalse(reloaded.soundEffectsEnabled)
    }

    @Test
    fun feedbackEventRouting_dispatchesEventsAndPreviewsCleanly() {
        val recorded = mutableListOf<String>()
        val controller = object : FeedbackController {
            override val hapticsEnabled: Boolean = true
            override val soundEffectsEnabled: Boolean = true
            override fun play(event: FeedbackEvent, view: View?) {
                recorded.add("play:${event.name}")
            }
            override fun playHapticOnly(event: FeedbackEvent, view: View?) {
                recorded.add("haptic:${event.name}")
            }
            override fun playSoundOnly(event: FeedbackEvent) {
                recorded.add("sound:${event.name}")
            }
            override fun willPlaySoundNow(): Boolean = true
            override fun previewHaptics(view: View?) {
                recorded.add("preview:haptic")
            }
            override fun previewSound() {
                recorded.add("preview:sound")
            }
            override fun release() {
                recorded.add("release")
            }
        }

        controller.play(FeedbackEvent.TAP)
        controller.play(FeedbackEvent.SAVE_CHIME)
        controller.play(FeedbackEvent.RECORD_START)
        controller.play(FeedbackEvent.RECORD_STOP)
        controller.play(FeedbackEvent.DELETE)
        controller.play(FeedbackEvent.ERROR)
        controller.previewHaptics(null)
        controller.previewSound()
        controller.release()

        assertEquals(
            listOf(
                "play:TAP",
                "play:SAVE_CHIME",
                "play:RECORD_START",
                "play:RECORD_STOP",
                "play:DELETE",
                "play:ERROR",
                "preview:haptic",
                "preview:sound",
                "release"
            ),
            recorded
        )
    }

    private fun zeroCrossings(samples: ShortArray, from: Int, to: Int): Int {
        var count = 0
        for (i in (from + 1) until to) {
            if ((samples[i - 1] < 0 && samples[i] >= 0) || (samples[i - 1] >= 0 && samples[i] < 0)) {
                count++
            }
        }
        return count
    }
}
