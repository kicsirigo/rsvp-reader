package com.rsvpread.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object ReaderIcons {
    private fun vectorIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = 2f,
        block: PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }

    private fun ImageVector.Builder.fillPath(block: PathBuilder.() -> Unit) {
        path(
            fill = SolidColor(Color.Black),
            stroke = null,
            pathBuilder = block
        )
    }

    val Play: ImageVector by lazy {
        vectorIcon("ReaderPlay") {
            fillPath {
                moveTo(7.5f, 5.2f)
                curveTo(7.5f, 4.3f, 8.4f, 3.8f, 9.2f, 4.2f)
                lineTo(19.5f, 10.9f)
                curveTo(20.2f, 11.4f, 20.2f, 12.6f, 19.5f, 13.1f)
                lineTo(9.2f, 19.8f)
                curveTo(8.4f, 20.2f, 7.5f, 19.7f, 7.5f, 18.8f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        vectorIcon("ReaderPause") {
            fillPath {
                // Left bar
                moveTo(7f, 5f)
                curveTo(7f, 4.45f, 7.45f, 4f, 8f, 4f)
                lineTo(9.5f, 4f)
                curveTo(10.05f, 4f, 10.5f, 4.45f, 10.5f, 5f)
                lineTo(10.5f, 19f)
                curveTo(10.5f, 19.55f, 10.05f, 20f, 9.5f, 20f)
                lineTo(8f, 20f)
                curveTo(7.45f, 20f, 7f, 19.55f, 7f, 19f)
                close()
                // Right bar
                moveTo(13.5f, 5f)
                curveTo(13.5f, 4.45f, 13.95f, 4f, 14.5f, 4f)
                lineTo(16f, 4f)
                curveTo(16.55f, 4f, 17f, 4.45f, 17f, 5f)
                lineTo(17f, 19f)
                curveTo(17f, 19.55f, 16.55f, 20f, 16f, 20f)
                lineTo(14.5f, 20f)
                curveTo(13.95f, 20f, 13.5f, 19.55f, 13.5f, 19f)
                close()
            }
        }
    }

    val Restart: ImageVector by lazy {
        vectorIcon("ReaderRestart") {
            strokePath {
                moveTo(4.5f, 12f)
                arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 6.7f, 6.7f)
                lineTo(4.5f, 8.8f)
                moveTo(4.5f, 4.5f)
                lineTo(4.5f, 8.8f)
                lineTo(8.8f, 8.8f)
            }
        }
    }

    val SkipBack10: ImageVector by lazy {
        vectorIcon("ReaderSkipBack10") {
            strokePath {
                moveTo(11.5f, 6.5f)
                lineTo(5.5f, 12f)
                lineTo(11.5f, 17.5f)
                moveTo(18.5f, 6.5f)
                lineTo(12.5f, 12f)
                lineTo(18.5f, 17.5f)
            }
        }
    }

    val SkipForward10: ImageVector by lazy {
        vectorIcon("ReaderSkipForward10") {
            strokePath {
                moveTo(5.5f, 6.5f)
                lineTo(11.5f, 12f)
                lineTo(5.5f, 17.5f)
                moveTo(12.5f, 6.5f)
                lineTo(18.5f, 12f)
                lineTo(12.5f, 17.5f)
            }
        }
    }

    val Paste: ImageVector by lazy {
        vectorIcon("ReaderPaste") {
            strokePath {
                moveTo(9f, 4.5f)
                lineTo(15f, 4.5f)
                curveTo(15.6f, 4.5f, 16f, 4.9f, 16f, 5.5f)
                lineTo(16f, 7f)
                lineTo(8f, 7f)
                lineTo(8f, 5.5f)
                curveTo(8f, 4.9f, 8.4f, 4.5f, 9f, 4.5f)
                close()
                moveTo(8f, 5.5f)
                lineTo(6.5f, 5.5f)
                curveTo(5.4f, 5.5f, 4.5f, 6.4f, 4.5f, 7.5f)
                lineTo(4.5f, 18.5f)
                curveTo(4.5f, 19.6f, 5.4f, 20.5f, 6.5f, 20.5f)
                lineTo(17.5f, 20.5f)
                curveTo(18.6f, 20.5f, 19.5f, 19.6f, 19.5f, 18.5f)
                lineTo(19.5f, 7.5f)
                curveTo(19.5f, 6.4f, 18.6f, 5.5f, 17.5f, 5.5f)
                lineTo(16f, 5.5f)
                moveTo(8.5f, 11.5f)
                lineTo(15.5f, 11.5f)
                moveTo(8.5f, 15.5f)
                lineTo(13.5f, 15.5f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        vectorIcon("ReaderSettings") {
            strokePath {
                moveTo(4f, 7f)
                lineTo(8f, 7f)
                moveTo(13f, 7f)
                lineTo(20f, 7f)
                moveTo(10.5f, 4.5f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.49f, 4.5f)
                close()

                moveTo(4f, 17f)
                lineTo(11f, 17f)
                moveTo(16f, 17f)
                lineTo(20f, 17f)
                moveTo(13.5f, 14.5f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.49f, 14.5f)
                close()
            }
        }
    }

    val Check: ImageVector by lazy {
        vectorIcon("ReaderCheck") {
            strokePath {
                moveTo(5f, 12.5f)
                lineTo(9.5f, 17f)
                lineTo(19f, 7.5f)
            }
        }
    }

    val Close: ImageVector by lazy {
        vectorIcon("ReaderClose") {
            strokePath {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        vectorIcon("ReaderSparkle") {
            strokePath(strokeWidth = 1.8f) {
                moveTo(11f, 4f)
                curveTo(11f, 9f, 14f, 12f, 19f, 12f)
                curveTo(14f, 12f, 11f, 15f, 11f, 20f)
                curveTo(11f, 15f, 8f, 12f, 3f, 12f)
                curveTo(8f, 12f, 11f, 9f, 11f, 4f)
                close()
                moveTo(18.5f, 4f)
                lineTo(18.5f, 7f)
                moveTo(17f, 5.5f)
                lineTo(20f, 5.5f)
            }
        }
    }
}
