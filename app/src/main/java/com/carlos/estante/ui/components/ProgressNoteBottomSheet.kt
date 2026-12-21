package com.carlos.estante.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlos.estante.ui.theme.EstanteThemeColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressNoteBottomSheet(
    eyebrowTitle: String,
    bookTitle: String,
    bookSubtitle: String,
    isAudiobook: Boolean,
    totalPages: Int,
    totalDurationMinutes: Int,
    initialPage: Int?,
    initialDurationMinutes: Int?,
    initialPercentage: Float?,
    initialNote: String,
    allowNoteOnly: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (page: Int?, durationMinutes: Int?, percentage: Float?, note: String) -> Unit
) {
    val ext = EstanteThemeColors.extended
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var usePercentage by remember {
        mutableStateOf(initialPage == null && initialDurationMinutes == null && initialPercentage != null)
    }
    var pageInput by remember { mutableStateOf(initialPage?.toString().orEmpty()) }
    var hoursInput by remember {
        mutableStateOf(((initialDurationMinutes ?: 0) / 60).takeIf { it > 0 }?.toString().orEmpty())
    }
    var minsInput by remember {
        mutableStateOf(((initialDurationMinutes ?: 0) % 60).takeIf { it > 0 }?.toString().orEmpty())
    }
    var percentInput by remember {
        mutableStateOf(
            initialPercentage?.let { pct ->
                if (pct % 1f == 0f) pct.toInt().toString()
                else String.format(java.util.Locale.US, "%.1f", pct)
            }.orEmpty()
        )
    }
    var noteInput by remember { mutableStateOf(initialNote) }

    val noteFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.background,
        unfocusedContainerColor = MaterialTheme.colorScheme.background,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = ext.cardBorder
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = ext.cardBackground,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Drag handle matching Stitch modal sheet
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(ext.cardBorder)
                    .align(Alignment.CenterHorizontally)
            )

            // Header: eyebrow + book title + current progress summary + circular close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = eyebrowTitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = bookTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = bookSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = ext.softSurface,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fechar",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Segmented tabs: Página / Tempo | Porcentagem (%)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.softSurface,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        false to (if (isAudiobook) "Tempo" else "Página"),
                        true to "Porcentagem (%)"
                    ).forEach { (isPct, label) ->
                        val selected = usePercentage == isPct
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { usePercentage = isPct }
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Highlighted hero numeric input
            if (!usePercentage) {
                if (isAudiobook) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tempo ouvido",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (totalDurationMinutes > 0) {
                                val h = totalDurationMinutes / 60
                                val m = totalDurationMinutes % 60
                                Text(
                                    text = "Total: ${h}h ${m}min",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.mutedText
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroNumberInput(
                                value = hoursInput,
                                onValueChange = { hoursInput = it.filter { c -> c.isDigit() }.take(4) },
                                placeholder = "0",
                                suffix = "horas",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f)
                            )
                            HeroNumberInput(
                                value = minsInput,
                                onValueChange = { minsInput = it.filter { c -> c.isDigit() }.take(4) },
                                placeholder = "0",
                                suffix = "min",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    val typedPage = pageInput.toIntOrNull()
                    val suffixText = if (totalPages > 0) {
                        val livePct = ((typedPage ?: 0) * 100f / totalPages).coerceIn(0f, 100f).roundToInt()
                        "/ $totalPages ($livePct%)"
                    } else {
                        "págs."
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Página atual",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        HeroNumberInput(
                            value = pageInput,
                            onValueChange = { pageInput = it.filter { c -> c.isDigit() }.take(6) },
                            placeholder = "0",
                            suffix = suffixText,
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                val typedPct = percentInput.toFloatOrNull()?.coerceIn(0f, 100f)
                val suffixText = if (!isAudiobook && totalPages > 0 && typedPct != null) {
                    val estPage = (typedPct * totalPages / 100f).roundToInt()
                    "% (pág. $estPage)"
                } else {
                    "%"
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isAudiobook) "Porcentagem ouvida" else "Porcentagem lida",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HeroNumberInput(
                        value = percentInput,
                        onValueChange = { raw ->
                            val normalized = raw.replace(',', '.')
                            val filtered = buildString {
                                var dotSeen = false
                                for (c in normalized) {
                                    if (c.isDigit()) {
                                        append(c)
                                    } else if (c == '.' && !dotSeen) {
                                        append(c)
                                        dotSeen = true
                                    }
                                }
                            }.take(6)
                            percentInput = filtered
                        },
                        placeholder = "0",
                        suffix = suffixText,
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Optional note / reflection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Nota / reflexão (opcional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    placeholder = {
                        Text("Escreva uma citação ou pensamento sobre este trecho...")
                    },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = noteFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val pageVal = if (!usePercentage && !isAudiobook) pageInput.toIntOrNull() else null
            val durVal = if (!usePercentage && isAudiobook) {
                val h = hoursInput.toIntOrNull() ?: 0
                val m = minsInput.toIntOrNull() ?: 0
                (h * 60 + m).takeIf { hoursInput.isNotBlank() || minsInput.isNotBlank() }
            } else null
            val pctVal = if (usePercentage) percentInput.toFloatOrNull() else null
            val canSave = pageVal != null || durVal != null || pctVal != null ||
                (allowNoteOnly && noteInput.isNotBlank())

            // Cancel / Save buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    color = ext.softSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Cancelar",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Button(
                    enabled = canSave,
                    onClick = { onConfirm(pageVal, durVal, pctVal, noteInput) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(
                        text = "Salvar",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroNumberInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    suffix: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier
) {
    val ext = EstanteThemeColors.extended
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = ext.mutedText.copy(alpha = 0.45f)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    textStyle = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = suffix,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.mutedText,
                maxLines = 1
            )
        }
    }
}
