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
        strokeWidth: Float = 1.75f,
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
                moveTo(8.4f, 6.2f)
                curveTo(8.4f, 5.45f, 9.2f, 5.0f, 9.85f, 5.4f)
                lineTo(18.2f, 11.15f)
                curveTo(18.8f, 11.55f, 18.8f, 12.45f, 18.2f, 12.85f)
                lineTo(9.85f, 18.6f)
                curveTo(9.2f, 19.0f, 8.4f, 18.55f, 8.4f, 17.8f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        vectorIcon("ReaderPause") {
            fillPath {
                // Left bar
                moveTo(7.5f, 6.2f)
                curveTo(7.5f, 5.65f, 7.95f, 5.2f, 8.5f, 5.2f)
                lineTo(9.7f, 5.2f)
                curveTo(10.25f, 5.2f, 10.7f, 5.65f, 10.7f, 6.2f)
                lineTo(10.7f, 17.8f)
                curveTo(10.7f, 18.35f, 10.25f, 18.8f, 9.7f, 18.8f)
                lineTo(8.5f, 18.8f)
                curveTo(7.95f, 18.8f, 7.5f, 18.35f, 7.5f, 17.8f)
                close()
                // Right bar
                moveTo(13.3f, 6.2f)
                curveTo(13.3f, 5.65f, 13.75f, 5.2f, 14.3f, 5.2f)
                lineTo(15.5f, 5.2f)
                curveTo(16.05f, 5.2f, 16.5f, 5.65f, 16.5f, 6.2f)
                lineTo(16.5f, 17.8f)
                curveTo(16.5f, 18.35f, 16.05f, 18.8f, 15.5f, 18.8f)
                lineTo(14.3f, 18.8f)
                curveTo(13.75f, 18.8f, 13.3f, 18.35f, 13.3f, 17.8f)
                close()
            }
        }
    }

    val Restart: ImageVector by lazy {
        vectorIcon("ReaderRestart") {
            strokePath {
                moveTo(5.5f, 12f)
                arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 7.4f, 7.4f)
                lineTo(5.5f, 9.2f)
                moveTo(5.5f, 5.5f)
                lineTo(5.5f, 9.2f)
                lineTo(9.2f, 9.2f)
            }
        }
    }

    val SkipBack10: ImageVector by lazy {
        vectorIcon("ReaderSkipBack10") {
            strokePath {
                moveTo(11.2f, 7.5f)
                lineTo(6.5f, 12f)
                lineTo(11.2f, 16.5f)
                moveTo(17.2f, 7.5f)
                lineTo(12.5f, 12f)
                lineTo(17.2f, 16.5f)
            }
        }
    }

    val SkipForward10: ImageVector by lazy {
        vectorIcon("ReaderSkipForward10") {
            strokePath {
                moveTo(6.8f, 7.5f)
                lineTo(11.5f, 12f)
                lineTo(6.8f, 16.5f)
                moveTo(12.8f, 7.5f)
                lineTo(17.5f, 12f)
                lineTo(12.8f, 16.5f)
            }
        }
    }

    val Paste: ImageVector by lazy {
        vectorIcon("ReaderPaste") {
            strokePath {
                moveTo(9.2f, 4.8f)
                lineTo(14.8f, 4.8f)
                curveTo(15.35f, 4.8f, 15.8f, 5.25f, 15.8f, 5.8f)
                lineTo(15.8f, 7.2f)
                lineTo(8.2f, 7.2f)
                lineTo(8.2f, 5.8f)
                curveTo(8.2f, 5.25f, 8.65f, 4.8f, 9.2f, 4.8f)
                close()
                moveTo(8.2f, 5.8f)
                lineTo(6.8f, 5.8f)
                curveTo(5.8f, 5.8f, 5f, 6.6f, 5f, 7.6f)
                lineTo(5f, 17.8f)
                curveTo(5f, 18.8f, 5.8f, 19.6f, 6.8f, 19.6f)
                lineTo(17.2f, 19.6f)
                curveTo(18.2f, 19.6f, 19f, 18.8f, 19f, 17.8f)
                lineTo(19f, 7.6f)
                curveTo(19f, 6.6f, 18.2f, 5.8f, 17.2f, 5.8f)
                lineTo(15.8f, 5.8f)
                moveTo(8.8f, 11.6f)
                lineTo(15.2f, 11.6f)
                moveTo(8.8f, 15.2f)
                lineTo(13.2f, 15.2f)
            }
        }
    }

    val FileImport: ImageVector by lazy {
        vectorIcon("ReaderFileImport") {
            strokePath {
                moveTo(14f, 4.8f)
                lineTo(7.4f, 4.8f)
                curveTo(6.4f, 4.8f, 5.6f, 5.6f, 5.6f, 6.6f)
                lineTo(5.6f, 17.4f)
                curveTo(5.6f, 18.4f, 6.4f, 19.2f, 7.4f, 19.2f)
                lineTo(16.6f, 19.2f)
                curveTo(17.6f, 19.2f, 18.4f, 18.4f, 18.4f, 17.4f)
                lineTo(18.4f, 9.2f)
                close()
                moveTo(14f, 4.8f)
                lineTo(14f, 9.2f)
                lineTo(18.4f, 9.2f)
                moveTo(12f, 15.8f)
                lineTo(12f, 11.4f)
                moveTo(9.8f, 13.4f)
                lineTo(12f, 11.2f)
                lineTo(14.2f, 13.4f)
            }
        }
    }

    val Chapters: ImageVector by lazy {
        vectorIcon("ReaderChapters") {
            strokePath {
                moveTo(8.5f, 7.5f)
                lineTo(18.5f, 7.5f)
                moveTo(8.5f, 12f)
                lineTo(18.5f, 12f)
                moveTo(8.5f, 16.5f)
                lineTo(15.5f, 16.5f)
                moveTo(5.5f, 7.5f)
                lineTo(5.6f, 7.5f)
                moveTo(5.5f, 12f)
                lineTo(5.6f, 12f)
                moveTo(5.5f, 16.5f)
                lineTo(5.6f, 16.5f)
            }
        }
    }

    val BookOpen: ImageVector by lazy {
        vectorIcon("ReaderBookOpen") {
            strokePath {
                moveTo(12f, 6.8f)
                curveTo(10.4f, 5.6f, 8.2f, 5.4f, 5.2f, 6.0f)
                lineTo(5.2f, 17.4f)
                curveTo(8.2f, 16.8f, 10.4f, 17.1f, 12f, 18.4f)
                curveTo(13.6f, 17.1f, 15.8f, 16.8f, 18.8f, 17.4f)
                lineTo(18.8f, 6.0f)
                curveTo(15.8f, 5.4f, 13.6f, 5.6f, 12f, 6.8f)
                close()
                moveTo(12f, 6.8f)
                lineTo(12f, 18.4f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        vectorIcon("ReaderSettings") {
            strokePath {
                moveTo(4.8f, 8f)
                lineTo(8.4f, 8f)
                moveTo(13.2f, 8f)
                lineTo(19.2f, 8f)
                moveTo(10.8f, 5.8f)
                arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.79f, 5.8f)
                close()

                moveTo(4.8f, 16f)
                lineTo(10.8f, 16f)
                moveTo(15.6f, 16f)
                lineTo(19.2f, 16f)
                moveTo(13.2f, 13.8f)
                arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.19f, 13.8f)
                close()
            }
        }
    }

    val Check: ImageVector by lazy {
        vectorIcon("ReaderCheck") {
            strokePath {
                moveTo(5.8f, 12.4f)
                lineTo(9.8f, 16.4f)
                lineTo(18.2f, 8f)
            }
        }
    }

    val Close: ImageVector by lazy {
        vectorIcon("ReaderClose") {
            strokePath {
                moveTo(6.8f, 6.8f)
                lineTo(17.2f, 17.2f)
                moveTo(17.2f, 6.8f)
                lineTo(6.8f, 17.2f)
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        vectorIcon("ReaderSparkle") {
            strokePath(strokeWidth = 1.65f) {
                moveTo(11f, 4.5f)
                curveTo(11f, 9f, 13.8f, 12f, 18.5f, 12f)
                curveTo(13.8f, 12f, 11f, 15f, 11f, 19.5f)
                curveTo(11f, 15f, 8.2f, 12f, 3.5f, 12f)
                curveTo(8.2f, 12f, 11f, 9f, 11f, 4.5f)
                close()
                moveTo(18.2f, 4.5f)
                lineTo(18.2f, 7.2f)
                moveTo(16.8f, 5.85f)
                lineTo(19.5f, 5.85f)
            }
        }
    }

    val Training: ImageVector by lazy {
        vectorIcon("ReaderTraining") {
            strokePath(strokeWidth = 1.7f) {
                moveTo(4.5f, 16.5f)
                lineTo(9.8f, 11.2f)
                lineTo(13.4f, 14.2f)
                lineTo(19.5f, 7.5f)
                moveTo(15.2f, 7.5f)
                lineTo(19.5f, 7.5f)
                lineTo(19.5f, 11.8f)
            }
        }
    }
}
