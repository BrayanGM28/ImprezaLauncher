package com.bguerrero.imprezalauncher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bguerrero.imprezalauncher.R
import com.bguerrero.imprezalauncher.core.MediaSourceId
import com.bguerrero.imprezalauncher.core.MediaUiState
import com.bguerrero.imprezalauncher.ui.icons.LauncherIcons
import com.bguerrero.imprezalauncher.ui.theme.ImprezaDimens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaThemeTokens
import com.bguerrero.imprezalauncher.ui.theme.ImprezaTypography

/**
 * Panel inferior derecho del reproductor multimedia (§7.4 y §12).
 * Sin nombre de app ni barra de fuentes: solo botón Fuente (arriba izq.)
 * y botón Expandir (arriba der.). Doble toque en la carátula también expande.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaPlayerPanel(
    media: MediaUiState,
    onSelectSource: (MediaSourceId) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Int) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onExpand: () -> Unit,
    onExpandLongClick: () -> Unit = onExpand,
    onOpenSourceApp: () -> Unit = {},
    onGrantNotificationAccess: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = ImprezaThemeTokens.colors
    var showSourcePicker by remember { mutableStateOf(false) }

    GlassPanel(modifier = modifier) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Zona superior: carátula grande a la izq., info al centro y Expandir + Fuente apilados a la der.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val artShape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(1f)
                            .clip(artShape)
                            .background(
                                Brush.linearGradient(
                                    0f to Color(0xFF1D407C),
                                    0.5f to Color(0xFF0E2347),
                                    1f to Color(0xFF081224),
                                ),
                                artShape,
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.14f), artShape)
                            .combinedClickable(
                                onClick = {},
                                onDoubleClick = onExpand,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        val artwork = media.artwork
                        if (artwork != null) {
                            Image(
                                bitmap = artwork,
                                contentDescription = media.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Image(
                                imageVector = if (media.source == MediaSourceId.RADIO_FM) {
                                    LauncherIcons.Radio
                                } else {
                                    LauncherIcons.MusicNote
                                },
                                contentDescription = media.title,
                                colorFilter = ColorFilter.tint(colors.accent.copy(alpha = 0.9f)),
                                modifier = Modifier.size(46.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        BasicText(
                            text = if (media.hasActiveSession) media.title else stringResource(R.string.media_empty_title),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = ImprezaTypography.trackTitle.copy(color = colors.text),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        BasicText(
                            text = if (media.hasActiveSession) media.artist else stringResource(R.string.media_empty_subtitle),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = ImprezaTypography.trackArtist.copy(color = colors.textMuted),
                        )

                        if (!media.hasActiveSession) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val ctaLabel = if (!media.hasNotificationAccess) {
                                stringResource(R.string.media_grant_notification_access)
                            } else {
                                stringResource(R.string.media_open_source, media.source.label)
                            }
                            val ctaShape = RoundedCornerShape(999.dp)
                            Box(
                                modifier = Modifier
                                    .clip(ctaShape)
                                    .background(colors.accent.copy(alpha = 0.2f), ctaShape)
                                    .border(0.75.dp, colors.accent.copy(alpha = 0.7f), ctaShape)
                                    .clickable {
                                        if (!media.hasNotificationAccess) {
                                            onGrantNotificationAccess()
                                        } else {
                                            onOpenSourceApp()
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                BasicText(
                                    text = ctaLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = ImprezaTypography.gaugeLabel.copy(
                                        fontSize = 11.sp,
                                        color = colors.accent,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                            }
                        }
                    }

                    // Columna derecha: Expandir arriba y Fuente justo debajo (según referencia de Brayan)
                    Column(
                        modifier = Modifier.fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
                        horizontalAlignment = Alignment.End,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 50.dp, height = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .combinedClickable(
                                    onClick = onExpand,
                                    onLongClick = onExpandLongClick,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                imageVector = LauncherIcons.Expand,
                                contentDescription = stringResource(R.string.media_expand_button),
                                colorFilter = ColorFilter.tint(colors.textSoft),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(width = 50.dp, height = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { showSourcePicker = !showSourcePicker },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                imageVector = LauncherIcons.MusicSource,
                                contentDescription = stringResource(R.string.media_source_button),
                                colorFilter = ColorFilter.tint(colors.textSoft),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Barra de progreso grande
                val progress = if (media.durationSec > 0) {
                    (media.positionSec.toFloat() / media.durationSec.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                MediaSeekBar(
                    progress = progress,
                    canSeek = media.hasActiveSession && media.canSeek && media.durationSec > 0,
                    onSeekFraction = { frac ->
                        if (media.durationSec > 0) {
                            onSeek((frac * media.durationSec).toInt())
                        }
                    },
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (media.hasActiveSession && media.canSeek && media.durationSec > 0) {
                        BasicText(
                            text = formatTime(media.positionSec),
                            style = ImprezaTypography.mediaTime.copy(color = colors.textMuted),
                        )
                        BasicText(
                            text = formatTime(media.durationSec),
                            style = ImprezaTypography.mediaTime.copy(color = colors.textMuted),
                        )
                    } else if (media.hasActiveSession && media.source == MediaSourceId.RADIO_FM) {
                        BasicText(
                            text = stringResource(R.string.media_live),
                            style = ImprezaTypography.mediaTime.copy(color = colors.accent),
                        )
                        Spacer(modifier = Modifier.width(1.dp))
                    } else {
                        Spacer(modifier = Modifier.height(13.dp))
                    }
                }

                // Controles grandes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmallMediaIconButton(
                        icon = LauncherIcons.Shuffle,
                        contentDescription = stringResource(R.string.media_shuffle),
                        tint = when {
                            !media.hasShuffleAction -> colors.textMuted.copy(alpha = 0.25f)
                            media.shuffleOn -> colors.accent
                            else -> colors.textMuted
                        },
                        enabled = media.hasShuffleAction,
                        onClick = onToggleShuffle,
                    )
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable(enabled = media.hasActiveSession, onClick = onPrevious),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            imageVector = LauncherIcons.SkipPrev,
                            contentDescription = stringResource(R.string.media_prev),
                            colorFilter = ColorFilter.tint(
                                if (media.hasActiveSession) colors.text else colors.textMuted.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(ImprezaDimens.playerPlayButton)
                            .clip(CircleShape)
                            .background(colors.accent)
                            .clickable(onClick = onPlayPause),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            imageVector = if (media.isPlaying) LauncherIcons.Pause else LauncherIcons.Play,
                            contentDescription = stringResource(
                                if (media.isPlaying) R.string.media_pause else R.string.media_play
                            ),
                            colorFilter = ColorFilter.tint(Color(0xFF041024)),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .clickable(enabled = media.hasActiveSession, onClick = onNext),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            imageVector = LauncherIcons.SkipNext,
                            contentDescription = stringResource(R.string.media_next),
                            colorFilter = ColorFilter.tint(
                                if (media.hasActiveSession) colors.text else colors.textMuted.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    SmallMediaIconButton(
                        icon = LauncherIcons.Repeat,
                        contentDescription = stringResource(R.string.media_repeat),
                        tint = when {
                            !media.hasRepeatAction -> colors.textMuted.copy(alpha = 0.25f)
                            media.repeatOn -> colors.accent
                            else -> colors.textMuted
                        },
                        enabled = media.hasRepeatAction,
                        onClick = onToggleRepeat,
                    )
                }
            }

            // Hoja inline de selección de fuente
            if (showSourcePicker) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xEC061022))
                        .clickable { showSourcePicker = false }
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BasicText(
                            text = stringResource(R.string.media_source_title),
                            style = ImprezaTypography.date.copy(color = colors.textSoft),
                        )
                        val rows = MediaSourceId.entries.chunked(3)
                        for (row in rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (src in row) {
                                    val selected = src == media.source
                                    val chipShape = RoundedCornerShape(12.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .clip(chipShape)
                                            .background(
                                                if (selected) colors.accent.copy(alpha = 0.25f)
                                                else Color.White.copy(alpha = 0.08f),
                                                chipShape,
                                            )
                                            .border(
                                                width = if (selected) 1.5.dp else 0.75.dp,
                                                color = if (selected) colors.accent else colors.glassBorder,
                                                shape = chipShape,
                                            )
                                            .clickable {
                                                onSelectSource(src)
                                                showSourcePicker = false
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        BasicText(
                                            text = src.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = ImprezaTypography.railLabel.copy(
                                                color = if (selected) colors.accent else colors.text,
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
private fun SmallMediaIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = icon,
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun MediaSeekBar(
    progress: Float,
    canSeek: Boolean,
    onSeekFraction: (Float) -> Unit,
) {
    val colors = ImprezaThemeTokens.colors
    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragFraction by remember { mutableFloatStateOf(-1f) }
    val shown = if (dragFraction >= 0f) dragFraction else progress.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(canSeek, widthPx) {
                if (!canSeek) return@pointerInput
                detectTapGestures { offset ->
                    onSeekFraction((offset.x / widthPx).coerceIn(0f, 1f))
                }
            }
            .pointerInput(canSeek, widthPx) {
                if (!canSeek) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        if (dragFraction >= 0f) {
                            onSeekFraction(dragFraction)
                        }
                        dragFraction = -1f
                    },
                    onDragCancel = {
                        dragFraction = -1f
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
            val trackH = ImprezaDimens.playerSeekTrack.toPx()
            val trackY = (size.height - trackH) / 2f
            val corner = CornerRadius(trackH / 2f, trackH / 2f)
            val thumbR = ImprezaDimens.playerSeekThumb.toPx() / 2f

            drawRoundRect(
                color = colors.gaugeTrack,
                topLeft = Offset(0f, trackY),
                size = Size(size.width, trackH),
                cornerRadius = corner,
            )

            if (canSeek) {
                val activeW = (size.width * shown).coerceIn(0f, size.width)
                drawRoundRect(
                    color = colors.accent,
                    topLeft = Offset(0f, trackY),
                    size = Size(activeW, trackH),
                    cornerRadius = corner,
                )
                drawCircle(
                    color = Color.White,
                    radius = thumbR,
                    center = Offset(
                        activeW.coerceIn(thumbR, (size.width - thumbR).coerceAtLeast(thumbR)),
                        size.height / 2f,
                    ),
                )
            }
        }
    }
}

private fun formatTime(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    val mins = s / 60
    val rem = s % 60
    return "$mins:${rem.toString().padStart(2, '0')}"
}
