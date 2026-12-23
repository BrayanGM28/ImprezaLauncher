package com.bguerrero.imprezalauncher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bguerrero.imprezalauncher.connectivity.ConnectivitySnapshot
import com.bguerrero.imprezalauncher.data.ZlinkBlockStrategy
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens

@Composable
fun ConnectionsMiniPanel(
    state: ConnectivitySnapshot,
    onDismiss: () -> Unit,
    onToggleWifi: (Boolean) -> Unit,
    onToggleBluetooth: (Boolean) -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenWirelessSettings: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 580.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DialogHeading("Conexiones", onDismiss)
                ConnectivityToggleRow(
                    title = "Wi-Fi (mantén presionado para elegir red)",
                    detail = state.wifiName ?: state.wifiMessage,
                    checked = state.wifiEnabled,
                    enabled = !state.isBusy,
                    onToggle = onToggleWifi,
                    onLongPress = onOpenWifiSettings,
                )
                ConnectivityToggleRow(
                    title = "Bluetooth (mantén presionado para dispositivos)",
                    detail = state.bluetoothDeviceNames.takeIf { it.isNotEmpty() }
                        ?.joinToString(", ")
                        ?: state.bluetoothMessage,
                    checked = state.bluetoothEnabled,
                    enabled = !state.isBusy,
                    onToggle = onToggleBluetooth,
                    onLongPress = onOpenBluetoothSettings,
                )
                if (!state.locationPermissionGranted) {
                    M6ActionButton(
                        text = "Permitir ubicación para mostrar la red Wi-Fi",
                        onClick = onRequestLocationPermission,
                    )
                } else if (state.wifiEnabled && !state.locationEnabled) {
                    M6ActionButton(
                        text = "Activar Ubicación del sistema",
                        onClick = onOpenLocationSettings,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                        M6ActionButton(
                            text = "Redes Wi-Fi",
                            onClick = onOpenWifiSettings,
                        )
                    }
                    androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                        M6ActionButton(
                            text = "Dispositivos Bluetooth",
                            onClick = onOpenBluetoothSettings,
                        )
                    }
                }
                M6ActionButton(
                    text = "Todos los ajustes de red",
                    onClick = onOpenWirelessSettings,
                )
            }
        }
    }
}

@Composable
fun ZlinkProtectionDialog(
    enabled: Boolean,
    strategy: ZlinkBlockStrategy,
    message: String,
    onDismiss: () -> Unit,
    onToggleProtection: () -> Unit,
    onSelectStrategy: (ZlinkBlockStrategy) -> Unit,
    onOpenZlink: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 620.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DialogHeading("Zlink / Android Auto", onDismiss)
                ConnectivityToggleRow(
                    title = "Evitar inicio automático",
                    detail = if (enabled) "Protección activada" else "Desactivado por defecto",
                    checked = enabled,
                    enabled = true,
                    onToggle = { onToggleProtection() },
                )
                BasicText(
                    text = "Estrategia",
                    style = colorStyle(),
                )
                ZlinkBlockStrategy.entries
                    .filter { it != ZlinkBlockStrategy.NONE }
                    .forEach { option ->
                        M6ActionButton(
                            text = "${if (strategy == option) "✓ " else ""}${option.label}",
                            onClick = { onSelectStrategy(option) },
                        )
                    }
                BasicText(
                    text = when (strategy) {
                        ZlinkBlockStrategy.NONE -> "Elige una estrategia para activar la protección."
                        ZlinkBlockStrategy.ZLINK_SETTING ->
                            "Abre Zlink y desactiva el inicio automático en sus ajustes."
                        ZlinkBlockStrategy.DENY_OVERLAY ->
                            "Requiere ADB local autorizado. Al desactivar, el permiso se restaura con «allow»."
                        ZlinkBlockStrategy.FORCE_STOP_ON_BT ->
                            "Al conectar audio Bluetooth A2DP/HFP, se intenta detener solo Zlink. Requiere ADB local."
                    },
                    style = colorStyle(muted = true),
                )
                BasicText(
                    text = message,
                    style = colorStyle(muted = true),
                )
                M6ActionButton(
                    text = "Abrir Zlink manualmente",
                    onClick = onOpenZlink,
                )
                BasicText(
                    text = "No se deshabilita el paquete de Zlink.",
                    style = colorStyle(muted = true),
                )
            }
        }
    }
}

@Composable
private fun DialogHeading(
    title: String,
    onDismiss: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = title,
            style = androidx.compose.ui.text.TextStyle(
                color = colors.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Spacer(Modifier.weight(1f))
        BasicText(
            text = "Cerrar",
            style = androidx.compose.ui.text.TextStyle(color = colors.accent, fontSize = 14.sp),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConnectivityToggleRow(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    val colors = ImprezaThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .combinedClickable(
                enabled = enabled,
                onClick = { onToggle(!checked) },
                onLongClick = onLongPress,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = title,
                style = androidx.compose.ui.text.TextStyle(
                    color = colors.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Spacer(Modifier.height(3.dp))
            BasicText(
                text = detail,
                style = androidx.compose.ui.text.TextStyle(
                    color = colors.textMuted,
                    fontSize = 12.sp,
                ),
            )
        }
        Spacer(Modifier.width(14.dp))
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(width = 44.dp, height = 26.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(if (checked) colors.accent else colors.gaugeTrack),
            contentAlignment = Alignment.CenterStart,
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .then(
                        if (checked) Modifier.align(Alignment.CenterEnd)
                        else Modifier.align(Alignment.CenterStart),
                    ),
            )
        }
    }
}

@Composable
private fun M6ActionButton(
    text: String,
    onClick: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    BasicText(
        text = text,
        style = androidx.compose.ui.text.TextStyle(
            color = colors.text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, colors.glassBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
    )
}

@Composable
private fun colorStyle(muted: Boolean = false): androidx.compose.ui.text.TextStyle {
    val colors = ImprezaThemeTokens.colors
    return androidx.compose.ui.text.TextStyle(
        color = if (muted) colors.textMuted else colors.textSoft,
        fontSize = if (muted) 12.sp else 14.sp,
    )
}
