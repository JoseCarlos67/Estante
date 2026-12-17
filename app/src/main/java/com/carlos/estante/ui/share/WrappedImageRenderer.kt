package com.carlos.estante.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.carlos.estante.domain.ReadingStats
import com.carlos.estante.ui.components.formatDurationMinutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Renders a shareable 1080x1920 "Retrospectiva Anual" (Wrapped) PNG card from ReadingStats.
 */
object WrappedImageRenderer {

    suspend fun renderAndShare(
        context: Context,
        stats: ReadingStats,
        accentColor: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val coverBitmaps = stats.favoriteBooksInYear.map { book ->
                loadBitmap(context, book.coverUrl)
            }
            val bitmap = renderBitmap(stats, coverBitmaps, accentColor)
            val outFile = try {
                val cacheDir = File(context.cacheDir, "shared_posts").apply { mkdirs() }
                File(cacheDir, "estante_retrospectiva_${stats.year}.png").also { file ->
                    FileOutputStream(file).use { stream ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                    }
                }
            } finally {
                bitmap.recycle()
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Minha retrospectiva de leitura ${stats.year} no Estante!")
                clipData = android.content.ClipData.newRawUri("Retrospectiva Estante", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Compartilhar Retrospectiva ${stats.year}")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            withContext(kotlinx.coroutines.Dispatchers.Main) {
                context.startActivity(chooser)
            }
        }
    }

    private suspend fun loadBitmap(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        return runCatching {
            val loader = coil.Coil.imageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(400, 600)
                .allowHardware(false)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                (result.drawable as? BitmapDrawable)?.bitmap
            } else {
                null
            }
        }.getOrNull()
    }

    private fun renderBitmap(
        stats: ReadingStats,
        coverBitmaps: List<Bitmap?>,
        accentColor: Int
    ): Bitmap {
        val width = 1080
        val height = 1920
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Rich editorial dark gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(0xFF0E1320.toInt(), 0xFF182238.toInt(), 0xFF0B0F1A.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Soft accent glow at top
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        canvas.drawCircle(width * 0.85f, 220f, 360f, glowPaint)
        canvas.drawCircle(width * 0.15f, 1650f, 320f, glowPaint)

        val pad = 76f
        var cursorY = 140f

        // Header badge
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText("ESTANTE • RETROSPECTIVA", pad, cursorY, badgePaint)
        cursorY += 108f

        // Big Year Title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 112f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText("${stats.year}", pad, cursorY, titlePaint)
        cursorY += 56f

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB8C2D6.toInt()
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Resumo do meu ano literário", pad, cursorY, subPaint)
        cursorY += 72f

        // Metrics 2x2 Grid
        val cardGap = 28f
        val cardW = (width - pad * 2 - cardGap) / 2f
        val cardH = 196f

        val avgRatingText = stats.averageRatingThisYear?.let {
            String.format(Locale("pt", "BR"), "%.1f ★", it)
        } ?: "—"
        val pagesPerDayText = String.format(Locale("pt", "BR"), "%.1f págs/dia", stats.averagePagesPerDay)

        val metrics = listOf(
            "Livros lidos" to "${stats.booksReadThisYear}",
            "Páginas lidas" to "${stats.totalPagesReadThisYear}",
            "Nota média" to avgRatingText,
            if (stats.totalAudioMinutesThisYear > 0) {
                "Audiobooks" to formatDurationMinutes(stats.totalAudioMinutesThisYear)
            } else {
                "Ritmo médio" to pagesPerDayText
            }
        )

        metrics.forEachIndexed { idx, (label, value) ->
            val col = idx % 2
            val row = idx / 2
            val left = pad + col * (cardW + cardGap)
            val top = cursorY + row * (cardH + cardGap)
            drawMetricCard(canvas, RectF(left, top, left + cardW, top + cardH), label, value, accentColor)
        }
        cursorY += cardH * 2 + cardGap + 68f

        // Favorite / Top-rated books covers row
        if (stats.favoriteBooksInYear.isNotEmpty()) {
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 38f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            canvas.drawText("Destaques do ano", pad, cursorY, secPaint)
            cursorY += 36f

            val booksCount = stats.favoriteBooksInYear.size
            val coverGap = 24f
            val coverW = ((width - pad * 2 - coverGap * (booksCount - 1)) / max(booksCount, 1))
                .coerceAtMost(210f)
            val coverH = coverW * 1.48f
            val totalRowW = booksCount * coverW + (booksCount - 1) * coverGap
            var coverX = (width - totalRowW) / 2f

            stats.favoriteBooksInYear.forEachIndexed { idx, book ->
                val rect = RectF(coverX, cursorY, coverX + coverW, cursorY + coverH)
                drawCover(canvas, rect, coverBitmaps.getOrNull(idx), book.title)
                coverX += coverW + coverGap
            }
            cursorY += coverH + 68f
        }

        // Top Authors & Publishers
        if (stats.topAuthors.isNotEmpty()) {
            val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 38f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            canvas.drawText("Autores mais lidos", pad, cursorY, secPaint)
            cursorY += 48f

            val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE6ECF7.toInt()
                textSize = 32f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                textSize = 32f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            stats.topAuthors.take(3).forEachIndexed { idx, (author, count) ->
                val suffix = if (count == 1) "1 livro" else "$count livros"
                val maxAuthorWidth = (width - pad * 2f) - countPaint.measureText(suffix) - 24f
                val rawLabel = "${idx + 1}. $author"
                val fittedLabel = if (itemPaint.measureText(rawLabel) <= maxAuthorWidth) {
                    rawLabel
                } else {
                    var end = rawLabel.length
                    while (end > 4 && itemPaint.measureText(rawLabel.substring(0, end) + "…") > maxAuthorWidth) {
                        end--
                    }
                    rawLabel.substring(0, end).trimEnd() + "…"
                }
                canvas.drawText(fittedLabel, pad, cursorY, itemPaint)
                canvas.drawText(suffix, width - pad, cursorY, countPaint)
                cursorY += 54f
            }
        }

        // Bottom watermark
        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FFFFFF.toInt()
            textSize = 30f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Gerado no app Estante", width / 2f, height - 80f, wmPaint)

        return bitmap
    }

    private fun drawMetricCard(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        accentColor: Int
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x22FFFFFF
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(rect, 28f, 28f, bgPaint)
        canvas.drawRoundRect(rect, 28f, 28f, borderPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB8C2D6.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (value.length > 10) 40f else 56f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText(label, rect.left + 32f, rect.top + 62f, labelPaint)
        canvas.drawText(value, rect.left + 32f, rect.top + 144f, valuePaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        canvas.drawCircle(rect.right - 34f, rect.top + 48f, 8f, dotPaint)
    }

    private fun drawCover(canvas: Canvas, rect: RectF, bmp: Bitmap?, title: String) {
        val path = Path().apply { addRoundRect(rect, 18f, 18f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        if (bmp != null) {
            val scale = max(rect.width() / bmp.width, rect.height() / bmp.height)
            val srcW = rect.width() / scale
            val srcH = rect.height() / scale
            val srcLeft = ((bmp.width - srcW) / 2f).roundToInt().coerceAtLeast(0)
            val srcTop = ((bmp.height - srcH) / 2f).roundToInt().coerceAtLeast(0)
            val srcRect = Rect(
                srcLeft,
                srcTop,
                (srcLeft + srcW).roundToInt().coerceAtMost(bmp.width),
                (srcTop + srcH).roundToInt().coerceAtMost(bmp.height)
            )
            canvas.drawBitmap(bmp, srcRect, rect, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            canvas.drawRect(rect, Paint().apply { color = 0xFF283A5E.toInt() })
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val layout = StaticLayout.Builder
                .obtain(title, 0, title.length, tp, (rect.width() * 0.8f).toInt())
                .setMaxLines(4)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            canvas.save()
            canvas.translate(rect.left + rect.width() * 0.1f, rect.centerY() - layout.height / 2f)
            layout.draw(canvas)
            canvas.restore()
        }
        canvas.restore()
    }
}
