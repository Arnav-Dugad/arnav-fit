package com.arnavdugad.fit.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** An outline for rest and a [filled] version for "selected". An [open] shape has no inside, so it gets a heavier line instead. */
class FitIcon internal constructor(name: String, path: String, mirror: Boolean = false, open: Boolean = false) {
    val line: ImageVector by lazy { build(name, path, mirror, fill = false, LINE) }
    val filled: ImageVector by lazy { build("$name filled", path, mirror, fill = !open, if (open) HEAVY else LINE) }
}

/** Our own icons: 24 dp grid, 2 dp round stroke. */
object FitIcons {
    private val all = mutableMapOf<String, FitIcon>()

    /** Every icon by name, for the gallery. */
    val byName: Map<String, FitIcon> get() = all

    val Back = icon("Back", "M14.5 5.5 L8 12 L14.5 18.5", mirror = true, open = true).line
    val Forward = icon("Forward", "M9.5 5.5 L16 12 L9.5 18.5", mirror = true, open = true).line
    val Earlier = icon("Earlier", "M14.5 5.5 L8 12 L14.5 18.5", mirror = true, open = true)
    val Later = icon("Later", "M9.5 5.5 L16 12 L9.5 18.5", mirror = true, open = true)
    val Today = icon("Today", "M5 19 H14.5 A3.5 3.5 0 0 0 14.5 12 H9.5 A3.5 3.5 0 0 1 9.5 5 H19", open = true)
    val Map = icon("Map", "M9 4.5 L3.5 7 V19.5 L9 17 L15 19.5 L20.5 17 V4.5 L15 7 Z M9 4.5 V17 M15 7 V19.5")
    val Go = icon("Go", "M8 5 L18.5 12 L8 19 Z")
    val Compete = icon(
        "Compete",
        "M7.5 4 H16.5 V9.5 A4.5 4.5 0 0 1 7.5 9.5 Z M7.5 6 H4 C4 9 5.5 10.5 7.5 10.5 M16.5 6 H20 C20 9 18.5 10.5 16.5 10.5 M12 14 V19.5 M8.5 20 H15.5",
    )
    val You = icon(
        "You",
        "M12 11.5 A3.75 3.75 0 1 0 12 4 A3.75 3.75 0 1 0 12 11.5 Z M4.5 20 C5.5 16.2 8.5 14.8 12 14.8 C15.5 14.8 18.5 16.2 19.5 20 Z",
    )
    val Steps = icon(
        "Steps",
        "M7.5 4 C9.7 4 10.2 6.6 9.9 8.8 L9.4 12 H6.2 L5.3 8.8 C4.7 6.4 5.5 4 7.5 4 Z M6.6 14.5 H9.2" +
            "M16.5 8 C14.3 8 13.8 10.6 14.1 12.8 L14.6 16 H17.8 L18.7 12.8 C19.3 10.4 18.5 8 16.5 8 Z M14.8 18.5 H17.4",
    )
    val Run = icon(
        "Run",
        "M15 5.6 A1.6 1.6 0 1 0 15 2.4 A1.6 1.6 0 1 0 15 5.6 Z M7 9.5 L11 7.5 L14.2 9 L16 12 H19.5 M14.2 9 L11.5 13.5 L15 16 L14 21 M11.5 13.5 L9.5 17 H5",
    )
    val Distance = icon(
        "Distance",
        "M6.5 20 C4.5 17.6 3.5 16.2 3.5 14.6 A3 3 0 0 1 9.5 14.6 C9.5 16.2 8.5 17.6 6.5 20 Z" +
            "M17.5 11 C15.5 8.6 14.5 7.2 14.5 5.8 A3 3 0 0 1 20.5 5.8 C20.5 7.2 19.5 8.6 17.5 11 Z M10.5 20 H15.5 A3 3 0 0 0 15.5 14.5 H13",
    )
    val Heart = icon(
        "Heart",
        "M12 20 C5.2 15.2 3.5 12 3.5 9 A4.3 4.3 0 0 1 12 7.4 A4.3 4.3 0 0 1 20.5 9 C20.5 12 18.8 15.2 12 20 Z",
    )
    val Sleep = icon("Sleep", "M20 14 A8.2 8.2 0 1 1 10 4 A6.6 6.6 0 0 0 20 14 Z")
    val Water = icon("Water", "M12 3.5 C15.6 7.8 18.2 11 18.2 14.4 A6.2 6.2 0 0 1 5.8 14.4 C5.8 11 8.4 7.8 12 3.5 Z")
    val Strength = icon("Strength", "M8 12 H16 M6.5 7 V17 M17.5 7 V17 M3.5 9.5 V14.5 M20.5 9.5 V14.5")
    val Floors = icon("Floors", "M3.5 20 H8.5 V15.5 H12.5 V11 H16.5 V6.5 H20.5")
    val Timer = icon("Timer", "M12 21 A7.5 7.5 0 1 0 12 6 A7.5 7.5 0 1 0 12 21 Z M12 10 V13.5 L14.4 15 M9.5 3 H14.5")
    val Streak = icon(
        "Streak",
        "M12.4 3.5 C13 7.4 17.8 9 17.8 14.2 A5.8 5.8 0 0 1 6.2 14.2 C6.2 11.8 7.6 10.4 8.2 8.4 C9.8 9.2 10.4 10.2 10.5 11.4 C12 9.8 12.8 7 12.4 3.5 Z",
    )
    val Bolt = icon("Bolt", "M13 3.5 L5.5 13.5 H11.5 L11 20.5 L18.5 10.5 H12.5 Z")
    val Friends = icon(
        "Friends",
        "M9 11 A3.25 3.25 0 1 0 9 4.5 A3.25 3.25 0 1 0 9 11 Z M3 19.5 C3.8 16 6 14.5 9 14.5 C12 14.5 14.2 16 15 19.5 Z" +
            "M15.5 4.8 A3.25 3.25 0 0 1 15.5 10.7 M17.5 14.9 C19.4 15.6 20.5 17.1 21 19.5",
    )
    val Crown = icon("Crown", "M4 17.5 L3.5 7.5 L8.5 11.5 L12 5.5 L15.5 11.5 L20.5 7.5 L20 17.5 Z")
    val Cheer = icon(
        "Cheer",
        "M4.5 19.5 L8.5 9 L15 15.5 Z M13 9.5 C15 8.5 15 6.5 14 4.5 M15.5 12 C17 10.5 19 10.5 20.5 11.5 M17.5 6.5 L19 5",
    )
    val Bell = icon("Bell", "M6 16.5 V10.5 A6 6 0 0 1 18 10.5 V16.5 L19.5 18 H4.5 Z M10 20.5 H14")
    val Settings = icon(
        "Settings",
        "M4 8 H11 M17 8 H20 M14 10.8 A2.8 2.8 0 1 0 14 5.2 A2.8 2.8 0 1 0 14 10.8 Z M4 16 H7 M13 16 H20 M10 18.8 A2.8 2.8 0 1 0 10 13.2 A2.8 2.8 0 1 0 10 18.8 Z",
    )
    val Layers = icon("Layers", "M12 4 L20.5 8.8 L12 13.5 L3.5 8.8 Z M4.5 13 L12 17.2 L19.5 13 M4.5 16.8 L12 21 L19.5 16.8")
    val Locate = icon("Locate", "M12 18 A6 6 0 1 0 12 6 A6 6 0 1 0 12 18 Z M12 2.5 V6 M12 18 V21.5 M2.5 12 H6 M18 12 H21.5")
    val Calendar = icon(
        "Calendar",
        "M6.5 5.5 H17.5 A3 3 0 0 1 20.5 8.5 V17 A3 3 0 0 1 17.5 20 H6.5 A3 3 0 0 1 3.5 17 V8.5 A3 3 0 0 1 6.5 5.5 Z M3.5 10.5 H20.5 M8 3.5 V7 M16 3.5 V7",
    )
    val Lock = icon(
        "Lock",
        "M7.5 10.5 H16.5 A2.5 2.5 0 0 1 19 13 V17.5 A2.5 2.5 0 0 1 16.5 20 H7.5 A2.5 2.5 0 0 1 5 17.5 V13 A2.5 2.5 0 0 1 7.5 10.5 Z" +
            "M8.3 10.5 V7.5 A3.7 3.7 0 0 1 15.7 7.5 V10.5",
    )
    val Search = icon("Search", "M10.5 17 A6.5 6.5 0 1 0 10.5 4 A6.5 6.5 0 1 0 10.5 17 Z M15.3 15.3 L20 20")
    val Share = icon(
        "Share",
        "M12 14.5 V4 M7.8 8 L12 3.8 L16.2 8 M5 12.5 V17.5 A2.5 2.5 0 0 0 7.5 20 H16.5 A2.5 2.5 0 0 0 19 17.5 V12.5",
    )
    val Pause = icon("Pause", "M8.5 5.5 V18.5 M15.5 5.5 V18.5")
    val Stop = icon(
        "Stop",
        "M9 6.5 H15 A2.5 2.5 0 0 1 17.5 9 V15 A2.5 2.5 0 0 1 15 17.5 H9 A2.5 2.5 0 0 1 6.5 15 V9 A2.5 2.5 0 0 1 9 6.5 Z",
    )
    val Plus = icon("Plus", "M12 5 V19 M5 12 H19")
    val Minus = icon("Minus", "M5 12 H19")
    val Close = icon("Close", "M6 6 L18 18 M18 6 L6 18")
    val Check = icon("Check", "M5 12.5 L10 17.5 L19 7", open = true)
    val Down = icon("Down", "M5.5 9.5 L12 16 L18.5 9.5", open = true)
    val Up = icon("Up", "M5.5 14.5 L12 8 L18.5 14.5", open = true)

    private fun icon(name: String, path: String, mirror: Boolean = false, open: Boolean = false) = FitIcon(name, path, mirror, open).also { all[name] = it }
}

private const val LINE = 2f
private const val HEAVY = 3.4f

private fun build(name: String, path: String, mirror: Boolean, fill: Boolean, width: Float): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror)
        .addPath(
            addPathNodes(path),
            fill = if (fill) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()
