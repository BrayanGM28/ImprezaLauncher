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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bguerrero.imprezalauncher.apps.InstalledAppInfo
import com.bguerrero.imprezalauncher.ui.icons.LauncherIcons
import com.bguerrero.imprezalauncher.ui.theme.ImprezaDimens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography

/**
 * Cajón de aplicaciones dentro del área de contenido (columna izquierda siempre visible, §7.5).
 * - Orden alfabético, buscador instantáneo, íconos grandes y menú por toque largo.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerOverlay(
    apps: List<InstalledAppInfo>,
    hiddenPackages: Set<String>,
    fullscreenPackages: Set<String>,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onAddToShortcutSlot: (slotIndex: Int, packageName: String) -> Unit,
    onToggleFullscreenPolicy: (packageName: String) -> Unit,
    onOpenAppInfo: (packageName: String) -> Unit,
    onHideApp: (packageName: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    var query by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val visibleApps = remember(apps, hiddenPackages, query) {
        val q = query.trim().lowercase()
        apps.filter { app ->
            app.packageName !in hiddenPackages &&
                (q.isEmpty() || app.label.lowercase().contains(q))
        }
    }

    GlassPanel(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgTop.copy(alpha = 0.88f), RoundedCornerShape(ImprezaDimens.glassRadius)),
        cornerRadius = ImprezaDimens.glassRadius,
        showBorder = true,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Barra superior: volver + buscador + contador
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            imageVector = LauncherIcons.Back,
                            contentDescription = "Cerrar",
                            colorFilter = ColorFilter.tint(colors.text),
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x66040B18))
                            .border(0.75.dp, colors.glassBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (query.isEmpty()) {
                            BasicText(
                                text = "Buscar aplicación… (${visibleApps.size})",
                                style = ImprezaTypography.trackArtist.copy(
                                    color = colors.textMuted.copy(alpha = 0.7f),
                                ),
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            cursorBrush = SolidColor(colors.accent),
                            textStyle = ImprezaTypography.trackArtist.copy(color = colors.text),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { query = "" }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = "Limpiar",
                                style = ImprezaTypography.gaugeLabel.copy(color = colors.textSoft),
                            )
                        }
                    }
                }

                // Cuadrícula de íconos grandes
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 132.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(visibleApps, key = { it.packageName }) { app ->
                        val isFullscreen = app.packageName in fullscreenPackages
                        val shape = RoundedCornerShape(16.dp)
                        Column(
                            modifier = Modifier
                                .clip(shape)
                                .background(Color.White.copy(alpha = 0.05f), shape)
                                .border(0.75.dp, colors.glassBorder, shape)
                                .combinedClickable(
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { actionTarget = app },
                                )
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(74.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.06f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (app.icon != null) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(66.dp),
                                    )
                                } else {
                                    BasicText(
                                        text = app.label.take(1).uppercase(),
                                        style = ImprezaTypography.greeting.copy(color = colors.accent),
                                    )
                                }
                            }

                            BasicText(
                                text = app.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = ImprezaTypography.gaugeLabel.copy(
                                    color = colors.text,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                ),
                            )

                            if (isFullscreen) {
                                BasicText(
                                    text = "Pantalla completa",
                                    maxLines = 1,
                                    style = ImprezaTypography.gaugeUnit.copy(
                                        fontSize = 9.sp,
                                        color = colors.accent,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Menú de opciones por toque largo
            val target = actionTarget
            if (target != null) {
                val isFullscreen = target.packageName in fullscreenPackages
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xC0020612))
                        .clickable { actionTarget = null },
                    contentAlignment = Alignment.Center,
                ) {
                    GlassPanel(
                        modifier = Modifier.width(420.dp),
                        cornerRadius = 18.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BasicText(
                                text = target.label,
                                style = ImprezaTypography.greeting.copy(color = colors.text),
                            )
                            BasicText(
                                text = "Añadir a accesos directos (Página 2):",
                                style = ImprezaTypography.gaugeLabel.copy(color = colors.textMuted),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (slot in 0 until 6) {
                                    val sShape = RoundedCornerShape(10.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(sShape)
                                            .background(colors.accent.copy(alpha = 0.18f), sShape)
                                            .border(0.75.dp, colors.accent.copy(alpha = 0.6f), sShape)
                                            .clickable {
                                                onAddToShortcutSlot(slot, target.packageName)
                                                actionTarget = null
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        BasicText(
                                            text = "#${slot + 1}",
                                            style = ImprezaTypography.gaugeLabel.copy(
                                                color = colors.accent,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            DrawerActionRow(
                                label = if (isFullscreen) {
                                    "Política: Pantalla completa (cambiar a Ventana)"
                                } else {
                                    "Política: Ventana principal (cambiar a Pantalla completa)"
                                },
                                onClick = {
                                    onToggleFullscreenPolicy(target.packageName)
                                    actionTarget = null
                                },
                            )
                            DrawerActionRow(
                                label = "Información de la app",
                                onClick = {
                                    onOpenAppInfo(target.packageName)
                                    actionTarget = null
                                },
                            )
                            DrawerActionRow(
                                label = "Ocultar del cajón",
                                onClick = {
                                    onHideApp(target.packageName)
                                    actionTarget = null
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerActionRow(
    label: String,
    onClick: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f), shape)
            .border(0.75.dp, colors.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(
            text = label,
            style = ImprezaTypography.settingsItem.copy(fontSize = 13.sp, color = colors.text),
        )
    }
}

/**
 * Selector rápido de app para reemplazar uno de los 6 accesos directos (§7.3 y M8).
 */
@Composable
fun ShortcutPickerOverlay(
    slotIndex: Int,
    apps: List<InstalledAppInfo>,
    onSelectPackage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBA020612))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .heightIn(max = 460.dp)
                .padding(16.dp),
            cornerRadius = 18.dp,
            showBorder = true,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = "Elegir app para acceso #${slotIndex + 1}",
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

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x66040B18))
                        .border(0.75.dp, colors.glassBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        BasicText(
                            text = "Filtrar apps…",
                            style = ImprezaTypography.gaugeLabel.copy(color = colors.textMuted.copy(alpha = 0.7f)),
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        cursorBrush = SolidColor(colors.accent),
                        textStyle = ImprezaTypography.trackArtist.copy(color = colors.text),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 110.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val shape = RoundedCornerShape(12.dp)
                        Column(
                            modifier = Modifier
                                .clip(shape)
                                .background(Color.White.copy(alpha = 0.06f), shape)
                                .border(0.75.dp, colors.glassBorder, shape)
                                .clickable { onSelectPackage(app.packageName) }
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (app.icon != null) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = app.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(38.dp),
                                )
                            }
                            BasicText(
                                text = app.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = ImprezaTypography.gaugeLabel.copy(color = colors.text),
                            )
                        }
                    }
                }
            }
        }
    }
}
