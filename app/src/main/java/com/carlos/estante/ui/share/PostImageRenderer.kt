package com.carlos.estante.ui.share

import android.content.ContentValues
import android.content.Context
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
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.ReadingStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class PostLayoutType(val label: String) {
    STORY("Story"),
    MINIATURE("Miniatura")
}

enum class PostBackgroundMode(val label: String) {
    BOOK_COVER("Capa do livro"),
    SOLID_COLOR("Cor sólida"),
    TRANSPARENT("Transparente")
}

data class PostTemplateConfig(
    val layoutType: PostLayoutType = PostLayoutType.MINIATURE,
    val backgroundMode: PostBackgroundMode = PostBackgroundMode.BOOK_COVER,
    val blurIntensity: Float = 0.65f,
    val solidBgColor: Int = 0xFF181C26.toInt(),
    val titleColor: Int = Color.WHITE,
    val accentBorderColor: Int = 0xFF7FA3E0.toInt(),
    val showCover: Boolean = true,
    val showTitleAndAuthor: Boolean = true,
    val showRating: Boolean = true,
    val showProgress: Boolean = true,
    val selectedComment: String? = null,
    val roundedCorners: Boolean = true,
    val coloredBorder: Boolean = false
)

object PostImageRenderer {

    suspend fun loadCoverBitmap(context: Context, coverUrl: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (coverUrl.isNullOrBlank()) return@withContext null
        runCatching {
            val loader = context.imageLoader
            val request = ImageRequest.Builder(context)
                .data(coverUrl)
                .allowHardware(false)
                .size(600, 900)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                (result.drawable as? BitmapDrawable)?.bitmap
            } else {
                null
            }
        }.getOrNull()
    }

    fun renderBitmap(
        book: BookEntity,
        coverBitmap: Bitmap?,
        config: PostTemplateConfig,
        scaleFactor: Float = 1f
    ): Bitmap {
        val baseW = 1080
        val baseH = if (config.layoutType == PostLayoutType.STORY) 1920 else 540
        val width = (baseW * scaleFactor).roundToInt().coerceAtLeast(240)
        val height = (baseH * scaleFactor).roundToInt().coerceAtLeast(120)

        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val s = width / 1080f

        val cornerRadius = if (config.roundedCorners) 44f * s else 0f
        val bounds = RectF(0f, 0f, width.toFloat(), height.toFloat())

        canvas.save()
        if (cornerRadius > 0f) {
            val clipPath = Path().apply {
                addRoundRect(bounds, cornerRadius, cornerRadius, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
        }

        // 1. Background
        when (config.backgroundMode) {
            PostBackgroundMode.TRANSPARENT -> {
                // Keep transparent ARGB background for sticker/overlay use
            }
            PostBackgroundMode.SOLID_COLOR -> {
                canvas.drawColor(config.solidBgColor)
            }
            PostBackgroundMode.BOOK_COVER -> {
                if (coverBitmap != null) {
                    val blurRadius = (config.blurIntensity * 22f).roundToInt().coerceIn(0, 24)
                    val bgBmp = if (blurRadius > 0) {
                        fastBlurBitmap(coverBitmap, blurRadius)
                    } else {
                        coverBitmap
                    }
                    drawCenterCropBitmap(canvas, bgBmp, bounds)
                    // Subtle dark readability scrim
                    val scrimPaint = Paint().apply {
                        shader = LinearGradient(
                            0f, 0f, width.toFloat(), height.toFloat(),
                            Color.argb(145, 14, 16, 22),
                            Color.argb(185, 10, 12, 18),
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(bounds, scrimPaint)
                } else {
                    canvas.drawColor(config.solidBgColor)
                }
            }
        }

        // 2. Content Layout
        if (config.layoutType == PostLayoutType.MINIATURE) {
            drawMiniatureContent(canvas, book, coverBitmap, config, width, height, s)
        } else {
            drawStoryContent(canvas, book, coverBitmap, config, width, height, s)
        }

        canvas.restore()

        // 3. Optional colored border
        if (config.coloredBorder) {
            val strokeW = 12f * s
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = config.accentBorderColor
            }
            val inset = strokeW / 2f
            val borderRect = RectF(inset, inset, width - inset, height - inset)
            if (cornerRadius > 0f) {
                canvas.drawRoundRect(borderRect, cornerRadius, cornerRadius, borderPaint)
            } else {
                canvas.drawRect(borderRect, borderPaint)
            }
        }

        return output
    }

    private fun drawMiniatureContent(
        canvas: Canvas,
        book: BookEntity,
        coverBitmap: Bitmap?,
        config: PostTemplateConfig,
        width: Int,
        height: Int,
        s: Float
    ) {
        val pad = 56f * s
        val coverW = 248f * s
        val coverH = 372f * s
        val coverTop = (height - coverH) / 2f
        var textLeft = pad

        if (config.showCover) {
            val coverRect = RectF(pad, coverTop, pad + coverW, coverTop + coverH)
            drawBookCoverCard(canvas, coverBitmap, book.title, coverRect, 18f * s)
            textLeft = coverRect.right + 44f * s
        }

        val textWidth = (width - textLeft - pad).toInt().coerceAtLeast(100)
        var cursorY = coverTop + 26f * s

        if (config.showTitleAndAuthor) {
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = config.titleColor
                textSize = 48f * s
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val titleLayout = StaticLayout.Builder
                .obtain(book.title, 0, book.title.length, titlePaint, textWidth)
                .setMaxLines(2)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            canvas.save()
            canvas.translate(textLeft, cursorY)
            titleLayout.draw(canvas)
            canvas.restore()
            cursorY += titleLayout.height + 12f * s

            val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(config.titleColor, 200)
                textSize = 32f * s
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val authorLayout = StaticLayout.Builder
                .obtain(book.authors, 0, book.authors.length, authorPaint, textWidth)
                .setMaxLines(1)
                .build()
            canvas.save()
            canvas.translate(textLeft, cursorY)
            authorLayout.draw(canvas)
            canvas.restore()
            cursorY += authorLayout.height + 24f * s
        }

        // Progress Pill + Stars Row
        var pillX = textLeft
        if (config.showProgress) {
            val pctLabel = "${book.progressPercent}%"
            val pillW = drawProgressPill(canvas, pctLabel, pillX, cursorY, s)
            pillX += pillW + 22f * s
        }
        val ratingValue = book.effectiveRating ?: 0f
        if (config.showRating && ratingValue > 0f) {
            drawStarsRow(canvas, ratingValue, pillX, cursorY + 8f * s, 36f * s)
        }
        if (config.showProgress || (config.showRating && ratingValue > 0f)) {
            cursorY += 72f * s
        }

        // Optional Comment snippet in Miniature
        val comment = config.selectedComment?.takeIf { it.isNotBlank() }
        if (comment != null) {
            val commentPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(config.titleColor, 225)
                textSize = 26f * s
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            }
            val commentLayout = StaticLayout.Builder
                .obtain("“$comment”", 0, comment.length + 2, commentPaint, textWidth)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(textLeft, cursorY)
            commentLayout.draw(canvas)
            canvas.restore()
        }

        // Subtle watermark bottom-right
        drawWatermark(canvas, width - pad, height - 28f * s, withAlpha(config.titleColor, 130), s)
    }

    private fun drawStoryContent(
        canvas: Canvas,
        book: BookEntity,
        coverBitmap: Bitmap?,
        config: PostTemplateConfig,
        width: Int,
        height: Int,
        s: Float
    ) {
        val centerX = width / 2f
        val pad = 84f * s
        val contentW = (width - pad * 2).toInt()
        var cursorY = 170f * s

        // Status header caption
        val statusCaption = when (book.status) {
            ReadingStatus.READ -> "Leitura concluída"
            ReadingStatus.READING -> if (book.isAudiobook) "Ouvindo agora" else "Lendo agora"
            ReadingStatus.WANT_TO_READ -> "Na lista de leitura"
            ReadingStatus.ABANDONED -> "Leitura pausada"
        }
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(config.titleColor, 225)
            textSize = 42f * s
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(statusCaption, centerX, cursorY, statusPaint)
        cursorY += 68f * s

        // Book cover centered
        if (config.showCover) {
            val coverW = 420f * s
            val coverH = 620f * s
            val coverRect = RectF(
                centerX - coverW / 2f,
                cursorY,
                centerX + coverW / 2f,
                cursorY + coverH
            )
            drawBookCoverCard(canvas, coverBitmap, book.title, coverRect, 24f * s)
            cursorY = coverRect.bottom + 56f * s
        } else {
            cursorY += 80f * s
        }

        if (config.showTitleAndAuthor) {
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = config.titleColor
                textSize = 58f * s
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val titleLayout = StaticLayout.Builder
                .obtain(book.title, 0, book.title.length, titlePaint, contentW)
                .setMaxLines(2)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            canvas.save()
            canvas.translate(pad, cursorY)
            titleLayout.draw(canvas)
            canvas.restore()
            cursorY += titleLayout.height + 16f * s

            val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(config.titleColor, 200)
                textSize = 36f * s
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val authorLayout = StaticLayout.Builder
                .obtain(book.authors, 0, book.authors.length, authorPaint, contentW)
                .setMaxLines(1)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            canvas.save()
            canvas.translate(pad, cursorY)
            authorLayout.draw(canvas)
            canvas.restore()
            cursorY += authorLayout.height + 40f * s
        }

        // Centered Stars + Progress Pill
        val ratingValue = book.effectiveRating ?: 0f
        val hasStars = config.showRating && ratingValue > 0f
        if (hasStars) {
            val starSize = 50f * s
            val totalStarsW = 5 * starSize + 4 * 12f * s
            drawStarsRow(canvas, ratingValue, centerX - totalStarsW / 2f, cursorY, starSize)
            cursorY += starSize + 30f * s
        }

        if (config.showProgress) {
            val pctLabel = if (book.isAudiobook) "${book.progressPercent}% ouvido" else "${book.progressPercent}% lido"
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 32f * s
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val textW = pillPaint.measureText(pctLabel)
            val pillW = textW + 64f * s
            drawProgressPill(canvas, pctLabel, centerX - pillW / 2f, cursorY, s)
            cursorY += 86f * s
        }

        // Paper-style Note Card (inspired by reference image #6)
        val comment = config.selectedComment?.takeIf { it.isNotBlank() }
        if (comment != null) {
            val cardPad = 42f * s
            val noteTextW = (contentW - cardPad * 2).toInt()
            val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF231C16.toInt()
                textSize = 33f * s
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val noteLayout = StaticLayout.Builder
                .obtain(comment, 0, comment.length, notePaint, noteTextW)
                .setMaxLines(7)
                .build()

            val headerH = 54f * s
            val cardH = min(noteLayout.height + headerH + cardPad * 1.6f, height - cursorY - 120f * s)
            if (cardH > 120f * s) {
                val cardRect = RectF(pad, cursorY, width - pad, cursorY + cardH)
                val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFAFAF7F2.toInt()
                    setShadowLayer(22f * s, 0f, 10f * s, Color.argb(90, 0, 0, 0))
                }
                canvas.drawRoundRect(cardRect, 28f * s, 28f * s, cardPaint)

                val noteHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFD4922A.toInt()
                    textSize = 28f * s
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                canvas.drawText("Notas", cardRect.left + cardPad, cardRect.top + cardPad + 16f * s, noteHeaderPaint)

                canvas.save()
                canvas.translate(cardRect.left + cardPad, cardRect.top + cardPad + 42f * s)
                noteLayout.draw(canvas)
                canvas.restore()
            }
        }

        // Watermark bottom center
        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(config.titleColor, 150)
            textSize = 28f * s
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Estante", centerX, height - 56f * s, wmPaint)
    }

    private fun drawBookCoverCard(
        canvas: Canvas,
        coverBitmap: Bitmap?,
        title: String,
        rect: RectF,
        radius: Float
    ) {
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF232836.toInt()
            setShadowLayer(28f, 0f, 14f, Color.argb(135, 0, 0, 0))
        }
        canvas.drawRoundRect(rect, radius, radius, shadowPaint)

        canvas.save()
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.clipPath(path)
        if (coverBitmap != null) {
            drawCenterCropBitmap(canvas, coverBitmap, rect)
        } else {
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF2C4A7E.toInt()
            }
            canvas.drawRect(rect, fallbackPaint)
            val txtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = rect.width() * 0.12f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val layout = StaticLayout.Builder
                .obtain(title, 0, title.length, txtPaint, (rect.width() * 0.8f).toInt())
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

    private fun drawProgressPill(
        canvas: Canvas,
        label: String,
        left: Float,
        top: Float,
        s: Float
    ): Float {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF181C26.toInt()
            textSize = 32f * s
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val textW = textPaint.measureText(label)
        val pillW = textW + 56f * s
        val pillH = 54f * s
        val pillRect = RectF(left, top, left + pillW, top + pillH)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, bgPaint)
        val textY = pillRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(label, left + 28f * s, textY, textPaint)
        return pillW
    }

    private fun drawStarsRow(
        canvas: Canvas,
        rating: Float,
        startX: Float,
        topY: Float,
        starSize: Float
    ) {
        val filledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF5B731.toInt()
            textSize = starSize
        }
        val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 255, 255, 255)
            textSize = starSize
        }
        var x = startX
        val baseline = topY + starSize * 0.82f
        val glyphWidth = filledPaint.measureText("★")
        for (i in 1..5) {
            when {
                rating >= i.toFloat() -> {
                    canvas.drawText("★", x, baseline, filledPaint)
                }
                rating >= i - 0.5f -> {
                    canvas.drawText("☆", x, baseline, emptyPaint)
                    canvas.save()
                    canvas.clipRect(x, topY, x + glyphWidth / 2f, topY + starSize * 1.2f)
                    canvas.drawText("★", x, baseline, filledPaint)
                    canvas.restore()
                }
                else -> {
                    canvas.drawText("☆", x, baseline, emptyPaint)
                }
            }
            x += starSize * 1.05f
        }
    }

    private fun drawWatermark(canvas: Canvas, rightX: Float, bottomY: Float, color: Int, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = 24f * s
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Estante", rightX, bottomY, paint)
    }

    private fun drawCenterCropBitmap(canvas: Canvas, bitmap: Bitmap, dest: RectF) {
        val bmpW = bitmap.width.toFloat()
        val bmpH = bitmap.height.toFloat()
        val scale = max(dest.width() / bmpW, dest.height() / bmpH)
        val srcW = dest.width() / scale
        val srcH = dest.height() / scale
        val srcLeft = ((bmpW - srcW) / 2f).roundToInt().coerceAtLeast(0)
        val srcTop = ((bmpH - srcH) / 2f).roundToInt().coerceAtLeast(0)
        val srcRect = Rect(
            srcLeft,
            srcTop,
            (srcLeft + srcW).roundToInt().coerceAtMost(bitmap.width),
            (srcTop + srcH).roundToInt().coerceAtMost(bitmap.height)
        )
        canvas.drawBitmap(bitmap, srcRect, dest, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    /**
     * Fast downscaled multi-pass box blur (works on all Android API levels without RenderScript).
     */
    private fun fastBlurBitmap(source: Bitmap, radius: Int): Bitmap {
        val smallW = (source.width / 4).coerceAtLeast(32)
        val smallH = (source.height / 4).coerceAtLeast(32)
        val scaled = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val r = (radius / 2).coerceIn(1, 14)
        val pixels = IntArray(smallW * smallH)
        scaled.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        if (scaled != source) {
            scaled.recycle()
        }
        val temp = IntArray(smallW * smallH)

        repeat(2) {
            // Horizontal pass
            for (y in 0 until smallH) {
                val rowOffset = y * smallW
                for (x in 0 until smallW) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    var count = 0
                    val xStart = max(0, x - r)
                    val xEnd = min(smallW - 1, x + r)
                    for (ix in xStart..xEnd) {
                        val c = pixels[rowOffset + ix]
                        rSum += (c shr 16) and 0xFF
                        gSum += (c shr 8) and 0xFF
                        bSum += c and 0xFF
                        count++
                    }
                    temp[rowOffset + x] = (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
                }
            }
            // Vertical pass
            for (x in 0 until smallW) {
                for (y in 0 until smallH) {
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    var count = 0
                    val yStart = max(0, y - r)
                    val yEnd = min(smallH - 1, y + r)
                    for (iy in yStart..yEnd) {
                        val c = temp[iy * smallW + x]
                        rSum += (c shr 16) and 0xFF
                        gSum += (c shr 8) and 0xFF
                        bSum += c and 0xFF
                        count++
                    }
                    pixels[y * smallW + x] = (0xFF shl 24) or ((rSum / count) shl 16) or ((gSum / count) shl 8) or (bSum / count)
                }
            }
        }

        val blurred = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
        blurred.setPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        return blurred
    }

    suspend fun saveToShareCache(context: Context, bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared_posts").apply { mkdirs() }
        // Prune old cached shares so disk cache stays bounded
        dir.listFiles()
            ?.filter { it.name.startsWith("estante_post_") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(5)
            ?.forEach { runCatching { it.delete() } }

        val file = File(dir, "estante_post_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun saveToGallery(context: Context, bitmap: Bitmap, titleSlug: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = titleSlug.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32)
                val filename = "Estante_${safeName}_${System.currentTimeMillis()}.png"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Estante")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Não foi possível salvar na galeria")

                    try {
                        resolver.openOutputStream(uri)?.use { out ->
                            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                                error("Falha ao codificar imagem PNG")
                            }
                        } ?: error("Erro ao gravar arquivo PNG")

                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    } catch (e: Throwable) {
                        runCatching { resolver.delete(uri, null, null) }
                        throw e
                    }
                } else {
                    // Android 8-9: save inside app-scoped Pictures dir (requires no WRITE_EXTERNAL_STORAGE)
                    val dir = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir,
                        "Estante"
                    ).apply { mkdirs() }
                    val file = File(dir, filename)
                    FileOutputStream(file).use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            error("Falha ao codificar imagem PNG")
                        }
                    }
                }
                Unit
            }
        }
}
