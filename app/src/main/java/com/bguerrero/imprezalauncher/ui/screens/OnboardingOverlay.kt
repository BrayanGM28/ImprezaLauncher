package com.bguerrero.imprezalauncher.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bguerrero.imprezalauncher.data.DayNightMode
import com.bguerrero.imprezalauncher.data.LauncherSettings
import com.bguerrero.imprezalauncher.data.ObdLinkMode
import com.bguerrero.imprezalauncher.ui.components.GlassPanel
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography

/**
 * Asistente de primer arranque omitible (§8).
 * Cada paso puede saltarse y configurarse después en Ajustes del launcher.
 */
@Composable
fun OnboardingOverlay(
    settings: LauncherSettings,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onFinish: () -> Unit,
    availableBackupName: String? = null,
    onRestoreBackup: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 4

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xC8020816)),
        contentAlignment = Alignment.Center,
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .padding(16.dp),
            cornerRadius = 18.dp,
            showBorder = true,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = "Configuración inicial · Paso ${step + 1} de $totalSteps",
                        style = ImprezaTypography.gaugeLabel.copy(color = colors.accent),
                    )
                    BasicText(
                        text = "Omitir todo",
                        style = ImprezaTypography.gaugeLabel.copy(
                            color = colors.textMuted,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onFinish)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                when (step) {
                    0 -> {
                        BasicText(
                            text = "Bienvenido a ImprezaLauncher",
                            style = ImprezaTypography.greeting.copy(color = colors.text, fontSize = 22.sp),
                        )
                        if (!availableBackupName.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.ok.copy(alpha = 0.14f))
                                    .border(1.dp, colors.ok.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                    .clickable(onClick = onRestoreBackup)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                BasicText(
                                    text = "Respaldo encontrado ($availableBackupName) — Toca aquí para restaurar tus ajustes y registros",
                                    style = ImprezaTypography.gaugeLabel.copy(
                                        color = colors.ok,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accent.copy(alpha = 0.12f))
                                    .border(0.75.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .clickable(onClick = onRestoreBackup)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                BasicText(
                                    text = "¿Ya usabas ImprezaLauncher? Toca para buscar y restaurar respaldo en Descargas",
                                    style = ImprezaTypography.gaugeLabel.copy(
                                        color = colors.accent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                            }
                        }
                        BasicText(
                            text = "¿Cómo quieres que te salude en el panel?",
                            style = ImprezaTypography.trackArtist.copy(color = colors.textSoft),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x66040B18))
                                .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicTextField(
                                value = settings.driverName,
                                onValueChange = { name -> onUpdateSettings { it.copy(driverName = name) } },
                                singleLine = true,
                                cursorBrush = SolidColor(colors.accent),
                                textStyle = ImprezaTypography.settingsItem.copy(color = colors.text),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    1 -> {
                        BasicText(
                            text = "Modo día / noche",
                            style = ImprezaTypography.greeting.copy(color = colors.text, fontSize = 22.sp),
                        )
                        BasicText(
                            text = "Tanto día como noche usan tonos azules oscuros pensados para pantalla de carro.",
                            style = ImprezaTypography.trackArtist.copy(color = colors.textSoft),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (mode in DayNightMode.entries) {
                                val selected = settings.dayNightMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 58.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) colors.accent.copy(alpha = 0.25f)
                                            else Color.White.copy(alpha = 0.06f),
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 0.75.dp,
                                            color = if (selected) colors.accent else colors.glassBorder,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable { onUpdateSettings { it.copy(dayNightMode = mode) } }
                                        .padding(10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(
                                        text = mode.label,
                                        style = ImprezaTypography.gaugeLabel.copy(
                                            color = if (selected) colors.accent else colors.text,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        BasicText(
                            text = "Adaptador OBD2",
                            style = ImprezaTypography.greeting.copy(color = colors.text, fontSize = 22.sp),
                        )
                        BasicText(
                            text = "Puedes empezar en modo demo y emparejar tu ELM327 cuando quieras.",
                            style = ImprezaTypography.trackArtist.copy(color = colors.textSoft),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OnboardingChoiceButton(
                                label = "Usar modo demo",
                                selected = settings.obdDemoMode,
                                onClick = { onUpdateSettings { it.copy(obdDemoMode = true) } },
                                modifier = Modifier.weight(1f),
                            )
                            OnboardingChoiceButton(
                                label = "ELM327 Clásico",
                                selected = !settings.obdDemoMode && settings.obdLinkMode == ObdLinkMode.CLASSIC,
                                onClick = {
                                    onUpdateSettings { it.copy(obdDemoMode = false, obdLinkMode = ObdLinkMode.CLASSIC) }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            OnboardingChoiceButton(
                                label = "ELM327 BLE",
                                selected = !settings.obdDemoMode && settings.obdLinkMode == ObdLinkMode.BLE,
                                onClick = {
                                    onUpdateSettings { it.copy(obdDemoMode = false, obdLinkMode = ObdLinkMode.BLE) }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    else -> {
                        BasicText(
                            text = "Permisos recomendados (opcional)",
                            style = ImprezaTypography.greeting.copy(color = colors.text, fontSize = 22.sp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OnboardingChoiceButton(
                                label = "Acceso notificaciones",
                                selected = false,
                                onClick = { launchSafe(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                                modifier = Modifier.weight(1f),
                            )
                            OnboardingChoiceButton(
                                label = "Launcher predeterminado",
                                selected = false,
                                onClick = { launchSafe(context, Intent(Settings.ACTION_HOME_SETTINGS)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        BasicText(
                            text = "También podrás ajustar ubicación, batería y ADB local desde Ajustes → Diagnóstico.",
                            style = ImprezaTypography.gaugeLabel.copy(color = colors.textMuted),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (step > 0) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { step -= 1 }
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = "Atrás",
                                style = ImprezaTypography.settingsItem.copy(color = colors.textSoft, fontSize = 14.sp),
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.accent)
                            .clickable {
                                if (step < totalSteps - 1) step += 1 else onFinish()
                            }
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = if (step < totalSteps - 1) "Siguiente" else "Comenzar",
                            style = ImprezaTypography.settingsItem.copy(
                                color = Color(0xFF041024),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(
                if (selected) colors.accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f),
                shape,
            )
            .border(
                width = if (selected) 1.5.dp else 0.75.dp,
                color = if (selected) colors.accent else colors.glassBorder,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = ImprezaTypography.gaugeLabel.copy(
                color = if (selected) colors.accent else colors.text,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}

private fun launchSafe(context: Context, intent: Intent) {
    try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}
