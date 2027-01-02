package com.zenkai.v2.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object ZenkaiIcons {
    private fun vec(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

    val Home: ImageVector by lazy {
        vec("Home") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(10f, 20f); verticalLineTo(14f); horizontalLineTo(14f); verticalLineTo(20f)
                horizontalLineTo(19f); verticalLineTo(12f); horizontalLineTo(22f); lineTo(12f, 3f)
                lineTo(2f, 12f); horizontalLineTo(5f); verticalLineTo(20f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        vec("Search") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(15.5f, 14f); horizontalLineToRelative(-0.79f); lineToRelative(-0.28f, -0.27f)
                curveTo(15.41f, 12.59f, 16f, 11.11f, 16f, 9.5f)
                curveTo(16f, 5.91f, 13.09f, 3f, 9.5f, 3f); reflectiveCurveTo(3f, 5.91f, 3f, 9.5f)
                reflectiveCurveTo(5.91f, 16f, 9.5f, 16f); curveToRelative(1.61f, 0f, 3.09f, -0.59f, 4.23f, -1.57f)
                lineToRelative(0.27f, 0.28f); verticalLineToRelative(0.79f); lineToRelative(5f, 4.99f)
                lineTo(20.49f, 19f); lineToRelative(-4.99f, -5f); close()
                moveTo(9.5f, 14f); curveTo(7.01f, 14f, 5f, 11.99f, 5f, 9.5f)
                reflectiveCurveTo(7.01f, 5f, 9.5f, 5f); reflectiveCurveTo(14f, 7.01f, 14f, 9.5f)
                reflectiveCurveTo(11.99f, 14f, 9.5f, 14f); close()
            }
        }
    }

    val Movie: ImageVector by lazy {
        vec("Movie") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(18f, 4f); lineToRelative(2f, 4f); horizontalLineToRelative(-3f); lineToRelative(-2f, -4f)
                horizontalLineToRelative(-2f); lineToRelative(2f, 4f); horizontalLineToRelative(-3f); lineToRelative(-2f, -4f)
                horizontalLineTo(8f); lineToRelative(2f, 4f); horizontalLineTo(7f); lineTo(5f, 4f)
                horizontalLineTo(4f); curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f)
                lineTo(2f, 18f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(16f)
                curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(4f); close()
            }
        }
    }

    val Tv: ImageVector by lazy {
        vec("Tv") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(21f, 3f); horizontalLineTo(3f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
                verticalLineToRelative(12f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(5f)
                verticalLineToRelative(2f); horizontalLineToRelative(8f); verticalLineToRelative(-2f)
                horizontalLineToRelative(5f); curveToRelative(1.1f, 0f, 1.99f, -0.9f, 1.99f, -2f)
                lineTo(23f, 5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
                moveTo(21f, 17f); horizontalLineTo(3f); verticalLineTo(5f); horizontalLineToRelative(18f); close()
            }
        }
    }

    val Spark: ImageVector by lazy {
        vec("Anime") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2f); lineTo(14.5f, 9.5f); lineTo(22f, 12f); lineTo(14.5f, 14.5f)
                lineTo(12f, 22f); lineTo(9.5f, 14.5f); lineTo(2f, 12f); lineTo(9.5f, 9.5f); close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        vec("Settings") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(19.14f, 12.94f); curveToRelative(0.04f, -0.3f, 0.06f, -0.61f, 0.06f, -0.94f)
                curveToRelative(0f, -0.32f, -0.02f, -0.64f, -0.07f, -0.94f); lineToRelative(2.03f, -1.58f)
                curveToRelative(0.18f, -0.14f, 0.23f, -0.41f, 0.12f, -0.61f); lineToRelative(-1.92f, -3.32f)
                curveToRelative(-0.12f, -0.22f, -0.37f, -0.29f, -0.59f, -0.22f); lineToRelative(-2.39f, 0.96f)
                curveToRelative(-0.5f, -0.38f, -1.03f, -0.7f, -1.62f, -0.94f); lineTo(14.4f, 2.81f)
                curveToRelative(-0.04f, -0.24f, -0.24f, -0.41f, -0.48f, -0.41f); horizontalLineToRelative(-3.84f)
                curveToRelative(-0.24f, 0f, -0.43f, 0.17f, -0.47f, 0.41f); lineTo(9.25f, 5.35f)
                curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f); lineTo(5.24f, 5.33f)
                curveToRelative(-0.22f, -0.08f, -0.47f, 0f, -0.59f, 0.22f); lineTo(2.74f, 8.87f)
                curveToRelative(-0.12f, 0.21f, -0.08f, 0.47f, 0.12f, 0.61f); lineToRelative(2.03f, 1.58f)
                curveToRelative(-0.05f, 0.3f, -0.09f, 0.63f, -0.09f, 0.94f); reflectiveCurveToRelative(0.02f, 0.64f, 0.07f, 0.94f)
                lineToRelative(-2.03f, 1.58f); curveToRelative(-0.18f, 0.14f, -0.23f, 0.41f, -0.12f, 0.61f)
                lineToRelative(1.92f, 3.32f); curveToRelative(0.12f, 0.22f, 0.37f, 0.29f, 0.59f, 0.22f)
                lineToRelative(2.39f, -0.96f); curveToRelative(0.5f, 0.38f, 1.03f, 0.7f, 1.62f, 0.94f)
                lineToRelative(0.36f, 2.54f); curveToRelative(0.05f, 0.24f, 0.24f, 0.41f, 0.48f, 0.41f)
                horizontalLineToRelative(3.84f); curveToRelative(0.24f, 0f, 0.44f, -0.17f, 0.47f, -0.41f)
                lineToRelative(0.36f, -2.54f); curveToRelative(0.59f, -0.24f, 1.13f, -0.56f, 1.62f, -0.94f)
                lineToRelative(2.39f, 0.96f); curveToRelative(0.22f, 0.08f, 0.47f, 0f, 0.59f, -0.22f)
                lineToRelative(1.92f, -3.32f); curveToRelative(0.12f, -0.22f, 0.07f, -0.47f, -0.12f, -0.61f)
                close(); moveTo(12f, 15.6f); curveToRelative(-1.98f, 0f, -3.6f, -1.62f, -3.6f, -3.6f)
                reflectiveCurveToRelative(1.62f, -3.6f, 3.6f, -3.6f); reflectiveCurveToRelative(3.6f, 1.62f, 3.6f, 3.6f)
                reflectiveCurveToRelative(-1.62f, 3.6f, -3.6f, 3.6f); close()
            }
        }
    }

    val Play: ImageVector by lazy {
        vec("Play") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(8f, 5f); verticalLineTo(19f); lineTo(19f, 12f); close()
            }
        }
    }

    val Back: ImageVector by lazy {
        vec("Back") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(20f, 11f); horizontalLineTo(7.83f); lineToRelative(5.59f, -5.59f)
                lineTo(12f, 4f); lineToRelative(-8f, 8f); lineToRelative(8f, 8f)
                lineToRelative(1.41f, -1.41f); lineTo(7.83f, 13f); horizontalLineTo(20f); close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        vec("Pause") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 19f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineTo(6f); close()
                moveTo(14f, 5f); verticalLineToRelative(14f); horizontalLineToRelative(4f); verticalLineTo(5f); close()
            }
        }
    }

    val Replay10: ImageVector by lazy {
        vec("Replay10") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 5f); verticalLineTo(1f); lineTo(7f, 6f); lineToRelative(5f, 5f); verticalLineTo(7f)
                curveToRelative(3.31f, 0f, 6f, 2.69f, 6f, 6f); reflectiveCurveToRelative(-2.69f, 6f, -6f, 6f)
                reflectiveCurveToRelative(-6f, -2.69f, -6f, -6f); horizontalLineTo(4f)
                curveToRelative(0f, 4.42f, 3.58f, 8f, 8f, 8f); reflectiveCurveToRelative(8f, -3.58f, 8f, -8f)
                reflectiveCurveToRelative(-3.58f, -8f, -8f, -8f); close()
            }
        }
    }

    val Forward10: ImageVector by lazy {
        vec("Forward10") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 5f); verticalLineTo(1f); lineToRelative(5f, 5f); lineToRelative(-5f, 5f); verticalLineTo(7f)
                curveToRelative(-3.31f, 0f, -6f, 2.69f, -6f, 6f); reflectiveCurveToRelative(2.69f, 6f, 6f, 6f)
                reflectiveCurveToRelative(6f, -2.69f, 6f, -6f); horizontalLineToRelative(2f)
                curveToRelative(0f, 4.42f, -3.58f, 8f, -8f, 8f); reflectiveCurveToRelative(-8f, -3.58f, -8f, -8f)
                reflectiveCurveToRelative(3.58f, -8f, 8f, -8f); close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        vec("Lock") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(18f, 8f); horizontalLineToRelative(-1f); verticalLineTo(6f)
                curveToRelative(0f, -2.76f, -2.24f, -5f, -5f, -5f); reflectiveCurveTo(7f, 3.24f, 7f, 6f)
                verticalLineToRelative(2f); horizontalLineTo(6f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
                verticalLineToRelative(10f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(12f)
                curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(10f)
                curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
                moveTo(12f, 17f); curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f)
                reflectiveCurveToRelative(0.9f, -2f, 2f, -2f); reflectiveCurveToRelative(2f, 0.9f, 2f, 2f)
                reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f); close()
                moveTo(15.1f, 8f); horizontalLineTo(8.9f); verticalLineTo(6f)
                curveToRelative(0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
                reflectiveCurveToRelative(3.1f, 1.39f, 3.1f, 3.1f); verticalLineToRelative(2f); close()
            }
        }
    }

    val LockOpen: ImageVector by lazy {
        vec("LockOpen") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 17f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
                reflectiveCurveToRelative(-0.9f, -2f, -2f, -2f); reflectiveCurveToRelative(-2f, 0.9f, -2f, 2f)
                reflectiveCurveToRelative(0.9f, 2f, 2f, 2f); close()
                moveTo(18f, 8f); horizontalLineToRelative(-1f); verticalLineTo(6f)
                curveToRelative(0f, -2.76f, -2.24f, -5f, -5f, -5f); reflectiveCurveTo(7f, 3.24f, 7f, 6f)
                horizontalLineToRelative(1.9f); curveToRelative(0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
                reflectiveCurveToRelative(3.1f, 1.39f, 3.1f, 3.1f); verticalLineToRelative(2f); horizontalLineTo(6f)
                curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(10f)
                curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(12f)
                curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(10f)
                curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            }
        }
    }

    val AspectRatio: ImageVector by lazy {
        vec("AspectRatio") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(19f, 12f); horizontalLineToRelative(-2f); verticalLineToRelative(3f); horizontalLineToRelative(-3f)
                verticalLineToRelative(2f); horizontalLineToRelative(5f); close()
                moveTo(7f, 9f); horizontalLineToRelative(3f); verticalLineTo(7f); horizontalLineTo(5f)
                verticalLineToRelative(5f); horizontalLineToRelative(2f); close()
                moveTo(21f, 3f); horizontalLineTo(3f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
                verticalLineToRelative(14f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(18f)
                curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(5f)
                curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
                moveTo(21f, 19.01f); horizontalLineTo(3f); verticalLineTo(4.99f); horizontalLineToRelative(18f); close()
            }
        }
    }

    val Subtitles: ImageVector by lazy {
        vec("Subtitles") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(20f, 4f); horizontalLineTo(4f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
                verticalLineToRelative(12f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(16f)
                curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(6f)
                curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
                moveTo(4f, 12f); horizontalLineToRelative(4f); verticalLineToRelative(2f); horizontalLineTo(4f); close()
                moveTo(14f, 18f); horizontalLineTo(4f); verticalLineToRelative(-2f); horizontalLineToRelative(10f); close()
                moveTo(20f, 18f); horizontalLineToRelative(-4f); verticalLineToRelative(-2f); horizontalLineToRelative(4f); close()
                moveTo(20f, 14f); horizontalLineTo(10f); verticalLineToRelative(-2f); horizontalLineToRelative(10f); close()
            }
        }
    }

    val Servers: ImageVector by lazy {
        vec("Servers") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(20f, 13f); horizontalLineTo(4f); curveToRelative(-0.55f, 0f, -1f, 0.45f, -1f, 1f)
                verticalLineToRelative(6f); curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f); horizontalLineToRelative(16f)
                curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f); verticalLineToRelative(-6f)
                curveToRelative(0f, -0.55f, -0.45f, -1f, -1f, -1f); close()
                moveTo(7f, 19f); curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f)
                reflectiveCurveToRelative(0.9f, -2f, 2f, -2f); reflectiveCurveToRelative(2f, 0.9f, 2f, 2f)
                reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f); close()
                moveTo(20f, 3f); horizontalLineTo(4f); curveToRelative(-0.55f, 0f, -1f, 0.45f, -1f, 1f)
                verticalLineToRelative(6f); curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f); horizontalLineToRelative(16f)
                curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f); verticalLineTo(4f)
                curveToRelative(0f, -0.55f, -0.45f, -1f, -1f, -1f); close()
                moveTo(7f, 9f); curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f)
                reflectiveCurveToRelative(0.9f, -2f, 2f, -2f); reflectiveCurveToRelative(2f, 0.9f, 2f, 2f)
                reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f); close()
            }
        }
    }

    val Info: ImageVector by lazy {
        vec("Info") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveToRelative(4.48f, 10f, 10f, 10f); reflectiveCurveToRelative(10f, -4.48f, 10f, -10f)
                reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
                moveTo(13f, 17f); horizontalLineToRelative(-2f); verticalLineToRelative(-6f); horizontalLineToRelative(2f); close()
                moveTo(13f, 9f); horizontalLineToRelative(-2f); verticalLineTo(7f); horizontalLineToRelative(2f); close()
            }
        }
    }

    val Close: ImageVector by lazy {
        vec("Close") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(19f, 6.41f); lineTo(17.59f, 5f); lineTo(12f, 10.59f); lineTo(6.41f, 5f)
                lineTo(5f, 6.41f); lineTo(10.59f, 12f); lineTo(5f, 17.59f); lineTo(6.41f, 19f)
                lineTo(12f, 13.41f); lineTo(17.59f, 19f); lineTo(19f, 17.59f); lineTo(13.41f, 12f); close()
            }
        }
    }

    val Bug: ImageVector by lazy {
        vec("Bug") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(20f, 8f); horizontalLineToRelative(-2.81f)
                curveToRelative(-0.45f, -0.78f, -1.07f, -1.45f, -1.82f, -1.96f); lineTo(17f, 4.41f); lineTo(15.59f, 3f)
                lineToRelative(-2.17f, 2.17f); curveTo(12.96f, 5.06f, 12.49f, 5f, 12f, 5f)
                reflectiveCurveToRelative(-0.96f, 0.06f, -1.41f, 0.17f); lineTo(8.41f, 3f); lineTo(7f, 4.41f)
                lineToRelative(1.62f, 1.63f); curveTo(7.88f, 6.55f, 7.26f, 7.22f, 6.81f, 8f); horizontalLineTo(4f)
                verticalLineToRelative(2f); horizontalLineToRelative(2.09f); curveToRelative(-0.05f, 0.33f, -0.09f, 0.66f, -0.09f, 1f)
                verticalLineToRelative(1f); horizontalLineTo(4f); verticalLineToRelative(2f); horizontalLineToRelative(2f)
                verticalLineToRelative(1f); curveToRelative(0f, 0.34f, 0.04f, 0.67f, 0.09f, 1f); horizontalLineTo(4f)
                verticalLineToRelative(2f); horizontalLineToRelative(2.81f)
                curveToRelative(1.04f, 1.79f, 2.97f, 3f, 5.19f, 3f); reflectiveCurveToRelative(4.15f, -1.21f, 5.19f, -3f)
                horizontalLineTo(20f); verticalLineToRelative(-2f); horizontalLineToRelative(-2.09f)
                curveToRelative(0.05f, -0.33f, 0.09f, -0.66f, 0.09f, -1f); verticalLineToRelative(-1f); horizontalLineToRelative(2f)
                verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(-1f)
                curveToRelative(0f, -0.34f, -0.04f, -0.67f, -0.09f, -1f); horizontalLineTo(20f); close()
                moveTo(14f, 16f); horizontalLineToRelative(-4f); verticalLineToRelative(-2f); horizontalLineToRelative(4f); close()
                moveTo(14f, 12f); horizontalLineToRelative(-4f); verticalLineToRelative(-2f); horizontalLineToRelative(4f); close()
            }
        }
    }

    val Grid: ImageVector by lazy {
        vec("Grid") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(3f, 3f); horizontalLineToRelative(8f); verticalLineToRelative(8f); horizontalLineTo(3f); close()
                moveTo(13f, 3f); horizontalLineToRelative(8f); verticalLineToRelative(8f); horizontalLineToRelative(-8f); close()
                moveTo(3f, 13f); horizontalLineToRelative(8f); verticalLineToRelative(8f); horizontalLineTo(3f); close()
                moveTo(13f, 13f); horizontalLineToRelative(8f); verticalLineToRelative(8f); horizontalLineToRelative(-8f); close()
            }
        }
    }

    val Quality: ImageVector by lazy {
        vec("Quality") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(19f, 4f); horizontalLineTo(5f); curveToRelative(-1.11f, 0f, -2f, 0.9f, -2f, 2f)
                verticalLineToRelative(12f); curveToRelative(0f, 1.1f, 0.89f, 2f, 2f, 2f); horizontalLineToRelative(14f)
                curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(6f)
                curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
                moveTo(11f, 15f); horizontalLineTo(9.5f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f)
                verticalLineToRelative(2f); horizontalLineTo(6f); verticalLineTo(9f); horizontalLineToRelative(1.5f)
                verticalLineToRelative(2.5f); horizontalLineToRelative(2f); verticalLineTo(9f); horizontalLineTo(11f); close()
                moveTo(13f, 9f); horizontalLineToRelative(4f); curveToRelative(0.55f, 0f, 1f, 0.45f, 1f, 1f)
                verticalLineToRelative(4f); curveToRelative(0f, 0.55f, -0.45f, 1f, -1f, 1f); horizontalLineToRelative(-4f); close()
                moveTo(14.5f, 13.5f); horizontalLineToRelative(2f); verticalLineToRelative(-3f); horizontalLineToRelative(-2f); close()
            }
        }
    }

    val Audio: ImageVector by lazy {
        vec("Audio") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3f); verticalLineToRelative(10.55f)
                curveToRelative(-0.59f, -0.34f, -1.27f, -0.55f, -2f, -0.55f)
                curveToRelative(-2.21f, 0f, -4f, 1.79f, -4f, 4f); reflectiveCurveToRelative(1.79f, 4f, 4f, 4f)
                reflectiveCurveToRelative(4f, -1.79f, 4f, -4f); verticalLineTo(7f); horizontalLineToRelative(4f); verticalLineTo(3f); close()
            }
        }
    }

    val Bookmark: ImageVector by lazy {
        vec("Bookmark") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(17f, 3f); horizontalLineTo(7f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
                verticalLineToRelative(16f); lineToRelative(7f, -3f); lineToRelative(7f, 3f); verticalLineTo(5f)
                curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            }
        }
    }

    val SkipPrevious: ImageVector by lazy {
        vec("SkipPrevious") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 6f); horizontalLineToRelative(2f); verticalLineToRelative(12f); horizontalLineTo(6f); close()
                moveTo(9.5f, 12f); lineToRelative(8.5f, 6f); verticalLineTo(6f); close()
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        vec("SkipNext") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 18f); lineToRelative(8.5f, -6f); lineTo(6f, 6f); close()
                moveTo(16f, 6f); verticalLineToRelative(12f); horizontalLineToRelative(2f); verticalLineTo(6f); close()
            }
        }
    }
}
