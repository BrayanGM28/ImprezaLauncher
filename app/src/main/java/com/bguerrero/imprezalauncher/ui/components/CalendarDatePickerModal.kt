package com.bguerrero.imprezalauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography
import java.util.Calendar

/**
 * Selector de fecha tipo calendario adaptado al tema del launcher para evitar
 * digitar fechas manualmente en la pantalla del vehículo.
 */
@Composable
fun CalendarDatePickerModal(
    title: String,
    initialEpochMs: Long,
    onSelectDate: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val initialCal = remember(initialEpochMs) {
        Calendar.getInstance().apply { timeInMillis = initialEpochMs }
    }
    var viewYear by remember(initialEpochMs) { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var viewMonth by remember(initialEpochMs) { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }

    val selectedYear = initialCal.get(Calendar.YEAR)
    val selectedMonth = initialCal.get(Calendar.MONTH)
    val selectedDay = initialCal.get(Calendar.DAY_OF_MONTH)

    val todayCal = remember { Calendar.getInstance() }
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH)
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)

    val firstOfMonth = remember(viewYear, viewMonth) {
        Calendar.getInstance().apply {
            set(viewYear, viewMonth, 1, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOffset = (firstOfMonth.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB020612))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        GlassPanel(
            modifier = Modifier
                .width(420.dp)
                .background(colors.bgTop.copy(alpha = 0.96f), RoundedCornerShape(18.dp))
                .clickable(enabled = false, onClick = {}),
            cornerRadius = 18.dp,
            showBorder = true,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = title,
                        style = ImprezaTypography.greeting.copy(fontSize = 16.sp, color = colors.text),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CalendarChipButton(
                            label = "Hoy",
                            highlighted = true,
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    set(Calendar.HOUR_OF_DAY, 12)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                onSelectDate(cal.timeInMillis)
                            },
                        )
                        CalendarChipButton(
                            label = "Cerrar",
                            highlighted = false,
                            onClick = onDismiss,
                        )
                    }
                }

                // Selector de año y mes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CalendarChipButton(
                        label = "◀",
                        highlighted = false,
                        onClick = {
                            if (viewMonth == Calendar.JANUARY) {
                                viewMonth = Calendar.DECEMBER
                                viewYear -= 1
                            } else {
                                viewMonth -= 1
                            }
                        },
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(
                            text = MONTH_NAMES[viewMonth],
                            style = ImprezaTypography.settingsItem.copy(
                                fontSize = 15.sp,
                                color = colors.text,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        CalendarChipButton(label = "-1 año", highlighted = false, onClick = { viewYear -= 1 })
                        BasicText(
                            text = viewYear.toString(),
                            style = ImprezaTypography.settingsItem.copy(
                                fontSize = 15.sp,
                                color = colors.accent,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        CalendarChipButton(label = "+1 año", highlighted = false, onClick = { viewYear += 1 })
                    }
                    CalendarChipButton(
                        label = "▶",
                        highlighted = false,
                        onClick = {
                            if (viewMonth == Calendar.DECEMBER) {
                                viewMonth = Calendar.JANUARY
                                viewYear += 1
                            } else {
                                viewMonth += 1
                            }
                        },
                    )
                }

                // Encabezado días de semana
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (dayName in DAY_HEADERS) {
                        BasicText(
                            text = dayName,
                            style = ImprezaTypography.gaugeUnit.copy(
                                color = colors.textMuted,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Cuadrícula de días (6 semanas máximo)
                val totalCells = firstDayOffset + daysInMonth
                val rowCount = ((totalCells + 6) / 7).coerceAtLeast(5)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (week in 0 until rowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (dow in 0 until 7) {
                                val cellIndex = week * 7 + dow
                                val dayNum = cellIndex - firstDayOffset + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).height(40.dp))
                                } else {
                                    val isSelected = viewYear == selectedYear &&
                                        viewMonth == selectedMonth &&
                                        dayNum == selectedDay
                                    val isToday = viewYear == todayYear &&
                                        viewMonth == todayMonth &&
                                        dayNum == todayDay
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSelected -> colors.accent
                                                    isToday -> colors.accent.copy(alpha = 0.22f)
                                                    else -> Color.White.copy(alpha = 0.05f)
                                                },
                                                CircleShape,
                                            )
                                            .border(
                                                width = if (isToday && !isSelected) 1.dp else 0.dp,
                                                color = if (isToday && !isSelected) colors.accent else Color.Transparent,
                                                shape = CircleShape,
                                            )
                                            .clickable {
                                                val chosen = Calendar.getInstance().apply {
                                                    set(viewYear, viewMonth, dayNum, 12, 0, 0)
                                                    set(Calendar.MILLISECOND, 0)
                                                }
                                                onSelectDate(chosen.timeInMillis)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        BasicText(
                                            text = dayNum.toString(),
                                            style = ImprezaTypography.gaugeLabel.copy(
                                                color = if (isSelected) Color(0xFF041024) else colors.text,
                                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarChipButton(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                if (highlighted) colors.accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                shape,
            )
            .border(
                width = 0.75.dp,
                color = if (highlighted) colors.accent else colors.glassBorder,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = ImprezaTypography.gaugeUnit.copy(
                color = if (highlighted) colors.accent else colors.text,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

private val MONTH_NAMES = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre",
)

private val DAY_HEADERS = listOf("L", "M", "X", "J", "V", "S", "D")
