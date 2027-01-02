package com.cosmic.dailydiary.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object PhotoStorageManager {
    private const val PHOTOS_DIR = MediaFileUtils.PHOTOS_SUBDIR
    private const val LEGACY_PHOTOS_DIR = MediaFileUtils.LEGACY_PHOTOS_SUBDIR
    private const val CAMERA_CACHE_DIR = "camera"
    private const val MAX_DIMENSION_PX = 1600
    private const val JPEG_QUALITY = 80
    private const val THUMB_CACHE_MAX_ITEMS = 48

    private val thumbCache = LruCache<String, ImageBitmap>(THUMB_CACHE_MAX_ITEMS)

    fun getPhotosDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, PHOTOS_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getCameraCacheDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, CAMERA_CACHE_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun createCameraCaptureFile(context: Context): File {
        val dir = getCameraCacheDir(context)
        val fileName = "capture_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        return File(dir, fileName)
    }

    fun createCameraCaptureTarget(context: Context): Pair<File, Uri> {
        val appContext = context.applicationContext
        val file = createCameraCaptureFile(appContext)
        val uri = androidx.core.content.FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    fun deleteTempFile(file: File?): Boolean {
        if (file == null) return false
        return runCatching { file.exists() && file.delete() }.getOrDefault(false)
    }

    fun cleanupCameraCache(context: Context): Int {
        val dir = File(context.applicationContext.cacheDir, CAMERA_CACHE_DIR)
        if (!dir.isDirectory) return 0
        var deleted = 0
        dir.listFiles()?.forEach { child ->
            if (child.isFile && runCatching { child.delete() }.getOrDefault(false)) {
                deleted++
            }
        }
        return deleted
    }

    fun getLegacyPhotosDir(context: Context): File =
        File(context.applicationContext.filesDir, LEGACY_PHOTOS_DIR)

    fun getAllPhotoSearchDirs(context: Context): List<File> =
        listOf(getPhotosDir(context), getLegacyPhotosDir(context))

    fun resolvePhotoFile(context: Context, fileName: String): File? =
        MediaFileUtils.resolveExistingFile(getAllPhotoSearchDirs(context), fileName)

    /**
     * Copies, EXIF-rotates, resizes (max 1600px), and compresses (JPEG 80%) a picked image
     * into app-private `filesDir/media/photos/`, returning the relative filename.
     */
    suspend fun saveCompressedPhoto(context: Context, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                val dir = getPhotosDir(appContext)
                val tmpFile = File(dir, "pick_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.tmp")
                try {
                    appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            input.copyTo(output)
                        }
                    } ?: error("Unable to open selected image")
                    compressFileToPhoto(tmpFile, dir)
                } finally {
                    if (tmpFile.exists()) tmpFile.delete()
                }
            }
        }

    /**
     * EXIF-rotates, resizes (max 1600px), and compresses (JPEG 80%) an existing local image file
     * into app-private `filesDir/media/photos/`, returning the relative filename.
     */
    suspend fun saveCompressedPhotoFromFile(context: Context, sourceFile: File): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!sourceFile.isFile || sourceFile.length() <= 0L) {
                    error("Image file is missing or empty")
                }
                val dir = getPhotosDir(context.applicationContext)
                compressFileToPhoto(sourceFile, dir)
            }
        }

    private fun compressFileToPhoto(sourceFile: File, dir: File): String {
        val fileName = "photo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        val destFile = File(dir, fileName)

        val orientation = runCatching {
            ExifInterface(sourceFile.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
            error("Selected file is not a valid image")
        }

        val sampleSize = calculateInSampleSize(
            boundsOpts.outWidth,
            boundsOpts.outHeight,
            MAX_DIMENSION_PX,
            MAX_DIMENSION_PX
        )
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts)
            ?: error("Unable to decode image")

        val rotated = applyExifOrientation(rawBitmap, orientation)
        val scaled = scaleDownIfNeeded(rotated, MAX_DIMENSION_PX)

        val destTmp = File(dir, "$fileName.out.tmp")
        try {
            FileOutputStream(destTmp).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.flush()
            }
            if (!destTmp.renameTo(destFile)) {
                destTmp.copyTo(destFile, overwrite = true)
                destTmp.delete()
            }
        } finally {
            if (scaled !== rotated && !rotated.isRecycled) rotated.recycle()
            if (rotated !== rawBitmap && !rawBitmap.isRecycled) rawBitmap.recycle()
            if (!scaled.isRecycled) scaled.recycle()
            if (destTmp.exists()) destTmp.delete()
        }

        return fileName
    }

    suspend fun loadBitmap(context: Context, fileName: String, maxSizePx: Int = 512): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val cacheKey = "$fileName@$maxSizePx"
            thumbCache.get(cacheKey)?.let { return@withContext it }

            val file = resolvePhotoFile(context, fileName) ?: return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                val opts = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx, maxSizePx)
                }
                BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()?.also {
                    thumbCache.put(cacheKey, it)
                }
            }.getOrNull()
        }

    fun deletePhotoFiles(context: Context, fileNames: Collection<String>) {
        val dirs = getAllPhotoSearchDirs(context)
        MediaFileUtils.deleteFilesFromDirs(dirs, fileNames)
        fileNames.forEach { name ->
            val safe = MediaFileUtils.sanitizeFileName(name) ?: return@forEach
            // Clear cached thumbnails for this photo
            val keys = thumbCache.snapshot().keys.filter { it.startsWith("$safe@") }
            keys.forEach { thumbCache.remove(it) }
        }
    }

    private fun calculateInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return runCatching {
            Bitmap.createScaledBitmap(bitmap, newW, newH, true)
        }.getOrDefault(bitmap)
    }
}
