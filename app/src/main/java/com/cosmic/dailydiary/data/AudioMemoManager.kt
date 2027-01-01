package com.cosmic.dailydiary.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.annotation.Keep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Keep
data class RecordedAudioMemo(
    val fileName: String,
    val durationMs: Long
)

/**
 * Manages M4A/AAC voice memo recording, storage under `filesDir/media/audio/`,
 * duration inspection, deletion, and single-active-playback coordination.
 */
object AudioMemoManager {
    const val MAX_DURATION_MS = MediaFileUtils.MAX_AUDIO_DURATION_MS
    private const val AUDIO_DIR = MediaFileUtils.AUDIO_SUBDIR
    private const val SAMPLE_RATE_HZ = 44_100
    private const val BIT_RATE_BPS = 96_000

    @Volatile
    private var activePlayerStopCallback: (() -> Unit)? = null

    fun getAudioDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, AUDIO_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun resolveAudioFile(context: Context, fileName: String): File? =
        MediaFileUtils.resolveExistingFile(listOf(getAudioDir(context)), fileName)

    fun deleteAudioFiles(context: Context, fileNames: Collection<String>): Int =
        MediaFileUtils.deleteFilesFromDirs(listOf(getAudioDir(context)), fileNames)

    /**
     * Claims exclusive playback slot so starting a new memo pauses any other active player.
     */
    fun claimPlayback(onPausePrevious: () -> Unit) {
        val prev = activePlayerStopCallback
        if (prev !== onPausePrevious) {
            runCatching { prev?.invoke() }
        }
        activePlayerStopCallback = onPausePrevious
    }

    fun releasePlaybackClaim(callback: () -> Unit) {
        if (activePlayerStopCallback === callback) {
            activePlayerStopCallback = null
        }
    }

    suspend fun readDurationMs(context: Context, fileName: String): Long = withContext(Dispatchers.IO) {
        val file = resolveAudioFile(context, fileName) ?: return@withContext 0L
        readDurationMs(file)
    }

    private fun readDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private val allowedAudioExtensions = setOf("m4a", "mp4", "aac", "mp3", "wav", "ogg", "3gp", "caf")

    /**
     * Copies an imported audio memo into app-private `filesDir/media/audio/` and reads its duration.
     */
    suspend fun saveImportedAudioFile(
        context: Context,
        sourceFile: File,
        extensionHint: String = "m4a",
        fallbackDurationMs: Long = 0L
    ): Result<RecordedAudioMemo> = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourceFile.isFile || sourceFile.length() <= 0L) {
                error("Audio file is missing or empty")
            }
            val cleanExt = extensionHint.trim().trimStart('.').lowercase()
                .takeIf { it in allowedAudioExtensions } ?: "m4a"
            val dir = getAudioDir(context.applicationContext)
            val fileName = "memo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$cleanExt"
            val dest = File(dir, fileName)
            val tmp = File(dir, "$fileName.tmp")
            try {
                sourceFile.inputStream().use { input ->
                    tmp.outputStream().use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
            } catch (e: Exception) {
                runCatching { if (tmp.exists()) tmp.delete() }
                runCatching { if (dest.exists()) dest.delete() }
                throw e
            }
            val durationMs = readDurationMs(dest).takeIf { it > 0L } ?: fallbackDurationMs.coerceAtLeast(0L)
            RecordedAudioMemo(fileName = fileName, durationMs = durationMs)
        }
    }

    /**
     * Lightweight wrapper around [MediaRecorder] for short M4A/AAC voice memos.
     * Keep one instance per recording session and always call [stop] or [cancel].
     */
    class MemoRecorder(private val context: Context) {
        private var recorder: MediaRecorder? = null
        private var outputFile: File? = null
        private var currentFileName: String? = null
        private var startedAtMs: Long = 0L

        fun start(onMaxDurationReached: () -> Unit = {}): Result<String> = runCatching {
            cancel()
            val dir = getAudioDir(context)
            val fileName = "memo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.m4a"
            val dest = File(dir, fileName)

            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context.applicationContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            try {
                mr.setAudioSource(MediaRecorder.AudioSource.MIC)
                mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                mr.setAudioSamplingRate(SAMPLE_RATE_HZ)
                mr.setAudioEncodingBitRate(BIT_RATE_BPS)
                mr.setAudioChannels(1)
                mr.setMaxDuration(MAX_DURATION_MS.toInt())
                mr.setOutputFile(dest.absolutePath)
                mr.setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                        onMaxDurationReached()
                    }
                }
                mr.prepare()
                mr.start()
            } catch (e: Exception) {
                runCatching { mr.reset() }
                runCatching { mr.release() }
                runCatching { if (dest.exists()) dest.delete() }
                throw e
            }

            recorder = mr
            outputFile = dest
            currentFileName = fileName
            startedAtMs = System.currentTimeMillis()
            fileName
        }

        fun stop(): Result<RecordedAudioMemo> = runCatching {
            val mr = recorder ?: error("No active recording")
            val file = outputFile ?: error("Missing output file")
            val fileName = currentFileName ?: error("Missing output filename")
            val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)

            recorder = null
            outputFile = null
            currentFileName = null
            startedAtMs = 0L

            try {
                mr.stop()
            } catch (e: RuntimeException) {
                runCatching { if (file.exists()) file.delete() }
                error("Recording was too short — hold on for at least a second and try again.")
            } finally {
                runCatching { mr.reset() }
                runCatching { mr.release() }
            }

            if (!file.isFile || file.length() <= 0L) {
                runCatching { if (file.exists()) file.delete() }
                error("Audio recording was empty.")
            }

            val durationMs = readDurationMs(file).takeIf { it > 0L } ?: elapsed
            if (durationMs < MediaFileUtils.MIN_VALID_AUDIO_DURATION_MS && elapsed < MediaFileUtils.MIN_VALID_AUDIO_DURATION_MS) {
                runCatching { file.delete() }
                error("Recording was too short — try speaking for at least 1 second.")
            }
            RecordedAudioMemo(fileName = fileName, durationMs = durationMs)
        }

        fun cancel() {
            val mr = recorder
            val file = outputFile
            recorder = null
            outputFile = null
            currentFileName = null
            startedAtMs = 0L
            if (mr != null) {
                runCatching { mr.stop() }
                runCatching { mr.reset() }
                runCatching { mr.release() }
            }
            if (file != null && file.exists()) {
                runCatching { file.delete() }
            }
        }
    }

    /**
     * Convenience wrapper to create a prepared [MediaPlayer] for a local memo file.
     */
    fun createPreparedPlayer(file: File): MediaPlayer = MediaPlayer().apply {
        setDataSource(file.absolutePath)
        prepare()
    }
}
