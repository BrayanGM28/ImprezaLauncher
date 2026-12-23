package com.bguerrero.imprezalauncher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bguerrero.imprezalauncher.R
import com.bguerrero.imprezalauncher.core.AlertSeverity
import com.bguerrero.imprezalauncher.core.CarAlertState
import com.bguerrero.imprezalauncher.core.ScreenMode
import com.bguerrero.imprezalauncher.ui.icons.LauncherIcons
import com.bguerrero.imprezalauncher.ui.theme.ImprezaDimens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography

/**
 * Columna izquierda fija siempre visible en los tres modos (§7.1).
 * 3 botones arriba, Apps grande al centro y 3 botones abajo.
 * Botones metalizados sin borde blanco; el color solo comunica estado.
 */
@Composable
fun LeftRail(
    currentMode: ScreenMode,
    isHomePageOneVisible: Boolean,
    isConnectionsActive: Boolean,
    activeAlert: CarAlertState?,
    isSettingsOpen: Boolean,
    onHomeClick: () -> Unit,
    onHomeLongClick: () -> Unit,
    onModeClick: () -> Unit,
    onModeLongClick: () -> Unit,
    onConnectionsClick: () -> Unit,
    onConnectionsLongClick: () -> Unit,
    onAppsClick: () -> Unit,
    onZlinkClick: () -> Unit,
    onZlinkLongClick: () -> Unit,
    onRadioClick: () -> Unit,
    onRadioLongClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onSettingsLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    // Insignia de alerta en Inicio cuando hay alerta y no estamos viendo Base página 1 (§7.1)
    val showHomeAlert = activeAlert != null && !isHomePageOneVisible
    val homeAlertColor = when (activeAlert?.severity) {
        AlertSeverity.CRITICAL -> colors.crit
        AlertSeverity.WARNING -> colors.warn
        else -> null
    }
    val homeLabel = if (showHomeAlert) {
        activeAlert!!.shortBadge
    } else {
        stringResource(R.string.rail_home)
    }

    GlassPanel(
        modifier = modifier
            .width(ImprezaDimens.railWidth)
            .fillMaxHeight(),
        cornerRadius = ImprezaDimens.glassRadius,
        showBorder = false, // sin borde en la columna (§6)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MetallicRailButton(
                icon = LauncherIcons.Home,
                label = homeLabel,
                isActive = isHomePageOneVisible && !isSettingsOpen,
                alertRingColor = if (showHomeAlert) homeAlertColor else null,
                onClick = onHomeClick,
                onLongClick = onHomeLongClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            MetallicRailButton(
                icon = LauncherIcons.ModeGrid,
                label = currentMode.railLabel,
                isActive = currentMode != ScreenMode.BASE && !isSettingsOpen,
                onClick = onModeClick,
                onLongClick = onModeLongClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            MetallicRailButton(
                icon = LauncherIcons.Connections,
                label = stringResource(R.string.rail_connections),
                statusDotColor = if (isConnectionsActive) colors.ok else null,
                onClick = onConnectionsClick,
                onLongClick = onConnectionsLongClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            // Botón Apps grande al centro
            MetallicRailButton(
                icon = LauncherIcons.AppsGrid,
                label = stringResource(R.string.rail_apps),
                isLarge = true,
                onClick = onAppsClick,
                onLongClick = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.46f),
            )
            MetallicRailButton(
                icon = LauncherIcons.Zlink,
                label = stringResource(R.string.rail_zlink),
                onClick = onZlinkClick,
                onLongClick = onZlinkLongClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            MetallicRailButton(
                icon = LauncherIcons.Radio,
                label = stringResource(R.string.rail_radio),
                onClick = onRadioClick,
                onLongClick = onRadioLongClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            MetallicRailButton(
                icon = LauncherIcons.Settings,
                label = stringResource(R.string.rail_settings),
                isActive = isSettingsOpen,
                onClick = onSettingsClick,
                onLongClick = onSettingsLongClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MetallicRailButton(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    isLarge: Boolean = false,
    isActive: Boolean = false,
    statusDotColor: Color? = null,
    alertRingColor: Color? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val colors = ImprezaThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(ImprezaDimens.railTileRadius)

    val metalBrush = remember(colors.isDay) {
        Brush.verticalGradient(
            0f to colors.metalTop,
            0.52f to colors.metalMid,
            1f to colors.metalBottom,
        )
    }

    val haloModifier = when {
        alertRingColor != null -> Modifier.border(
            width = 2.dp,
            color = alertRingColor,
            shape = shape,
        )
        isActive -> Modifier.border(
            width = 1.5.dp,
            color = colors.accent.copy(alpha = 0.65f),
            shape = shape,
        )
        else -> Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationY = if (isPressed) 1.dp.toPx() else 0f
            }
            .shadow(
                elevation = if (isPressed) 1.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.55f),
                spotColor = Color.Black.copy(alpha = 0.65f),
            )
            .clip(shape)
            .background(metalBrush, shape)
            .then(
                if (isPressed) {
                    Modifier.background(Color.Black.copy(alpha = 0.12f), shape)
                } else {
                    Modifier
                }
            )
            .drawBehind {
                // Resaltado interior superior sutil (1 px) — sin contorno blanco
                drawLine(
                    color = colors.metalHighlight,
                    start = Offset(10.dp.toPx(), 0.75.dp.toPx()),
                    end = Offset(size.width - 10.dp.toPx(), 0.75.dp.toPx()),
                    strokeWidth = 1f,
                )
            }
            .then(haloModifier)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (statusDotColor != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-7).dp, y = 7.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(statusDotColor),
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isLarge) 6.dp else 4.dp),
        ) {
            Image(
                imageVector = icon,
                contentDescription = label,
                colorFilter = ColorFilter.tint(alertRingColor ?: colors.metalIcon),
                modifier = Modifier.size(if (isLarge) 29.dp else 22.dp),
            )
            BasicText(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = ImprezaTypography.railLabel.copy(
                    color = alertRingColor ?: colors.metalIcon,
                    fontSize = if (label.length > 9) {
                        ImprezaTypography.railLabel.fontSize * 0.88f
                    } else {
                        ImprezaTypography.railLabel.fontSize
                    },
                ),
            )
        }
    }
}
