package com.docwallet.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Clean, optically balanced SF Symbols-style vector icons on a 24x24 grid
 * using uniform stroke weights, rounded caps, and rounded joins.
 */
object AppleSymbols {
    private fun strokedIcon(
        name: String,
        strokeWidth: Float = 1.85f,
        build: PathBuilder.() -> Unit,
    ): ImageVector =
        ImageVector
            .Builder(
                name = name,
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    pathBuilder = build,
                )
            }.build()

    val Plus: ImageVector by lazy {
        strokedIcon("Plus", strokeWidth = 2.0f) {
            moveTo(12f, 5f)
            lineTo(12f, 19f)
            moveTo(5f, 12f)
            lineTo(19f, 12f)
        }
    }

    val ChevronLeft: ImageVector by lazy {
        strokedIcon("ChevronLeft", strokeWidth = 2.2f) {
            moveTo(14.5f, 5.5f)
            lineTo(8f, 12f)
            lineTo(14.5f, 18.5f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokedIcon("ChevronRight", strokeWidth = 2.1f) {
            moveTo(9.5f, 6f)
            lineTo(15.5f, 12f)
            lineTo(9.5f, 18f)
        }
    }

    val MagnifyingGlass: ImageVector by lazy {
        strokedIcon("MagnifyingGlass", strokeWidth = 1.9f) {
            // Circle centered at (10.5, 10.5), r=6
            moveTo(16.5f, 10.5f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4.5f, 10.5f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16.5f, 10.5f)
            close()
            moveTo(15f, 15f)
            lineTo(19.5f, 19.5f)
        }
    }

    val XmarkCircleFill: ImageVector by lazy {
        ImageVector
            .Builder(
                name = "XmarkCircleFill",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(fill = SolidColor(Color.Black)) {
                    moveTo(12f, 2f)
                    arcTo(10f, 10f, 0f, isMoreThanHalf = true, isPositiveArc = false, 22f, 12f)
                    arcTo(10f, 10f, 0f, isMoreThanHalf = false, isPositiveArc = false, 12f, 2f)
                    close()
                    moveTo(15.5f, 14.1f)
                    lineTo(14.1f, 15.5f)
                    lineTo(12f, 13.4f)
                    lineTo(9.9f, 15.5f)
                    lineTo(8.5f, 14.1f)
                    lineTo(10.6f, 12f)
                    lineTo(8.5f, 9.9f)
                    lineTo(9.9f, 8.5f)
                    lineTo(12f, 10.6f)
                    lineTo(14.1f, 8.5f)
                    lineTo(15.5f, 9.9f)
                    lineTo(13.4f, 12f)
                    close()
                }
            }.build()
    }

    val Camera: ImageVector by lazy {
        strokedIcon("Camera", strokeWidth = 1.75f) {
            moveTo(4f, 8.5f)
            lineTo(6.5f, 8.5f)
            lineTo(8f, 6f)
            lineTo(16f, 6f)
            lineTo(17.5f, 8.5f)
            lineTo(20f, 8.5f)
            quadTo(21.5f, 8.5f, 21.5f, 10f)
            lineTo(21.5f, 17.5f)
            quadTo(21.5f, 19f, 20f, 19f)
            lineTo(4f, 19f)
            quadTo(2.5f, 19f, 2.5f, 17.5f)
            lineTo(2.5f, 10f)
            quadTo(2.5f, 8.5f, 4f, 8.5f)
            close()
            // Lens circle
            moveTo(15.5f, 13.5f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8.5f, 13.5f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.5f, 13.5f)
            close()
        }
    }

    val PhotoOnRectangle: ImageVector by lazy {
        strokedIcon("PhotoOnRectangle", strokeWidth = 1.75f) {
            moveTo(4.5f, 5f)
            lineTo(19.5f, 5f)
            quadTo(21f, 5f, 21f, 6.5f)
            lineTo(21f, 17.5f)
            quadTo(21f, 19f, 19.5f, 19f)
            lineTo(4.5f, 19f)
            quadTo(3f, 19f, 3f, 17.5f)
            lineTo(3f, 6.5f)
            quadTo(3f, 5f, 4.5f, 5f)
            close()
            // Mountain line
            moveTo(3.5f, 16.5f)
            lineTo(8.5f, 11.5f)
            lineTo(13f, 15.5f)
            lineTo(16f, 12.5f)
            lineTo(20.5f, 16.5f)
            // Sun
            moveTo(10f, 9f)
            arcTo(1.25f, 1.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 7.5f, 9f)
            arcTo(1.25f, 1.25f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10f, 9f)
            close()
        }
    }

    val DocText: ImageVector by lazy {
        strokedIcon("DocText", strokeWidth = 1.75f) {
            moveTo(6.5f, 3f)
            lineTo(14f, 3f)
            lineTo(18.5f, 7.5f)
            lineTo(18.5f, 19.5f)
            quadTo(18.5f, 21f, 17f, 21f)
            lineTo(6.5f, 21f)
            quadTo(5f, 21f, 5f, 19.5f)
            lineTo(5f, 4.5f)
            quadTo(5f, 3f, 6.5f, 3f)
            close()
            moveTo(14f, 3f)
            lineTo(14f, 7.5f)
            lineTo(18.5f, 7.5f)
            moveTo(8.5f, 11.5f)
            lineTo(15f, 11.5f)
            moveTo(8.5f, 14.5f)
            lineTo(15f, 14.5f)
            moveTo(8.5f, 17.5f)
            lineTo(12.5f, 17.5f)
        }
    }

    val PersonTextRectangle: ImageVector by lazy {
        strokedIcon("PersonTextRectangle", strokeWidth = 1.75f) {
            moveTo(4f, 5.5f)
            lineTo(20f, 5.5f)
            quadTo(21.5f, 5.5f, 21.5f, 7f)
            lineTo(21.5f, 17f)
            quadTo(21.5f, 18.5f, 20f, 18.5f)
            lineTo(4f, 18.5f)
            quadTo(2.5f, 18.5f, 2.5f, 17f)
            lineTo(2.5f, 7f)
            quadTo(2.5f, 5.5f, 4f, 5.5f)
            close()
            // Avatar head
            moveTo(10.1f, 10.6f)
            arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6.9f, 10.6f)
            arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.1f, 10.6f)
            close()
            // Avatar shoulders
            moveTo(5.7f, 15.6f)
            quadTo(8.5f, 12.6f, 11.3f, 15.6f)
            // ID lines
            moveTo(13.5f, 10f)
            lineTo(18.5f, 10f)
            moveTo(13.5f, 13f)
            lineTo(17.5f, 13f)
            moveTo(13.5f, 15.6f)
            lineTo(16.5f, 15.6f)
        }
    }

    val GraduationCap: ImageVector by lazy {
        strokedIcon("GraduationCap", strokeWidth = 1.75f) {
            moveTo(2.5f, 9.5f)
            lineTo(12f, 5f)
            lineTo(21.5f, 9.5f)
            lineTo(12f, 14f)
            close()
            moveTo(6f, 11.5f)
            lineTo(6f, 16.5f)
            quadTo(12f, 19.5f, 18f, 16.5f)
            lineTo(18f, 11.5f)
            moveTo(21.5f, 9.5f)
            lineTo(21.5f, 15.5f)
        }
    }

    val Receipt: ImageVector by lazy {
        strokedIcon("Receipt", strokeWidth = 1.75f) {
            moveTo(5.5f, 3.5f)
            lineTo(18.5f, 3.5f)
            lineTo(18.5f, 20.5f)
            lineTo(16f, 18.8f)
            lineTo(14f, 20.5f)
            lineTo(12f, 18.8f)
            lineTo(10f, 20.5f)
            lineTo(8f, 18.8f)
            lineTo(5.5f, 20.5f)
            close()
            moveTo(8.5f, 8f)
            lineTo(15.5f, 8f)
            moveTo(8.5f, 11.5f)
            lineTo(15.5f, 11.5f)
            moveTo(8.5f, 15f)
            lineTo(12.5f, 15f)
        }
    }

    val Folder: ImageVector by lazy {
        strokedIcon("Folder", strokeWidth = 1.75f) {
            moveTo(3f, 7.5f)
            quadTo(3f, 6f, 4.5f, 6f)
            lineTo(9.2f, 6f)
            lineTo(11f, 8.2f)
            lineTo(19.5f, 8.2f)
            quadTo(21f, 8.2f, 21f, 9.7f)
            lineTo(21f, 17.5f)
            quadTo(21f, 19f, 19.5f, 19f)
            lineTo(4.5f, 19f)
            quadTo(3f, 19f, 3f, 17.5f)
            close()
        }
    }

    val Trash: ImageVector by lazy {
        strokedIcon("Trash", strokeWidth = 1.75f) {
            moveTo(4f, 6.5f)
            lineTo(20f, 6.5f)
            moveTo(9f, 6.5f)
            lineTo(9f, 4.5f)
            quadTo(9f, 3.5f, 10f, 3.5f)
            lineTo(14f, 3.5f)
            quadTo(15f, 3.5f, 15f, 4.5f)
            lineTo(15f, 6.5f)
            moveTo(6f, 6.5f)
            lineTo(6.9f, 19f)
            quadTo(7f, 20.5f, 8.5f, 20.5f)
            lineTo(15.5f, 20.5f)
            quadTo(17f, 20.5f, 17.1f, 19f)
            lineTo(18f, 6.5f)
            moveTo(10f, 10.5f)
            lineTo(10.3f, 16.5f)
            moveTo(14f, 10.5f)
            lineTo(13.7f, 16.5f)
        }
    }

    val Pencil: ImageVector by lazy {
        strokedIcon("Pencil", strokeWidth = 1.75f) {
            moveTo(15.8f, 4.2f)
            lineTo(19.8f, 8.2f)
            lineTo(8.5f, 19.5f)
            lineTo(4f, 20f)
            lineTo(4.5f, 15.5f)
            close()
            moveTo(13.5f, 6.5f)
            lineTo(17.5f, 10.5f)
        }
    }

    val InfoCircle: ImageVector by lazy {
        strokedIcon("InfoCircle", strokeWidth = 1.75f) {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
            close()
            moveTo(12f, 11f)
            lineTo(12f, 16.5f)
            moveTo(12f, 7.6f)
            lineTo(12f, 7.8f)
        }
    }

    val EllipsisCircle: ImageVector by lazy {
        strokedIcon("EllipsisCircle", strokeWidth = 1.75f) {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 3f, 12f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 21f, 12f)
            close()
            moveTo(8f, 12f)
            lineTo(8.01f, 12f)
            moveTo(12f, 12f)
            lineTo(12.01f, 12f)
            moveTo(16f, 12f)
            lineTo(16.01f, 12f)
        }
    }

    val Checkmark: ImageVector by lazy {
        strokedIcon("Checkmark", strokeWidth = 2.2f) {
            moveTo(5f, 12.5f)
            lineTo(9.8f, 17.3f)
            lineTo(19f, 7.2f)
        }
    }

    val TextViewfinder: ImageVector by lazy {
        strokedIcon("TextViewfinder", strokeWidth = 1.75f) {
            // Corner brackets
            moveTo(4f, 8f)
            lineTo(4f, 5.5f)
            quadTo(4f, 4f, 5.5f, 4f)
            lineTo(8f, 4f)
            moveTo(16f, 4f)
            lineTo(18.5f, 4f)
            quadTo(20f, 4f, 20f, 5.5f)
            lineTo(20f, 8f)
            moveTo(20f, 16f)
            lineTo(20f, 18.5f)
            quadTo(20f, 20f, 18.5f, 20f)
            lineTo(16f, 20f)
            moveTo(8f, 20f)
            lineTo(5.5f, 20f)
            quadTo(4f, 20f, 4f, 18.5f)
            lineTo(4f, 16f)
            // Text lines
            moveTo(8f, 9.5f)
            lineTo(16f, 9.5f)
            moveTo(8f, 12.5f)
            lineTo(16f, 12.5f)
            moveTo(8f, 15.5f)
            lineTo(12.5f, 15.5f)
        }
    }

    val DocTextMagnifyingGlass: ImageVector by lazy {
        strokedIcon("DocTextMagnifyingGlass", strokeWidth = 1.75f) {
            moveTo(6f, 3f)
            lineTo(13f, 3f)
            lineTo(17f, 7f)
            lineTo(17f, 10.5f)
            moveTo(13f, 3f)
            lineTo(13f, 7f)
            lineTo(17f, 7f)
            moveTo(11f, 20.5f)
            lineTo(6f, 20.5f)
            quadTo(4.5f, 20.5f, 4.5f, 19f)
            lineTo(4.5f, 4.5f)
            quadTo(4.5f, 3f, 6f, 3f)
            moveTo(7.5f, 10.5f)
            lineTo(11.5f, 10.5f)
            moveTo(7.5f, 13.5f)
            lineTo(10f, 13.5f)
            // Search circle
            moveTo(19f, 15.5f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12f, 15.5f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19f, 15.5f)
            close()
            moveTo(18f, 18.2f)
            lineTo(20.5f, 20.7f)
        }
    }

    val ExclamationTriangle: ImageVector by lazy {
        strokedIcon("ExclamationTriangle", strokeWidth = 1.75f) {
            moveTo(12f, 4f)
            lineTo(20.5f, 19f)
            quadTo(21f, 20f, 19.8f, 20f)
            lineTo(4.2f, 20f)
            quadTo(3f, 20f, 3.5f, 19f)
            close()
            moveTo(12f, 10f)
            lineTo(12f, 14f)
            moveTo(12f, 16.8f)
            lineTo(12f, 17f)
        }
    }
}
