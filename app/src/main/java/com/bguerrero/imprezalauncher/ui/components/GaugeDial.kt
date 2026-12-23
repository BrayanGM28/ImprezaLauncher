package com.bguerrero.imprezalauncher.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bguerrero.imprezalauncher.core.AlertSeverity
import com.bguerrero.imprezalauncher.core.GaugeMetricState
import com.bguerrero.imprezalauncher.ui.theme.ImprezaDimens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography

/**
 * Dial circular de 270° desde 135° dibujado en Canvas (§7.2 y §14).
 * Extremos redondeados, interpolación corta (180 ms) y color por severidad.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GaugeDial(
    metric: GaugeMetricState,
    dimmed: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    val targetProgress = if (dimmed) 0f else metric.progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 180),
        label = "gauge_progress_${metric.id}",
    )

    val arcColor = when {
        dimmed -> colors.textMuted.copy(alpha = 0.45f)
        metric.severity == AlertSeverity.CRITICAL -> colors.crit
        metric.severity == AlertSeverity.WARNING -> colors.warn
        else -> colors.accent
    }

    val valueText = if (dimmed) "—" else metric.valueText

    Column(
        modifier = modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier.size(76.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = ImprezaDimens.gaugeStrokeWidth.toPx()
                val inset = strokePx / 2f + 1.dp.toPx()
                val arcSize = Size(
                    width = (size.width - inset * 2f).coerceAtLeast(1f),
                    height = (size.height - inset * 2f).coerceAtLeast(1f),
                )
                val topLeft = Offset(inset, inset)
                val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)

                // Pista base de 270°
                drawArc(
                    color = colors.gaugeTrack,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = stroke,
                )

                // Arco activo
                if (animatedProgress > 0.005f) {
                    drawArc(
                        color = arcColor,
                        startAngle = 135f,
                        sweepAngle = 270f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(top = 3.dp),
            ) {
                BasicText(
                    text = valueText,
                    maxLines = 1,
                    style = ImprezaTypography.gaugeValue.copy(
                        color = if (dimmed) colors.textMuted else colors.text,
                    ),
                )
                BasicText(
                    text = metric.unit,
                    maxLines = 1,
                    style = ImprezaTypography.gaugeUnit.copy(
                        color = colors.textMuted,
                    ),
                )
            }
        }

        BasicText(
            text = metric.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = ImprezaTypography.gaugeLabel.copy(
                color = colors.textSoft,
            ),
        )
    }
}
