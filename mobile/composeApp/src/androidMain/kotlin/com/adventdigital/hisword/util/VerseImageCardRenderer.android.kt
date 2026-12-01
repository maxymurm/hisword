package com.adventdigital.hisword.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File

actual class VerseImageCardRenderer(private val context: Context) {

    actual fun renderAndShare(verseText: String, reference: String, theme: VerseCardTheme): Boolean {
        return try {
            val size = 1080
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            // Gradient background
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, size.toFloat(), size.toFloat(),
                    theme.bgStartArgb.toInt(),
                    theme.bgEndArgb.toInt(),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

            // Verse text layout
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.textArgb.toInt()
                textSize = when {
                    verseText.length > 260 -> 38f
                    verseText.length > 140 -> 46f
                    else -> 54f
                }
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }
            val horizontalPad = 100
            val textWidth = size - horizontalPad * 2
            val layout = StaticLayout.Builder
                .obtain("\u201C$verseText\u201D", 0, verseText.length + 2, textPaint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(12f, 1.15f)
                .build()

            val topY = ((size - layout.height) / 2f - 40f).coerceAtLeast(120f)
            canvas.save()
            canvas.translate(horizontalPad.toFloat(), topY)
            layout.draw(canvas)
            canvas.restore()

            // Reference footer
            val refPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.accentArgb.toInt()
                textSize = 36f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(reference, size / 2f, (topY + layout.height + 90f).coerceAtMost(size - 120f), refPaint)

            // Subtle watermark
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.accentArgb.toInt()
                alpha = 160
                textSize = 24f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("HisWord", size / 2f, size - 56f, brandPaint)

            // Save to cache & share
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val file = File(dir, "hisword_verse_${System.currentTimeMillis()}.png")
            file.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmap.recycle()

            val uri = try {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } catch (_: Exception) {
                null
            }

            val shareIntent = if (uri != null) {
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, "$verseText — $reference")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "\"$verseText\"\n— $reference (HisWord)")
                }
            }

            val chooser = Intent.createChooser(shareIntent, "Share Verse Card").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }
}
