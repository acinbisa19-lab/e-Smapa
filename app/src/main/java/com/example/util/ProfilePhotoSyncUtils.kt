package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

/**
 * Encodes/decodes compact JPEG profile photo thumbnails (<= 60,000 Base64 chars)
 * so the user's profile photo automatically syncs across devices via Firestore.
 */
object ProfilePhotoSyncUtils {
    private const val MAX_DIMENSION = 160
    private const val MAX_BASE64_LENGTH = 58_000
    private const val FILE_PREFIX = "user_profile_photo_"

    fun encodeToBase64(photoPath: String): String {
        if (photoPath.isBlank()) return ""
        val file = File(photoPath)
        if (!file.exists() || !file.isFile || file.length() == 0L) return ""

        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return ""

            var sampleSize = 1
            while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_DIMENSION * 2) {
                sampleSize *= 2
            }

            val decoded = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return ""

            val largest = max(decoded.width, decoded.height)
            val scaled = if (largest > MAX_DIMENSION) {
                val scale = MAX_DIMENSION.toFloat() / largest.toFloat()
                val newW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val newH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, newW, newH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val output = ByteArrayOutputStream()
            var encoded = ""
            for (quality in listOf(70, 55, 40, 28)) {
                output.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
                val candidate = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                if (candidate.length <= MAX_BASE64_LENGTH) {
                    encoded = candidate
                    break
                }
            }
            scaled.recycle()
            encoded
        }.getOrDefault("")
    }

    fun decodeToLocalFile(context: Context, base64: String): String {
        if (base64.isBlank()) return ""
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty()) return ""

            val filesDir = context.applicationContext.filesDir
            val destFile = File(filesDir, "${FILE_PREFIX}cloud_${System.currentTimeMillis()}.jpg")
            destFile.writeBytes(bytes)

            if (!destFile.exists() || destFile.length() == 0L) {
                destFile.delete()
                return ""
            }

            clearOldPhotos(filesDir, keepPath = destFile.absolutePath)
            destFile.absolutePath
        }.getOrDefault("")
    }

    fun clearAllLocalPhotos(context: Context) {
        runCatching {
            clearOldPhotos(context.applicationContext.filesDir, keepPath = null)
        }
    }

    private fun clearOldPhotos(filesDir: File, keepPath: String?) {
        filesDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(FILE_PREFIX) && file.absolutePath != keepPath) {
                file.delete()
            }
        }
    }
}
