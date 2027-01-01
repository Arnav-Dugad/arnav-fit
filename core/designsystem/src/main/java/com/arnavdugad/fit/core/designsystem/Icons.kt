package com.arnavdugad.fit.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Our own icons: 24 dp grid, 2 dp round stroke. */
object FitIcons {
    val Back = icon("Back", "M14.5 5.5 L8 12 L14.5 18.5", autoMirror = true)
    val Forward = icon("Forward", "M9.5 5.5 L16 12 L9.5 18.5", autoMirror = true)
    val Check = icon("Check", "M5 12.5 L10 17.5 L19 7")
}

private fun icon(name: String, path: String, autoMirror: Boolean = false): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = autoMirror)
        .addPath(
            addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()
