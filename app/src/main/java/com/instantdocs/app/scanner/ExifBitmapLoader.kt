package com.instantdocs.app.scanner

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream

/**
 * Decodes a local image file with `inSampleSize` downsampling and immediately
 * applies its EXIF orientation matrix so portrait photos never render sideways.
 */
fun decodeOrientedBitmap(
    file: File,
    maxDim: Int = 1600,
): Bitmap? {
    if (!file.exists() || file.length() == 0L) return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    var w = bounds.outWidth
    var h = bounds.outHeight
    while (w / 2 >= maxDim && h / 2 >= maxDim && sample < 16) {
        w /= 2
        h /= 2
        sample *= 2
    }

    val opts =
        BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
    val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
    val matrix = readExifTransformMatrix(file) ?: return decoded

    return try {
        val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (transformed !== decoded) {
            decoded.recycle()
        }
        transformed
    } catch (_: OutOfMemoryError) {
        decoded
    }
}

/**
 * Reads EXIF orientation from [srcFile], bakes the upright pixel orientation
 * into [destFile] as a clean JPEG, and returns true on success.
 */
fun normalizeExifToJpegFile(
    srcFile: File,
    destFile: File,
    maxDim: Int = 3200,
    quality: Int = 92,
): Boolean {
    val oriented = decodeOrientedBitmap(srcFile, maxDim) ?: return false
    return try {
        destFile.parentFile?.mkdirs()
        FileOutputStream(destFile).use { out ->
            oriented.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        destFile.exists() && destFile.length() > 0L
    } catch (_: Exception) {
        false
    } finally {
        oriented.recycle()
    }
}

/** Returns a new bitmap rotated 90 degrees clockwise. */
fun rotateBitmap90(source: Bitmap): Bitmap {
    val matrix = Matrix().apply { postRotate(90f) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

/** Returns a bitmap rotated by [quarterTurns] * 90 degrees clockwise. */
fun rotateBitmapQuarterTurns(
    source: Bitmap,
    quarterTurns: Int,
): Bitmap {
    val turns = ((quarterTurns % 4) + 4) % 4
    if (turns == 0) return source
    val matrix = Matrix().apply { postRotate(turns * 90f) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

private fun readExifTransformMatrix(file: File): Matrix? {
    val orientation =
        try {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
            matrix.setRotate(180f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(-90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
        else -> return null
    }
    return matrix
}
