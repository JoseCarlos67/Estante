package com.carlos.estante.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.carlos.estante.data.local.entity.BookEntity
import com.carlos.estante.data.local.model.ReadingStatus
import com.carlos.estante.ui.components.icon
import com.carlos.estante.ui.components.tactileClickable
import com.carlos.estante.ui.theme.EstanteThemeColors

@Composable
fun Bookshelf3DRow(
    books: List<BookEntity>,
    noteCounts: Map<Long, Int>,
    onBookClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.3f

    // Recessed bookcase alcove + wooden plank
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Subtle warm alcove shadow behind books
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(174.dp)
                    .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = if (isDark) {
                                listOf(Color(0xFF1D1713), Color(0xFF120E0B))
                            } else {
                                listOf(Color(0xFFEDE4D6), Color(0xFFE1D5C3))
                            }
                        )
                    )
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                // Books standing on the shelf
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.Start),
                    verticalAlignment = Alignment.Bottom
                ) {
                    books.forEach { book ->
                        Book3DItem(
                            book = book,
                            noteCount = noteCounts[book.id] ?: 0,
                            onClick = { onBookClick(book.id) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(3 - books.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                // 3D Wooden Shelf Plank with perspective top, front lip & cast shadow
                WoodenShelfPlank(isDark = isDark)
            }
        }

        // Clean titles + note count under the shelf lip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            books.forEach { book ->
                val notes = noteCounts[book.id] ?: 0
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onBookClick(book.id) },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (book.isAudiobook) "${book.progressPercent}% ouvido" else "${book.progressPercent}% lido",
                        style = MaterialTheme.typography.labelSmall,
                        color = EstanteThemeColors.extended.tealAccent,
                        maxLines = 1
                    )
                }
            }
            repeat(3 - books.size) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Book3DItem(
    book: BookEntity,
    noteCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    // Visual book thickness proportional to page count (or duration for audiobooks)
    val pageEdgeWidth = when {
        book.isAudiobook -> 7.dp
        book.totalPages >= 500 -> 11.dp
        book.totalPages >= 250 -> 8.dp
        else -> 6.dp
    }

    val statusDotColor = when (book.status) {
        ReadingStatus.READ -> ext.tealAccent
        ReadingStatus.READING -> MaterialTheme.colorScheme.primary
        ReadingStatus.WANT_TO_READ -> Color(0xFF9C8F80)
        ReadingStatus.ABANDONED -> MaterialTheme.colorScheme.error
    }

    Column(
        modifier = modifier.tactileClickable(pressedScale = 0.94f, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Contact shadow on shelf directly beneath book
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(10.dp)
                    .offset(y = 3.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent)
                        )
                    )
            )

            // 3D Book Assembly (Cover + Right Page Block)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .graphicsLayer {
                        rotationY = -12f
                        cameraDistance = 14f * density
                    }
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 3.dp, bottomEnd = 3.dp),
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.65f)
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Front Cover with realistic hardcover spine lighting
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 2.dp, bottomEnd = 2.dp))
                        .background(ext.softSurface)
                        .border(
                            width = 0.6.dp,
                            color = Color.Black.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 2.dp, bottomEnd = 2.dp)
                        )
                ) {
                    // Fallback placeholder if no cover
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = book.format.icon(),
                            contentDescription = book.title,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (!book.coverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = book.coverUrl,
                            contentDescription = "Capa de ${book.title}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Spine crease + glossy hardcover highlight overlay
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.35f),
                                    0.07f to Color.White.copy(alpha = 0.22f),
                                    0.13f to Color.Black.copy(alpha = 0.14f),
                                    0.22f to Color.Transparent,
                                    0.94f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.18f)
                                )
                            )
                    )

                    // Status dot top-right
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                            .border(1.dp, Color.White, CircleShape)
                    )

                    // Format mini icon bottom-left
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = Color.Black.copy(alpha = 0.58f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(5.dp)
                    ) {
                        Icon(
                            imageVector = book.format.icon(),
                            contentDescription = book.format.label,
                            tint = Color.White,
                            modifier = Modifier
                                .padding(3.dp)
                                .size(11.dp)
                        )
                    }
                }

                // 3D Paper Pages Edge on the right side
                Box(
                    modifier = Modifier
                        .width(pageEdgeWidth)
                        .fillMaxHeight(0.96f)
                        .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFFD8CEBE),
                                    Color(0xFFF6F1E7),
                                    Color(0xFFE5DAC8),
                                    Color(0xFFCDC1AE)
                                )
                            )
                        )
                        .border(
                            width = 0.5.dp,
                            color = Color(0xFF9E907C),
                            shape = RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp)
                        )
                )
            }
        }
    }
}

@Composable
private fun WoodenShelfPlank(isDark: Boolean) {
    val topLight = if (isDark) Color(0xFF5A3D28) else Color(0xFFC89B6E)
    val topDark = if (isDark) Color(0xFF422A1A) else Color(0xFFA7784C)
    val frontLight = if (isDark) Color(0xFF3E2616) else Color(0xFF8F5E34)
    val frontDark = if (isDark) Color(0xFF28170C) else Color(0xFF6B411E)
    val bevelHighlight = if (isDark) Color(0xFF7B563A) else Color(0xFFE2BE96)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
    ) {
        val w = size.width
        val topH = 11.dp.toPx()
        val frontH = 12.dp.toPx()
        val inset = 8.dp.toPx()

        // Perspective top surface of wooden shelf (trapezoid)
        val topPath = Path().apply {
            moveTo(inset, 0f)
            lineTo(w - inset, 0f)
            lineTo(w, topH)
            lineTo(0f, topH)
            close()
        }
        drawPath(
            path = topPath,
            brush = Brush.verticalGradient(
                colors = listOf(topDark, topLight),
                startY = 0f,
                endY = topH
            )
        )

        // Front wooden lip
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(frontLight, frontDark),
                startY = topH,
                endY = topH + frontH
            ),
            topLeft = Offset(0f, topH),
            size = androidx.compose.ui.geometry.Size(w, frontH)
        )

        // Crisp bevel highlight along the front edge
        drawLine(
            color = bevelHighlight.copy(alpha = 0.7f),
            start = Offset(0f, topH),
            end = Offset(w, topH),
            strokeWidth = 1.2.dp.toPx()
        )

        // Soft cast shadow underneath the shelf plank
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
                startY = topH + frontH,
                endY = size.height
            ),
            topLeft = Offset(4.dp.toPx(), topH + frontH),
            size = androidx.compose.ui.geometry.Size(w - 8.dp.toPx(), size.height - (topH + frontH))
        )
    }
}
