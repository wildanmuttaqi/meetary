package com.atol.meetary.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.graphics.ImageDecoder
import androidx.core.content.FileProvider
import com.atol.meetary.data.repository.MeetingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object PhotoWatermarkManager {

    private const val STORAGE_MAX_DIMENSION = 1600
    private const val STORAGE_JPEG_QUALITY = 88

    fun createTempCameraCapture(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    suspend fun importPhotoFromUri(
        context: Context,
        meetingId: String,
        sourceUri: Uri
    ): File = withContext(Dispatchers.IO) {
        val decoded = decodeDownsampledFromUri(context, sourceUri, STORAGE_MAX_DIMENSION)
            ?: error("Unable to read selected image")
        try {
            saveCompressedPhoto(context, meetingId, decoded)
        } finally {
            decoded.recycle()
        }
    }

    suspend fun importPhotoFromFile(
        context: Context,
        meetingId: String,
        sourceFile: File
    ): File = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            error("Captured photo file is missing or empty")
        }
        val decoded = decodeDownsampledFromFile(sourceFile, STORAGE_MAX_DIMENSION)
            ?: error("Unable to decode captured photo")
        try {
            saveCompressedPhoto(context, meetingId, decoded)
        } finally {
            decoded.recycle()
            runCatching { sourceFile.delete() }
        }
    }

    fun deleteMeetingPhotosDir(context: Context, meetingId: String) {
        val dir = File(File(context.filesDir, "meeting_photos"), meetingId)
        if (dir.exists()) {
            runCatching { dir.deleteRecursively() }
        }
    }

    fun formatWatermarkTimestamp(createdAtMillis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        return fmt.format(Date(createdAtMillis))
    }

    fun formatWatermarkMetadataLine(
        location: String,
        timestampText: String,
        durationText: String
    ): String {
        return buildList {
            if (location.isNotBlank()) add(location.trim())
            if (timestampText.isNotBlank()) add(timestampText.trim())
            if (durationText.isNotBlank()) add("Durasi ${durationText.trim()}")
        }.joinToString("  ·  ")
    }

    fun renderWatermarkedBitmap(
        sourceFile: File,
        title: String,
        location: String,
        createdAtMillis: Long,
        durationMillis: Long,
        maxDimension: Int = 1440
    ): Bitmap? {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return null
        val decoded = decodeDownsampledFromFile(sourceFile, maxDimension) ?: return null
        val mutable = if (decoded.isMutable && decoded.config == Bitmap.Config.ARGB_8888) {
            decoded
        } else {
            val copy = decoded.copy(Bitmap.Config.ARGB_8888, true)
            decoded.recycle()
            copy ?: return null
        }

        val timestampText = formatWatermarkTimestamp(createdAtMillis)
        val durationText = MeetingRepository.formatTimestamp(durationMillis)
        applyWatermarkOverlay(
            bitmap = mutable,
            title = title.ifBlank { "Rapat Meetary" },
            metadataLine = formatWatermarkMetadataLine(location, timestampText, durationText)
        )
        return mutable
    }

    private fun applyWatermarkOverlay(
        bitmap: Bitmap,
        title: String,
        metadataLine: String
    ) {
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val minSide = min(w, h)
        val canvas = Canvas(bitmap)

        val padX = (w * 0.036f).coerceIn(14f, 44f)
        val padBottom = (h * 0.03f).coerceIn(12f, 36f)
        val titleSize = (minSide * 0.042f).coerceIn(16f, 42f)
        val metaSize = (minSide * 0.028f).coerceIn(12f, 28f)
        val brandSize = (minSide * 0.022f).coerceIn(10f, 22f)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = titleSize
            setShadowLayer(4f, 0f, 1.5f, Color.argb(180, 0, 0, 0))
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E9F0")
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = metaSize
            setShadowLayer(3f, 0f, 1f, Color.argb(170, 0, 0, 0))
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = brandSize
            letterSpacing = 0.08f
        }

        val accentBarWidth = (minSide * 0.008f).coerceIn(4f, 9f)
        val accentGap = (minSide * 0.018f).coerceIn(8f, 18f)
        val brandTagText = "MEETARY"
        val brandTagWidth = brandPaint.measureText(brandTagText) + (brandSize * 1.4f)
        val textStartX = padX + accentBarWidth + accentGap
        val textMaxWidth = (w - textStartX - padX - brandTagWidth - 12f).coerceAtLeast(w * 0.5f)

        val titleLines = wrapText(title, titlePaint, textMaxWidth, maxLines = 2)
        val metaLines = wrapText(metadataLine, metaPaint, w - textStartX - padX, maxLines = 2)

        val titleLineHeight = titleSize * 1.2f
        val metaLineHeight = metaSize * 1.3f
        val contentHeight = (titleLines.size * titleLineHeight) +
            (metaLines.size * metaLineHeight) +
            (metaSize * 0.45f)
        val scrimTop = (h - contentHeight - padBottom * 2.4f).coerceAtLeast(h * 0.48f)

        val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                scrimTop,
                0f,
                h,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(145, 10, 13, 18),
                    Color.argb(228, 10, 13, 18)
                ),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, scrimTop, w, h, scrimPaint)

        val blockBottom = h - padBottom
        val blockTop = blockBottom - contentHeight

        // Terracotta vertical accent stripe matching Meetary's studio visual language.
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D9533F")
            style = Paint.Style.FILL
        }
        val barRect = RectF(
            padX,
            blockTop + (titleSize * 0.12f),
            padX + accentBarWidth,
            blockBottom - (metaSize * 0.1f)
        )
        canvas.drawRoundRect(barRect, accentBarWidth / 2f, accentBarWidth / 2f, accentPaint)

        // Subtle pill badge for Meetary brand on top-right of the watermark strip.
        val pillPadH = brandSize * 0.55f
        val pillPadV = brandSize * 0.32f
        val pillW = brandPaint.measureText(brandTagText) + (pillPadH * 2f)
        val pillH = brandSize + (pillPadV * 2f)
        val pillLeft = w - padX - pillW
        val pillTop = blockTop + (titleSize * 0.08f)
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 20, 26, 36)
            style = Paint.Style.FILL
        }
        val pillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val pillRect = RectF(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBgPaint)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBorderPaint)
        canvas.drawText(
            brandTagText,
            pillLeft + pillPadH,
            pillTop + pillPadV + brandSize * 0.85f,
            brandPaint
        )

        var y = blockTop + titleSize
        for (line in titleLines) {
            canvas.drawText(line, textStartX, y, titlePaint)
            y += titleLineHeight
        }
        y += metaSize * 0.2f
        for (line in metaLines) {
            canvas.drawText(line, textStartX, y, metaPaint)
            y += metaLineHeight
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) {
                    lines += current.toString()
                    if (lines.size >= maxLines) break
                }
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines += current.toString()
        }
        // Ellipsize last line cleanly if text exceeded maxLines or maxWidth.
        if (lines.isNotEmpty()) {
            val lastIdx = lines.lastIndex
            var lastLine = lines[lastIdx]
            if (paint.measureText(lastLine) > maxWidth) {
                while (lastLine.length > 3 && paint.measureText("$lastLine...") > maxWidth) {
                    lastLine = lastLine.dropLast(1)
                }
                lines[lastIdx] = "$lastLine..."
            }
        }
        return lines
    }

    private fun saveCompressedPhoto(context: Context, meetingId: String, bitmap: Bitmap): File {
        val dir = File(File(context.filesDir, "meeting_photos"), meetingId).apply { mkdirs() }
        val target = File(dir, "photo_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
        FileOutputStream(target).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, STORAGE_JPEG_QUALITY, out)
            out.flush()
        }
        return target
    }

    private fun decodeDownsampledFromUri(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val srcW = info.size.width
                    val srcH = info.size.height
                    val longest = max(srcW, srcH)
                    if (longest > maxDimension && longest > 0) {
                        val scale = maxDimension.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (srcW * scale).roundToInt().coerceAtLeast(1),
                            (srcH * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }

    private fun decodeDownsampledFromFile(file: File, maxDimension: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return runCatching {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = true
                    val srcW = info.size.width
                    val srcH = info.size.height
                    val longest = max(srcW, srcH)
                    if (longest > maxDimension && longest > 0) {
                        val scale = maxDimension.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (srcW * scale).roundToInt().coerceAtLeast(1),
                            (srcH * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = true
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (max(w, h) > maxDim) {
            sample *= 2
            w /= 2
            h /= 2
        }
        return sample
    }
}
