package com.carlos.estante.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TabletMac
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.carlos.estante.data.local.model.BookFormat
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.ui.theme.EstanteThemeColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val DATE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

fun formatEpochDay(epochDay: Long?): String {
    if (epochDay == null) return "—"
    return LocalDate.ofEpochDay(epochDay).format(DATE_FORMATTER)
}

fun formatEpochMillis(millis: Long): String {
    return Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DATE_TIME_FORMATTER)
}

fun formatEpochMillisDateOnly(millis: Long): String {
    return Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DATE_FORMATTER)
}

fun formatDurationMinutes(totalMinutes: Int): String {
    if (totalMinutes <= 0) return "0min"
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}min"
        hours > 0 -> "${hours}h"
        else -> "${mins}min"
    }
}

fun BookFormat.icon(): ImageVector = when (this) {
    BookFormat.PHYSICAL -> Icons.AutoMirrored.Rounded.MenuBook
    BookFormat.KINDLE -> Icons.Rounded.TabletMac
    BookFormat.MOBILE -> Icons.Rounded.PhoneAndroid
    BookFormat.AUDIOBOOK -> Icons.Rounded.Headphones
}

/**
 * Material Symbols `barcode_scanner` vector icon (4 corner brackets + vertical barcode lines),
 * matching the Stitch design system.
 */
val BarcodeScannerIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "BarcodeScannerIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            // Top-left bracket
            moveTo(2f, 8f); lineTo(2f, 4f); lineTo(6f, 4f); lineTo(6f, 5.8f); lineTo(3.8f, 5.8f); lineTo(3.8f, 8f); close()
            // Top-right bracket
            moveTo(18f, 4f); lineTo(22f, 4f); lineTo(22f, 8f); lineTo(20.2f, 8f); lineTo(20.2f, 5.8f); lineTo(18f, 5.8f); close()
            // Bottom-left bracket
            moveTo(2f, 16f); lineTo(3.8f, 16f); lineTo(3.8f, 18.2f); lineTo(6f, 18.2f); lineTo(6f, 20f); lineTo(2f, 20f); close()
            // Bottom-right bracket
            moveTo(20.2f, 16f); lineTo(22f, 16f); lineTo(22f, 20f); lineTo(18f, 20f); lineTo(18f, 18.2f); lineTo(20.2f, 18.2f); close()
            // Vertical barcode bars
            moveTo(5.5f, 7f); lineTo(7.2f, 7f); lineTo(7.2f, 17f); lineTo(5.5f, 17f); close()
            moveTo(8.5f, 7f); lineTo(9.8f, 7f); lineTo(9.8f, 17f); lineTo(8.5f, 17f); close()
            moveTo(11f, 7f); lineTo(13.2f, 7f); lineTo(13.2f, 17f); lineTo(11f, 17f); close()
            moveTo(14.4f, 7f); lineTo(15.7f, 7f); lineTo(15.7f, 17f); lineTo(14.4f, 17f); close()
            moveTo(16.9f, 7f); lineTo(18.5f, 7f); lineTo(18.5f, 17f); lineTo(16.9f, 17f); close()
        }
    }.build()
}

/**
 * Material Symbols `shelves` / bookcase vector icon shared by the bottom bar and 3D shelf toggle.
 */
val BookshelfIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "BookshelfIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(3f, 3f); lineTo(5f, 3f); lineTo(5f, 21f); lineTo(3f, 21f); close()
            moveTo(19f, 3f); lineTo(21f, 3f); lineTo(21f, 21f); lineTo(19f, 21f); close()
            moveTo(3f, 3f); lineTo(21f, 3f); lineTo(21f, 5f); lineTo(3f, 5f); close()
            moveTo(3f, 11.5f); lineTo(21f, 11.5f); lineTo(21f, 13.5f); lineTo(3f, 13.5f); close()
            moveTo(3f, 19f); lineTo(21f, 19f); lineTo(21f, 21f); lineTo(3f, 21f); close()
            moveTo(6.5f, 6.2f); lineTo(9.2f, 6.2f); lineTo(9.2f, 11.5f); lineTo(6.5f, 11.5f); close()
            moveTo(10.2f, 7.2f); lineTo(12.8f, 7.2f); lineTo(12.8f, 11.5f); lineTo(10.2f, 11.5f); close()
            moveTo(13.8f, 6.5f); lineTo(16.6f, 6.5f); lineTo(16.6f, 11.5f); lineTo(13.8f, 11.5f); close()
            moveTo(6.5f, 14.5f); lineTo(9.5f, 14.5f); lineTo(9.5f, 19f); lineTo(6.5f, 19f); close()
            moveTo(10.5f, 15.2f); lineTo(13.2f, 15.2f); lineTo(13.2f, 19f); lineTo(10.5f, 19f); close()
            moveTo(14.5f, 14.4f); lineTo(17.2f, 14.9f); lineTo(16.3f, 19f); lineTo(13.6f, 18.5f); close()
        }
    }.build()
}

/**
 * Lightweight ripple click modifier (avoids Modifier.composed overhead for 60fps scrolling & clicks).
 */
fun Modifier.tactileClickable(
    @Suppress("UNUSED_PARAMETER") pressedScale: Float = 0.97f,
    @Suppress("UNUSED_PARAMETER") enableHaptic: Boolean = true,
    onClick: () -> Unit
): Modifier = this.clickable(onClick = onClick)

@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    borderColor: Color = EstanteThemeColors.extended.cardBorder,
    borderWidth: Dp = 1.dp,
    cornerRadius: Dp = 16.dp,
    backgroundColor: Color = EstanteThemeColors.extended.cardBackground,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val isLight = MaterialTheme.colorScheme.background.red > 0.5f
    val elevation = if (isLight) 2.dp else 0.dp
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = backgroundColor,
            shadowElevation = elevation,
            border = BorderStroke(borderWidth, borderColor)
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = backgroundColor,
            shadowElevation = elevation,
            border = BorderStroke(borderWidth, borderColor)
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun StatusPillBadge(
    status: ReadingStatus,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    val (bg, fg) = when (status) {
        ReadingStatus.READ -> ext.tealContainer to ext.onTealContainer
        ReadingStatus.READING -> ext.readingBadgeContainer to ext.onReadingBadgeContainer
        ReadingStatus.WANT_TO_READ -> ext.neutralBadgeContainer to ext.onNeutralBadgeContainer
        ReadingStatus.ABANDONED -> ext.abandonedBadgeContainer to ext.onAbandonedBadgeContainer
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun FormatTagPill(
    format: BookFormat,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = ext.softSurface,
        border = BorderStroke(0.5.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = format.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = format.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun BookCover(
    coverUrl: String?,
    title: String,
    format: BookFormat = BookFormat.PHYSICAL,
    width: Dp = 64.dp,
    height: Dp = 96.dp,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(8.dp))
            .background(ext.softSurface)
            .border(1.dp, ext.cardBorder, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = format.icon(),
            contentDescription = title,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
            modifier = Modifier.size(width * 0.42f)
        )
        if (!coverUrl.isNullOrBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = "Capa de $title",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
fun StarRatingBar(
    rating: Float?,
    onRatingChange: ((Float?) -> Unit)? = null,
    starSize: Dp = 24.dp,
    showNumericLabel: Boolean = true,
    modifier: Modifier = Modifier
) {
    val activeColor = Color(0xFFD4922A)
    val inactiveColor = MaterialTheme.colorScheme.outline
    val current = rating ?: 0f

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (star in 1..5) {
            val fullValue = star.toFloat()
            val halfValue = star - 0.5f
            val iconVector = when {
                current >= fullValue -> Icons.Rounded.Star
                current >= halfValue -> Icons.AutoMirrored.Rounded.StarHalf
                else -> Icons.Rounded.StarBorder
            }
            val isHighlighted = current >= halfValue
            Icon(
                imageVector = iconVector,
                contentDescription = "$star estrelas",
                tint = if (isHighlighted) activeColor else inactiveColor,
                modifier = Modifier
                    .size(starSize)
                    .then(
                        if (onRatingChange != null) {
                            Modifier.clickable {
                                val next = when {
                                    current == fullValue -> halfValue
                                    current == halfValue && star == 1 -> null
                                    else -> fullValue
                                }
                                onRatingChange(next)
                            }
                        } else {
                            Modifier
                        }
                    )
            )
        }
        if (showNumericLabel && rating != null && rating > 0f) {
            Spacer(modifier = Modifier.width(4.dp))
            val formatted = if (rating % 1f == 0f) {
                "${rating.toInt()},0"
            } else {
                String.format(java.util.Locale("pt", "BR"), "%.1f", rating)
            }
            Text(
                text = formatted,
                style = MaterialTheme.typography.labelMedium,
                color = activeColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
