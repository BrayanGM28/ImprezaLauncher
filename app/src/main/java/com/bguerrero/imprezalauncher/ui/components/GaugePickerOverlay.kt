package com.bguerrero.imprezalauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bguerrero.imprezalauncher.obd.ObdCatalog
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography

/**
 * Selector rápido de variable al tocar uno de los 4 diales (§7.2 y §11).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GaugePickerOverlay(
    slotIndex: Int,
    currentId: String,
    supportedIds: Set<String>,
    unavailableIds: Set<String> = emptySet(),
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val availablePool = if (supportedIds.isNotEmpty()) {
        ObdCatalog.all.filter { it.id in supportedIds }
    } else {
        ObdCatalog.all
    }
    val variables = availablePool.filter { it.id == currentId || it.id !in unavailableIds }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBA020612))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .padding(16.dp),
            cornerRadius = 18.dp,
            showBorder = true,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = "Cambiar dial #${slotIndex + 1}",
                        style = ImprezaTypography.greeting.copy(color = colors.text),
                    )
                    BasicText(
                        text = "Cerrar",
                        style = ImprezaTypography.gaugeLabel.copy(
                            color = colors.textMuted,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                if (variables.isEmpty()) {
                    BasicText(
                        text = "No hay variables soportadas disponibles. Comprueba la conexión o el modo demo.",
                        style = ImprezaTypography.trackArtist.copy(color = colors.textMuted),
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (variable in variables) {
                            val selected = variable.id == currentId
                            val shape = RoundedCornerShape(12.dp)
                            Column(
                                modifier = Modifier
                                    .heightIn(min = 54.dp)
                                    .clip(shape)
                                    .background(
                                        if (selected) colors.accent.copy(alpha = 0.25f)
                                        else Color.White.copy(alpha = 0.06f),
                                        shape,
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 0.75.dp,
                                        color = if (selected) colors.accent else colors.glassBorder,
                                        shape = shape,
                                    )
                                    .clickable { onSelect(variable.id) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                BasicText(
                                    text = variable.shortName,
                                    style = ImprezaTypography.gaugeLabel.copy(
                                        fontSize = 13.sp,
                                        color = if (selected) colors.accent else colors.text,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                BasicText(
                                    text = variable.baseUnit,
                                    style = ImprezaTypography.gaugeUnit.copy(color = colors.textMuted),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
