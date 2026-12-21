package com.carlos.estante.ui.characters

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import com.carlos.estante.data.local.entity.BookCharacterEntity
import com.carlos.estante.data.local.entity.CharacterRelationEntity
import com.carlos.estante.data.local.model.CharacterRole
import com.carlos.estante.data.local.model.RelationType
import com.carlos.estante.ui.share.PostImageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders a book's Character Map graph (nodes, custom group colors, directed/undirected edges,
 * and parallel relation pills) into a crisp high-resolution PNG and saves it to the Gallery.
 */
object CharacterMapPngRenderer {

    suspend fun renderAndSaveToGallery(
        context: Context,
        bookTitle: String,
        characters: List<BookCharacterEntity>,
        relations: List<CharacterRelationEntity>
    ): Result<Unit> = withContext(Dispatchers.Default) {
        if (characters.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Adicione personagens antes de exportar o mapa."))
        }
        val bitmap = renderBitmap(bookTitle, characters, relations)
        try {
            PostImageRenderer.saveToGallery(context, bitmap, "mapa_$bookTitle")
        } finally {
            bitmap.recycle()
        }
    }

    private fun renderBitmap(
        bookTitle: String,
        characters: List<BookCharacterEntity>,
        relations: List<CharacterRelationEntity>
    ): Bitmap {
        val minX = characters.minOf { it.posX } - 120f
        val maxX = characters.maxOf { it.posX } + 120f
        val minY = characters.minOf { it.posY } - 90f
        val maxY = characters.maxOf { it.posY } + 90f

        val worldW = (maxX - minX).coerceAtLeast(420f)
        val worldH = (maxY - minY).coerceAtLeast(320f)
        val headerH = 96f
        val footerH = 56f

        val maxDim = 3200f
        val scale = min(2.4f, min(maxDim / worldW, (maxDim - headerH - footerH) / worldH)).coerceAtLeast(0.8f)

        val width = (worldW * scale).toInt().coerceIn(720, 3200)
        val height = (worldH * scale + headerH + footerH).toInt().coerceIn(640, 3200)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background (Neutral Editorial Graphite)
        canvas.drawColor(0xFF161618.toInt())

        // Subtle dot grid
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x44383840
            style = Paint.Style.FILL
        }
        val step = 36f * scale
        var gx = step / 2f
        while (gx < width) {
            var gy = headerH + step / 2f
            while (gy < height - footerH) {
                canvas.drawCircle(gx, gy, 1.8f, dotPaint)
                gy += step
            }
            gx += step
        }

        val worldCenterX = (minX + maxX) / 2f
        val worldCenterY = (minY + maxY) / 2f
        val canvasCenterX = width / 2f
        val canvasCenterY = headerH + (height - headerH - footerH) / 2f

        fun toScreen(ch: BookCharacterEntity): Pair<Float, Float> {
            val sx = canvasCenterX + (ch.posX - worldCenterX) * scale
            val sy = canvasCenterY + (ch.posY - worldCenterY) * scale
            return sx to sy
        }

        val charsById = characters.associateBy { it.id }

        // Parallel edge offsets
        val relationOffsets = buildMap<Long, Float> {
            relations.groupBy { rel ->
                minOf(rel.fromCharacterId, rel.toCharacterId) to maxOf(rel.fromCharacterId, rel.toCharacterId)
            }.values.forEach { group ->
                val count = group.size
                group.forEachIndexed { idx, rel ->
                    put(rel.id, (idx - (count - 1) / 2f) * 26f * scale)
                }
            }
        }

        // Draw edges
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f * scale * 0.65f
            strokeCap = Paint.Cap.ROUND
        }
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xF21F1916.toInt()
            style = Paint.Style.FILL
        }
        val pillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * scale * 0.65f
        }
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF3EDE2.toInt()
            textSize = 11.5f * scale
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        relations.forEach { rel ->
            val fromCh = charsById[rel.fromCharacterId] ?: return@forEach
            val toCh = charsById[rel.toCharacterId] ?: return@forEach
            val (rx1, ry1) = toScreen(fromCh)
            val (rx2, ry2) = toScreen(toCh)
            val dx = rx2 - rx1
            val dy = ry2 - ry1
            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
            val offset = relationOffsets[rel.id] ?: 0f
            val nx = -dy / dist * offset
            val ny = dx / dist * offset
            val x1 = rx1 + nx
            val y1 = ry1 + ny
            val x2 = rx2 + nx
            val y2 = ry2 + ny

            val edgeColor = relationColorArgb(rel.relationType)
            linePaint.color = edgeColor
            canvas.drawLine(x1, y1, x2, y2, linePaint)

            if (rel.isDirected) {
                val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                val halfW = 66f * scale
                val halfH = 26f * scale
                val absCos = abs(cos(angle)).toFloat().coerceAtLeast(0.01f)
                val absSin = abs(sin(angle)).toFloat().coerceAtLeast(0.01f)
                val arrowDist = minOf(halfW / absCos, halfH / absSin, dist * 0.45f)
                val tipX = x2 - (arrowDist * cos(angle)).toFloat()
                val tipY = y2 - (arrowDist * sin(angle)).toFloat()
                val arrowSize = 10f * scale
                val path = Path().apply {
                    moveTo(tipX, tipY)
                    lineTo(tipX - (arrowSize * cos(angle - 0.5)).toFloat(), tipY - (arrowSize * sin(angle - 0.5)).toFloat())
                    lineTo(tipX - (arrowSize * cos(angle + 0.5)).toFloat(), tipY - (arrowSize * sin(angle + 0.5)).toFloat())
                    close()
                }
                arrowPaint.color = edgeColor
                canvas.drawPath(path, arrowPaint)
            }

            // Relation label pill
            val midX = (x1 + x2) / 2f
            val midY = (y1 + y2) / 2f
            val label = rel.label.take(22)
            val tw = pillTextPaint.measureText(label)
            val pw = tw + 16f * scale
            val ph = 20f * scale
            val pillRect = RectF(midX - pw / 2f, midY - ph / 2f, midX + pw / 2f, midY + ph / 2f)
            canvas.drawRoundRect(pillRect, ph / 2f, ph / 2f, pillBgPaint)
            pillBorderPaint.color = edgeColor
            canvas.drawRoundRect(pillRect, ph / 2f, ph / 2f, pillBorderPaint)
            val textBaseline = midY - (pillTextPaint.ascent() + pillTextPaint.descent()) / 2f
            canvas.drawText(label, midX, textBaseline, pillTextPaint)
        }

        // Draw character nodes
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1F1916.toInt()
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * scale * 0.7f
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF3EDE2.toInt()
            textSize = 13.5f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val aliasPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFBFB5A6.toInt()
            textSize = 11f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val dotRolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        characters.forEach { ch ->
            val (cx, cy) = toScreen(ch)
            val accent = characterColorArgb(ch)
            val displayName = ch.name.take(22)
            val displayAlias = ch.alias?.trim()?.takeIf { it.isNotEmpty() }?.take(24)

            val nameW = namePaint.measureText(displayName)
            val aliasW = displayAlias?.let { aliasPaint.measureText(it) } ?: 0f
            val cardW = maxOf(108f * scale, maxOf(nameW + 30f * scale, aliasW + 22f * scale)).coerceAtMost(170f * scale)
            val cardH = if (displayAlias != null) 46f * scale else 34f * scale
            val rect = RectF(cx - cardW / 2f, cy - cardH / 2f, cx + cardW / 2f, cy + cardH / 2f)

            canvas.drawRoundRect(rect, 12f * scale, 12f * scale, cardBgPaint)
            cardBorderPaint.color = accent
            canvas.drawRoundRect(rect, 12f * scale, 12f * scale, cardBorderPaint)

            val padX = 10f * scale
            val dotR = 4.2f * scale
            val nameY = if (displayAlias != null) rect.top + 19f * scale else cy - (namePaint.ascent() + namePaint.descent()) / 2f
            dotRolePaint.color = accent
            canvas.drawCircle(rect.left + padX + dotR, nameY - 4f * scale, dotR, dotRolePaint)
            canvas.drawText(displayName, rect.left + padX + dotR * 2f + 6f * scale, nameY, namePaint)

            if (displayAlias != null) {
                canvas.drawText(displayAlias, rect.left + padX, rect.top + 35f * scale, aliasPaint)
            }
        }

        // Header title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF8FAFF.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFA6B4CC.toInt()
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Mapa de Personagens", 32f, 44f, titlePaint)
        canvas.drawText(
            "${bookTitle.take(56)} · ${characters.size} personagens · ${relations.size} relações",
            32f,
            72f,
            subPaint
        )

        // Footer watermark
        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x88FFFFFF.toInt()
            textSize = 18f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText("Gerado no app Estante", width / 2f, height - 20f, wmPaint)

        return bitmap
    }

    private fun characterColorArgb(ch: BookCharacterEntity): Int {
        val hex = ch.customColorHex?.trim()
        if (!hex.isNullOrBlank()) {
            runCatching { return android.graphics.Color.parseColor(hex) }
        }
        return when (ch.role) {
            CharacterRole.PROTAGONIST -> 0xFF6366F1.toInt()
            CharacterRole.ANTAGONIST -> 0xFFEF4444.toInt()
            CharacterRole.ALLY -> 0xFF10B981.toInt()
            CharacterRole.FAMILY -> 0xFFF59E0B.toInt()
            CharacterRole.MENTOR -> 0xFF8B5CF6.toInt()
            CharacterRole.ROMANCE -> 0xFFEC4899.toInt()
            CharacterRole.RIVAL -> 0xFFF97316.toInt()
            CharacterRole.HISTORICAL -> 0xFF06B6D4.toInt()
            CharacterRole.FACTION -> 0xFF14B8A6.toInt()
            CharacterRole.SUPPORTING -> 0xFF64748B.toInt()
        }
    }

    private fun relationColorArgb(type: RelationType): Int = when (type) {
        RelationType.FAMILY -> 0xFFF59E0B.toInt()
        RelationType.ROMANCE -> 0xFFEC4899.toInt()
        RelationType.ALLY -> 0xFF10B981.toInt()
        RelationType.CONFLICT -> 0xFFEF4444.toInt()
        RelationType.NEUTRAL -> 0xFF94A3B8.toInt()
    }
}
