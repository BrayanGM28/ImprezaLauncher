package com.bguerrero.imprezalauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bguerrero.imprezalauncher.ui.theme.ImprezaDimens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens

/**
 * Panel translúcido con estética de vidrio (§6).
 * - Los paneles derechos y el mapa llevan borde blanco al 10 % (1 px / ~0.5–1 dp).
 * - La columna izquierda no lleva borde.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = ImprezaDimens.glassRadius,
    showBorder: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    val shape = RoundedCornerShape(cornerRadius)
    val base = modifier
        .clip(shape)
        .background(colors.glassFill, shape)
    val styled = if (showBorder) {
        base.border(width = 0.75.dp, color = colors.glassBorder, shape = shape)
    } else {
        base
    }
    Box(modifier = styled, content = content)
}
