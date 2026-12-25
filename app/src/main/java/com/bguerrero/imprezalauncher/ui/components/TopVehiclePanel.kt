package com.bguerrero.imprezalauncher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bguerrero.imprezalauncher.R
import com.bguerrero.imprezalauncher.core.AlertSeverity
import com.bguerrero.imprezalauncher.core.CarAlertState
import com.bguerrero.imprezalauncher.core.GaugeMetricState
import com.bguerrero.imprezalauncher.core.ShortcutItem
import com.bguerrero.imprezalauncher.maintenance.MaintenanceAlertChip
import com.bguerrero.imprezalauncher.ui.icons.LauncherIcons
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Panel superior derecho del modo Base (§7.2 y §7.3).
 * Deslizamiento horizontal entre página 1 (Vehículo + 4 diales) y página 2 (6 accesos + Ajustes).
 */
@Composable
fun TopVehiclePanel(
    pagerState: PagerState,
    driverName: String,
    clockMinuteTick: Long = 0L,
    isObdConnected: Boolean,
    gauges: List<GaugeMetricState>,
    activeAlert: CarAlertState?,
    showPicoYPlacaChip: Boolean,
    maintenanceAlerts: List<MaintenanceAlertChip> = emptyList(),
    shortcuts: List<ShortcutItem>,
    onDismissAlert: () -> Unit,
    onGaugeClick: (GaugeMetricState) -> Unit,
    onGaugeLongClick: (GaugeMetricState) -> Unit,
    onShortcutClick: (ShortcutItem) -> Unit,
    onShortcutLongClick: (ShortcutItem) -> Unit,
    onOpenLauncherSettings: () -> Unit,
    onMaximizeMapsClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors

    GlassPanel(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // Encabezado común (saludo + fecha + estado OBD + chips de pico y placa / mantenimiento)
            PanelHeader(
                driverName = driverName,
                clockMinuteTick = clockMinuteTick,
                isObdConnected = isObdConnected,
                showPicoYPlacaChip = showPicoYPlacaChip,
                maintenanceAlerts = maintenanceAlerts,
                onMaximizeMapsClick = onMaximizeMapsClick,
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { page ->
                if (page == 0) {
                    VehiclePage(
                        isObdConnected = isObdConnected,
                        gauges = gauges,
                        activeAlert = activeAlert,
                        onDismissAlert = onDismissAlert,
                        onGaugeClick = onGaugeClick,
                        onGaugeLongClick = onGaugeLongClick,
                    )
                } else {
                    ShortcutsPage(
                        shortcuts = shortcuts,
                        onShortcutClick = onShortcutClick,
                        onShortcutLongClick = onShortcutLongClick,
                        onOpenLauncherSettings = onOpenLauncherSettings,
                    )
                }
            }

            // Indicadores de página: píldora activa 32 px (16 dp), punto inactivo 10 px (5 dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(2) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(5.dp)
                            .width(if (selected) 16.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) colors.accent else colors.textMuted.copy(alpha = 0.45f)
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelHeader(
    driverName: String,
    clockMinuteTick: Long,
    isObdConnected: Boolean,
    showPicoYPlacaChip: Boolean,
    maintenanceAlerts: List<MaintenanceAlertChip>,
    onMaximizeMapsClick: (() -> Unit)? = null,
) {
    val colors = ImprezaThemeTokens.colors
    val locale = remember { Locale("es", "CO") }
    val greetingText = remember(driverName, clockMinuteTick) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Buenos días, $driverName"
            in 12..18 -> "Buenas tardes, $driverName"
            else -> "Buenas noches, $driverName"
        }
    }
    val dateText = remember(clockMinuteTick) {
        val raw = SimpleDateFormat("EEEE d MMM", locale).format(Date()).replace(".", "")
        raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = greetingText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = ImprezaTypography.greeting.copy(color = colors.text),
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            BasicText(
                text = dateText,
                maxLines = 1,
                style = ImprezaTypography.date.copy(color = colors.textSoft),
            )
            if (onMaximizeMapsClick != null) {
                Spacer(modifier = Modifier.width(8.dp))
                val maxShape = RoundedCornerShape(999.dp)
                Row(
                    modifier = Modifier
                        .clip(maxShape)
                        .background(colors.accent.copy(alpha = 0.16f), maxShape)
                        .border(0.75.dp, colors.accent.copy(alpha = 0.55f), maxShape)
                        .clickable(onClick = onMaximizeMapsClick)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Image(
                        imageVector = LauncherIcons.Expand,
                        contentDescription = "Maximizar Maps",
                        colorFilter = ColorFilter.tint(colors.accent),
                        modifier = Modifier.size(12.dp),
                    )
                    BasicText(
                        text = "Maps",
                        style = ImprezaTypography.gaugeUnit.copy(
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isObdConnected) colors.ok else colors.textMuted),
                )
                Spacer(modifier = Modifier.width(5.dp))
                BasicText(
                    text = stringResource(
                        if (isObdConnected) R.string.obd_connected else R.string.obd_disconnected
                    ),
                    style = ImprezaTypography.gaugeLabel.copy(
                        color = if (isObdConnected) colors.textSoft else colors.textMuted,
                    ),
                )
            }

            if (showPicoYPlacaChip) {
                val chipShape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(colors.warn.copy(alpha = 0.16f), chipShape)
                        .border(0.75.dp, colors.warn.copy(alpha = 0.7f), chipShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    BasicText(
                        text = stringResource(R.string.chip_pico_y_placa),
                        style = androidx.compose.ui.text.TextStyle(
                            color = colors.warn,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }

            for (alertChip in maintenanceAlerts.take(2)) {
                val chipColor = if (alertChip.severity == AlertSeverity.CRITICAL) colors.crit else colors.warn
                val chipShape = RoundedCornerShape(999.dp)
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(chipColor.copy(alpha = 0.16f), chipShape)
                        .border(0.75.dp, chipColor.copy(alpha = 0.7f), chipShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    BasicText(
                        text = alertChip.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = androidx.compose.ui.text.TextStyle(
                            color = chipColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun VehiclePage(
    isObdConnected: Boolean,
    gauges: List<GaugeMetricState>,
    activeAlert: CarAlertState?,
    onDismissAlert: () -> Unit,
    onGaugeClick: (GaugeMetricState) -> Unit,
    onGaugeLongClick: (GaugeMetricState) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Carro con espacio flexible
        CarStatusView(
            isObdConnected = isObdConnected,
            activeAlert = activeAlert,
            onDismissAlert = onDismissAlert,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        // Fila de 4 diales de 270°
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (metric in gauges.take(4)) {
                GaugeDial(
                    metric = metric,
                    dimmed = !isObdConnected,
                    onClick = { onGaugeClick(metric) },
                    onLongClick = { onGaugeLongClick(metric) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ShortcutsPage(
    shortcuts: List<ShortcutItem>,
    onShortcutClick: (ShortcutItem) -> Unit,
    onShortcutLongClick: (ShortcutItem) -> Unit,
    onOpenLauncherSettings: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val firstRow = shortcuts.take(3)
    val secondRow = shortcuts.drop(3).take(3)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Cuadrícula 3 × 2 de accesos directos
        Column(
            modifier = Modifier
                .weight(3f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (item in firstRow) {
                    ShortcutTile(
                        item = item,
                        onClick = { onShortcutClick(item) },
                        onLongClick = { onShortcutLongClick(item) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (item in secondRow) {
                    ShortcutTile(
                        item = item,
                        onClick = { onShortcutClick(item) },
                        onLongClick = { onShortcutLongClick(item) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }

        // Mosaico alto de dos filas: "Ajustes del launcher" (§7.3)
        val settingsShape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .weight(1.12f)
                .fillMaxHeight()
                .clip(settingsShape)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xFF1F4582),
                        1f to Color(0xFF0E2244),
                    ),
                    settingsShape,
                )
                .border(1.dp, colors.accent.copy(alpha = 0.45f), settingsShape)
                .clickable(onClick = onOpenLauncherSettings)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        imageVector = LauncherIcons.Tune,
                        contentDescription = stringResource(R.string.shortcut_launcher_settings),
                        colorFilter = ColorFilter.tint(colors.text),
                        modifier = Modifier.size(24.dp),
                    )
                }
                BasicText(
                    text = stringResource(R.string.shortcut_launcher_settings),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = ImprezaTypography.gaugeLabel.copy(
                        color = colors.text,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        lineHeight = 14.sp,
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutTile(
    item: ShortcutItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f), shape)
            .border(0.75.dp, colors.glassBorder, shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (item.icon != null) Color.White.copy(alpha = 0.08f)
                        else Color(item.badgeColorHex).copy(alpha = 0.88f),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (item.icon != null) {
                    Image(
                        bitmap = item.icon,
                        contentDescription = item.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(34.dp),
                    )
                } else {
                    BasicText(
                        text = item.glyph,
                        style = androidx.compose.ui.text.TextStyle(
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
            BasicText(
                text = item.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = ImprezaTypography.gaugeLabel.copy(color = colors.textSoft),
            )
        }
    }
}
