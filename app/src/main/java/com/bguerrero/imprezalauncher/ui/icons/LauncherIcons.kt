package com.bguerrero.imprezalauncher.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Íconos vectoriales propios de ImprezaLauncher (§6).
 * Evita dependencias externas de paquetes de íconos.
 */
object LauncherIcons {

    private fun vector(
        name: String,
        sizeDp: Float = 24f,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = sizeDp.dp,
        defaultHeight = sizeDp.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = 1.9f,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    private fun ImageVector.Builder.fillPath(
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = SolidColor(Color.White),
            pathBuilder = block,
        )
    }

    val Home: ImageVector by lazy {
        vector("Home") {
            strokePath {
                moveTo(3.5f, 10.5f)
                lineTo(12f, 3.5f)
                lineTo(20.5f, 10.5f)
            }
            strokePath {
                moveTo(5.5f, 9.8f)
                lineTo(5.5f, 19.5f)
                arcToRelative(1f, 1f, 0f, false, false, 1f, 1f)
                lineTo(17.5f, 20.5f)
                arcToRelative(1f, 1f, 0f, false, false, 1f, -1f)
                lineTo(18.5f, 9.8f)
            }
            strokePath {
                moveTo(9.8f, 20.5f)
                lineTo(9.8f, 14.2f)
                lineTo(14.2f, 14.2f)
                lineTo(14.2f, 20.5f)
            }
        }
    }

    /** Rejilla 2 columnas representando cambio de modo. */
    val ModeGrid: ImageVector by lazy {
        vector("ModeGrid") {
            strokePath(1.8f) {
                moveTo(4f, 4.5f)
                lineTo(12.2f, 4.5f)
                lineTo(12.2f, 19.5f)
                lineTo(4f, 19.5f)
                close()
            }
            strokePath(1.8f) {
                moveTo(15.2f, 4.5f)
                lineTo(20f, 4.5f)
                lineTo(20f, 11f)
                lineTo(15.2f, 11f)
                close()
            }
            strokePath(1.8f) {
                moveTo(15.2f, 14f)
                lineTo(20f, 14f)
                lineTo(20f, 19.5f)
                lineTo(15.2f, 19.5f)
                close()
            }
        }
    }

    /** Wi-Fi + Bluetooth combinados para el botón Conexiones. */
    val Connections: ImageVector by lazy {
        vector("Connections") {
            // Wi-Fi a la izquierda
            strokePath(1.7f) {
                moveTo(2.5f, 9.5f)
                quadTo(7.5f, 4.5f, 12.5f, 9.5f)
            }
            strokePath(1.7f) {
                moveTo(4.6f, 12.3f)
                quadTo(7.5f, 9.2f, 10.4f, 12.3f)
            }
            fillPath {
                moveTo(7.5f, 15.2f)
                moveToRelative(-1.15f, 0f)
                arcToRelative(1.15f, 1.15f, 0f, true, false, 2.3f, 0f)
                arcToRelative(1.15f, 1.15f, 0f, true, false, -2.3f, 0f)
            }
            // Símbolo Bluetooth a la derecha
            strokePath(1.7f) {
                moveTo(15.2f, 9.5f)
                lineTo(20.6f, 14.5f)
                lineTo(17.7f, 17.5f)
                lineTo(17.7f, 6.5f)
                lineTo(20.6f, 9.5f)
                lineTo(15.2f, 14.5f)
            }
        }
    }

    val Wifi: ImageVector by lazy {
        vector("Wifi") {
            strokePath(1.9f) {
                moveTo(3.2f, 9.2f)
                quadTo(12f, 2.2f, 20.8f, 9.2f)
            }
            strokePath(1.9f) {
                moveTo(6.4f, 12.6f)
                quadTo(12f, 8.2f, 17.6f, 12.6f)
            }
            strokePath(1.9f) {
                moveTo(9.4f, 15.8f)
                quadTo(12f, 13.7f, 14.6f, 15.8f)
            }
            fillPath {
                moveTo(12f, 18.8f)
                moveToRelative(-1.4f, 0f)
                arcToRelative(1.4f, 1.4f, 0f, true, false, 2.8f, 0f)
                arcToRelative(1.4f, 1.4f, 0f, true, false, -2.8f, 0f)
            }
        }
    }

    val Bluetooth: ImageVector by lazy {
        vector("Bluetooth") {
            strokePath(1.9f) {
                moveTo(6.8f, 7.2f)
                lineTo(17.2f, 16.5f)
                lineTo(12f, 20.8f)
                lineTo(12f, 3.2f)
                lineTo(17.2f, 7.5f)
                lineTo(6.8f, 16.8f)
            }
        }
    }

    /** Rejilla 3×3 para el botón principal Apps. */
    val AppsGrid: ImageVector by lazy {
        vector("AppsGrid") {
            val coords = listOf(5.5f, 12f, 18.5f)
            for (y in coords) {
                for (x in coords) {
                    fillPath {
                        moveTo(x - 1.9f, y - 1.9f)
                        lineTo(x + 1.9f, y - 1.9f)
                        lineTo(x + 1.9f, y + 1.9f)
                        lineTo(x - 1.9f, y + 1.9f)
                        close()
                    }
                }
            }
        }
    }

    /** Teléfono con triángulo para Zlink (Android Auto / CarPlay). */
    val Zlink: ImageVector by lazy {
        vector("Zlink") {
            strokePath(1.8f) {
                moveTo(7f, 3.2f)
                lineTo(17f, 3.2f)
                arcToRelative(1.8f, 1.8f, 0f, false, true, 1.8f, 1.8f)
                lineTo(18.8f, 19f)
                arcToRelative(1.8f, 1.8f, 0f, false, true, -1.8f, 1.8f)
                lineTo(7f, 20.8f)
                arcToRelative(1.8f, 1.8f, 0f, false, true, -1.8f, -1.8f)
                lineTo(5.2f, 5f)
                arcToRelative(1.8f, 1.8f, 0f, false, true, 1.8f, -1.8f)
                close()
            }
            strokePath(1.7f) {
                moveTo(12f, 7.6f)
                lineTo(15.6f, 14.4f)
                lineTo(12f, 12.6f)
                lineTo(8.4f, 14.4f)
                close()
            }
            fillPath {
                moveTo(12f, 17.8f)
                moveToRelative(-0.9f, 0f)
                arcToRelative(0.9f, 0.9f, 0f, true, false, 1.8f, 0f)
                arcToRelative(0.9f, 0.9f, 0f, true, false, -1.8f, 0f)
            }
        }
    }

    val Radio: ImageVector by lazy {
        vector("Radio") {
            strokePath(1.8f) {
                moveTo(4f, 9f)
                lineTo(18.5f, 4.5f)
            }
            strokePath(1.8f) {
                moveTo(3.5f, 9f)
                lineTo(20.5f, 9f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, 1.5f)
                lineTo(22f, 18.5f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, 1.5f)
                lineTo(3.5f, 20f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, -1.5f, -1.5f)
                lineTo(2f, 10.5f)
                arcToRelative(1.5f, 1.5f, 0f, false, true, 1.5f, -1.5f)
                close()
            }
            strokePath(1.7f) {
                moveTo(8.2f, 14.5f)
                moveToRelative(-2.3f, 0f)
                arcToRelative(2.3f, 2.3f, 0f, true, false, 4.6f, 0f)
                arcToRelative(2.3f, 2.3f, 0f, true, false, -4.6f, 0f)
            }
            strokePath(1.7f) {
                moveTo(13.5f, 13f)
                lineTo(18.5f, 13f)
                moveTo(13.5f, 16f)
                lineTo(18.5f, 16f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        vector("Settings") {
            strokePath(1.8f) {
                moveTo(12f, 15.2f)
                arcToRelative(3.2f, 3.2f, 0f, true, false, 0f, -6.4f)
                arcToRelative(3.2f, 3.2f, 0f, true, false, 0f, 6.4f)
                close()
            }
            strokePath(1.8f) {
                moveTo(19.4f, 15f)
                lineTo(21f, 13.7f)
                lineTo(21f, 10.3f)
                lineTo(19.4f, 9f)
                lineTo(18.3f, 6.9f)
                lineTo(19.2f, 5f)
                lineTo(16.8f, 3.2f)
                lineTo(15f, 4.2f)
                lineTo(12.9f, 3.5f)
                lineTo(12f, 2f)
                lineTo(9.4f, 2.5f)
                lineTo(9f, 4.2f)
                lineTo(6.9f, 5.2f)
                lineTo(5f, 4.4f)
                lineTo(3.2f, 6.9f)
                lineTo(4.2f, 8.8f)
                lineTo(3.4f, 10.9f)
                lineTo(2f, 12f)
                lineTo(2.7f, 14.9f)
                lineTo(4.6f, 15.2f)
                lineTo(5.8f, 17.3f)
                lineTo(5f, 19.2f)
                lineTo(7.4f, 21f)
                lineTo(9.2f, 19.8f)
                lineTo(11.3f, 20.5f)
                lineTo(12.2f, 22f)
                lineTo(14.9f, 21.4f)
                lineTo(15.2f, 19.5f)
                lineTo(17.2f, 18.4f)
                lineTo(19f, 19.2f)
                lineTo(20.8f, 16.8f)
                close()
            }
        }
    }

    /** Nota musical con chevron hacia abajo (botón Fuente). */
    val MusicSource: ImageVector by lazy {
        vector("MusicSource") {
            strokePath(1.9f) {
                moveTo(9f, 17.2f)
                lineTo(9f, 6.5f)
                lineTo(15.5f, 5f)
                lineTo(15.5f, 10.2f)
            }
            fillPath {
                moveTo(6.8f, 17.2f)
                moveToRelative(-2.3f, 0f)
                arcToRelative(2.3f, 1.9f, 0f, true, false, 4.6f, 0f)
                arcToRelative(2.3f, 1.9f, 0f, true, false, -4.6f, 0f)
            }
            strokePath(1.9f) {
                moveTo(14f, 14.2f)
                lineTo(17f, 17.2f)
                lineTo(20f, 14.2f)
            }
        }
    }

    val Expand: ImageVector by lazy {
        vector("Expand") {
            strokePath(1.9f) {
                moveTo(14.5f, 4.5f)
                lineTo(19.5f, 4.5f)
                lineTo(19.5f, 9.5f)
                moveTo(19.5f, 4.5f)
                lineTo(13.5f, 10.5f)
            }
            strokePath(1.9f) {
                moveTo(9.5f, 19.5f)
                lineTo(4.5f, 19.5f)
                lineTo(4.5f, 14.5f)
                moveTo(4.5f, 19.5f)
                lineTo(10.5f, 13.5f)
            }
        }
    }

    val Play: ImageVector by lazy {
        vector("Play") {
            fillPath {
                moveTo(7.5f, 5f)
                lineTo(19.5f, 12f)
                lineTo(7.5f, 19f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        vector("Pause") {
            fillPath {
                moveTo(6.5f, 5f)
                lineTo(10.5f, 5f)
                lineTo(10.5f, 19f)
                lineTo(6.5f, 19f)
                close()
            }
            fillPath {
                moveTo(13.5f, 5f)
                lineTo(17.5f, 5f)
                lineTo(17.5f, 19f)
                lineTo(13.5f, 19f)
                close()
            }
        }
    }

    val SkipPrev: ImageVector by lazy {
        vector("SkipPrev") {
            fillPath {
                moveTo(5.5f, 5.5f)
                lineTo(8f, 5.5f)
                lineTo(8f, 18.5f)
                lineTo(5.5f, 18.5f)
                close()
            }
            fillPath {
                moveTo(18.5f, 5.5f)
                lineTo(8.8f, 12f)
                lineTo(18.5f, 18.5f)
                close()
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        vector("SkipNext") {
            fillPath {
                moveTo(16f, 5.5f)
                lineTo(18.5f, 5.5f)
                lineTo(18.5f, 18.5f)
                lineTo(16f, 18.5f)
                close()
            }
            fillPath {
                moveTo(5.5f, 5.5f)
                lineTo(15.2f, 12f)
                lineTo(5.5f, 18.5f)
                close()
            }
        }
    }

    val Shuffle: ImageVector by lazy {
        vector("Shuffle") {
            strokePath(1.8f) {
                moveTo(16f, 4f)
                lineTo(20f, 4f)
                lineTo(20f, 8f)
                moveTo(4f, 18f)
                lineTo(20f, 4f)
            }
            strokePath(1.8f) {
                moveTo(16f, 20f)
                lineTo(20f, 20f)
                lineTo(20f, 16f)
                moveTo(13.5f, 13.5f)
                lineTo(20f, 20f)
                moveTo(4f, 6f)
                lineTo(9.5f, 10.5f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        vector("Repeat") {
            strokePath(1.8f) {
                moveTo(17f, 3.5f)
                lineTo(20f, 6.5f)
                lineTo(17f, 9.5f)
                moveTo(4f, 11f)
                lineTo(4f, 8.5f)
                arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
                lineTo(20f, 6.5f)
            }
            strokePath(1.8f) {
                moveTo(7f, 20.5f)
                lineTo(4f, 17.5f)
                lineTo(7f, 14.5f)
                moveTo(20f, 13f)
                lineTo(20f, 15.5f)
                arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
                lineTo(4f, 17.5f)
            }
        }
    }

    val Tune: ImageVector by lazy {
        vector("Tune") {
            strokePath(1.8f) {
                moveTo(4f, 7f)
                lineTo(9f, 7f)
                moveTo(13f, 7f)
                lineTo(20f, 7f)
                moveTo(11f, 5f)
                lineTo(11f, 9f)
            }
            strokePath(1.8f) {
                moveTo(4f, 12f)
                lineTo(14f, 12f)
                moveTo(18f, 12f)
                lineTo(20f, 12f)
                moveTo(16f, 10f)
                lineTo(16f, 14f)
            }
            strokePath(1.8f) {
                moveTo(4f, 17f)
                lineTo(7f, 17f)
                moveTo(11f, 17f)
                lineTo(20f, 17f)
                moveTo(9f, 15f)
                lineTo(9f, 19f)
            }
        }
    }

    val MapPin: ImageVector by lazy {
        vector("MapPin") {
            strokePath(1.8f) {
                moveTo(12f, 21f)
                curveTo(12f, 21f, 18.5f, 14.8f, 18.5f, 10f)
                arcToRelative(6.5f, 6.5f, 0f, true, false, -13f, 0f)
                curveTo(5.5f, 14.8f, 12f, 21f, 12f, 21f)
                close()
            }
            strokePath(1.8f) {
                moveTo(12f, 12.4f)
                arcToRelative(2.4f, 2.4f, 0f, true, false, 0f, -4.8f)
                arcToRelative(2.4f, 2.4f, 0f, true, false, 0f, 4.8f)
                close()
            }
        }
    }

    val Back: ImageVector by lazy {
        vector("Back") {
            strokePath(2f) {
                moveTo(15f, 5f)
                lineTo(8f, 12f)
                lineTo(15f, 19f)
            }
        }
    }

    val MusicNote: ImageVector by lazy {
        vector("MusicNote") {
            strokePath(1.9f) {
                moveTo(10f, 17f)
                lineTo(10f, 5.5f)
                lineTo(18.5f, 3.8f)
                lineTo(18.5f, 14.5f)
            }
            fillPath {
                moveTo(7.7f, 17f)
                moveToRelative(-2.4f, 0f)
                arcToRelative(2.4f, 2f, 0f, true, false, 4.8f, 0f)
                arcToRelative(2.4f, 2f, 0f, true, false, -4.8f, 0f)
            }
            fillPath {
                moveTo(16.2f, 14.5f)
                moveToRelative(-2.4f, 0f)
                arcToRelative(2.4f, 2f, 0f, true, false, 4.8f, 0f)
                arcToRelative(2.4f, 2f, 0f, true, false, -4.8f, 0f)
            }
        }
    }
}
