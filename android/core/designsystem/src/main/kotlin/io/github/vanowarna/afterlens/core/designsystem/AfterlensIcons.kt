package io.github.vanowarna.afterlens.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * The Monitor icon set: 24 dp grid, 1.6 stroke, mitred joins, outline only (doc 15 §5).
 * Drawn from the SVGs of the approved mockups; no icon library is used.
 *
 * Show them with Material's `Icon(AfterlensIcons.Qr, contentDescription, tint = ...)`; the
 * tint replaces the drawing colour. Use 22 dp inside 48 dp targets and deck buttons, 14 to
 * 16 dp inside buttons and chips.
 */
object AfterlensIcons {
    val Camera: ImageVector by lazy {
        strokeIcon(
            "Camera",
            "M3.5 7.5h4l1.8-2.5h5.4l1.8 2.5h4v11h-17z",
            circle(12f, 13f, 3.6f),
            join = StrokeJoin.Round
        )
    }

    val Qr: ImageVector by lazy {
        strokeIcon(
            "Qr",
            "M4 4h6v6H4z",
            "M14 4h6v6h-6z",
            "M4 14h6v6H4z",
            "M14 14h2.5v2.5H14zM17.5 17.5H20V20h-2.5z"
        )
    }

    val Flip: ImageVector by lazy {
        strokeIcon(
            "Flip",
            "M19.5 10.5A7.5 7.5 0 0 0 6 7.2",
            "M6 3.5v3.7h3.7",
            "M4.5 13.5A7.5 7.5 0 0 0 18 16.8",
            "M18 20.5v-3.7h-3.7",
            join = StrokeJoin.Round
        )
    }

    /** Two sliders: the settings entry point. */
    val Sliders: ImageVector by lazy {
        strokeIcon(
            "Sliders",
            "M4 6.5h9M17 6.5h3M4 17.5h3M11 17.5h9",
            "M13 4.5h4v4h-4z",
            "M7 15.5h4v4H7z"
        )
    }

    val Eye: ImageVector by lazy {
        strokeIcon(
            "Eye",
            "M2.5 12s3.5-6.5 9.5-6.5 9.5 6.5 9.5 6.5-3.5 6.5-9.5 6.5S2.5 12 2.5 12z",
            circle(12f, 12f, 3f)
        )
    }

    val Shield: ImageVector by lazy {
        strokeIcon(
            "Shield",
            "M12 3.5l7.5 3v5.2c0 4.3-3.1 7.5-7.5 8.8-4.4-1.3-7.5-4.5-7.5-8.8V6.5z"
        )
    }

    /** Crescent moon: dim the screen. */
    val Moon: ImageVector by lazy {
        strokeIcon("Moon", "M19 14.5A8 8 0 0 1 9.5 5a8 8 0 1 0 9.5 9.5z")
    }

    val Lock: ImageVector by lazy {
        strokeIcon(
            "Lock",
            "M6.5 11h11a1.5 1.5 0 0 1 1.5 1.5v6a1.5 1.5 0 0 1-1.5 1.5h-11" +
                "A1.5 1.5 0 0 1 5 18.5v-6A1.5 1.5 0 0 1 6.5 11z",
            "M8 11V8a4 4 0 0 1 8 0v3",
            stroke = 1.8f
        )
    }

    val Torch: ImageVector by lazy {
        strokeIcon(
            "Torch",
            "M8 3h8l-2 6h-4z",
            "M10 9v12h4V9",
            stroke = 1.8f,
            join = StrokeJoin.Round
        )
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight", "M9 5l7 7-7 7", stroke = 2f, autoMirror = true)
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("ChevronDown", "M6 9l6 6 6-6", stroke = 2.2f)
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close", "M6 6l12 12M18 6L6 18", stroke = 2.2f)
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check", "M5 12.5l4.5 4.5L19 7.5", stroke = 2.4f)
    }

    val Back: ImageVector by lazy {
        strokeIcon("Back", "M15 5l-7 7 7 7", stroke = 1.8f, autoMirror = true)
    }

    val Copy: ImageVector by lazy {
        strokeIcon(
            "Copy",
            "M10 8h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-8a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2z",
            "M16 8V4H4v12h4",
            stroke = 1.8f
        )
    }

    val WifiOff: ImageVector by lazy {
        strokeIcon(
            "WifiOff",
            "M3.5 9.5A12.5 12.5 0 0 1 20.5 9.5",
            "M6.5 13A8 8 0 0 1 17.5 13",
            "M9.5 16.5A3.8 3.8 0 0 1 14.5 16.5",
            "M4 4l16 16",
            fills = listOf(circle(12f, 19.6f, 1.1f))
        )
    }

    val Monitor: ImageVector by lazy {
        strokeIcon(
            "Monitor",
            "M4.5 5h15a1.5 1.5 0 0 1 1.5 1.5v9a1.5 1.5 0 0 1-1.5 1.5h-15" +
                "A1.5 1.5 0 0 1 3 15.5v-9A1.5 1.5 0 0 1 4.5 5z",
            "M8 20.5h8"
        )
    }

    val Globe: ImageVector by lazy {
        strokeIcon(
            "Globe",
            circle(12f, 12f, 8.5f),
            "M3.5 12h17M12 3.5c2.5 2.5 3.5 5.5 3.5 8.5s-1 6-3.5 8.5" +
                "c-2.5-2.5-3.5-5.5-3.5-8.5s1-6 3.5-8.5z"
        )
    }

    val Home: ImageVector by lazy {
        strokeIcon("Home", "M3.5 11L12 4l8.5 7v9h-17z", "M10 20v-5h4v5", join = StrokeJoin.Round)
    }

    val Bell: ImageVector by lazy {
        strokeIcon(
            "Bell",
            "M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 1.5h-15z",
            "M10 20.5h4",
            join = StrokeJoin.Round
        )
    }

    val Mic: ImageVector by lazy {
        strokeIcon(
            "Mic",
            "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3z",
            "M5.5 11a6.5 6.5 0 0 0 13 0",
            "M12 17.5v3",
            join = StrokeJoin.Round
        )
    }

    val Battery: ImageVector by lazy {
        strokeIcon(
            "Battery",
            "M5 7h12a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2z",
            "M21 10.5v3",
            "M6.5 10v4M10 10v4",
            join = StrokeJoin.Round
        )
    }

    /** Exclamation mark, used by the STOPPED tally. */
    val Alert: ImageVector by lazy {
        strokeIcon("Alert", "M12 6v8M12 17.5v.5", stroke = 3f)
    }

    /**
     * The brand glyph: lens ring with the tally square (monochrome). Same drawing as the
     * notification icon `ic_stat_live`.
     */
    val Lens: ImageVector by lazy {
        ImageVector.Builder(
            name = "Lens",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 132f,
            viewportHeight = 132f
        ).apply {
            addPath(
                pathData = addPathNodes(circle(66f, 66f, 38f)),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 16f
            )
            addPath(
                pathData = addPathNodes(
                    "M102 16h12a4 4 0 0 1 4 4v12a4 4 0 0 1-4 4h-12a4 4 0 0 1-4-4V20a4 4 0 0 1 4-4z"
                ),
                fill = SolidColor(Color.Black)
            )
        }.build()
    }

    /** Every icon with its name, for previews and the design doc. */
    val all: List<Pair<String, ImageVector>>
        get() = listOf(
            "Camera" to Camera, "Qr" to Qr, "Flip" to Flip, "Sliders" to Sliders, "Eye" to Eye,
            "Shield" to Shield, "Moon" to Moon, "Lock" to Lock, "Torch" to Torch,
            "ChevronRight" to ChevronRight, "ChevronDown" to ChevronDown, "Close" to Close,
            "Check" to Check, "Back" to Back, "Copy" to Copy, "WifiOff" to WifiOff,
            "Monitor" to Monitor, "Globe" to Globe, "Home" to Home, "Bell" to Bell, "Mic" to Mic,
            "Battery" to Battery, "Alert" to Alert, "Lens" to Lens
        )
}

/** SVG path data for a full circle (two half arcs). */
private fun circle(cx: Float, cy: Float, r: Float): String =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

private fun strokeIcon(
    name: String,
    vararg paths: String,
    stroke: Float = 1.6f,
    join: StrokeJoin = StrokeJoin.Miter,
    autoMirror: Boolean = false,
    fills: List<String> = emptyList()
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror
).apply {
    paths.forEach { d ->
        addPath(
            pathData = addPathNodes(d),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = stroke,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = join
        )
    }
    fills.forEach { d -> addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)) }
}.build()

@Preview(widthDp = 360)
@Composable
private fun AfterlensIconsPreview() {
    AfterlensTheme {
        Row(
            modifier = Modifier.padding(AfterlensDimens.Space8),
            horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space4)
        ) {
            AfterlensIcons.all.take(12).forEach { (name, icon) ->
                Icon(icon, contentDescription = name, tint = AfterlensColors.TextPrimary)
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun AfterlensIconsPreview2() {
    AfterlensTheme {
        Row(
            modifier = Modifier.padding(AfterlensDimens.Space8),
            horizontalArrangement = Arrangement.spacedBy(AfterlensDimens.Space4)
        ) {
            AfterlensIcons.all.drop(12).forEach { (name, icon) ->
                Icon(
                    icon,
                    contentDescription = name,
                    tint = AfterlensColors.TextPrimary,
                    modifier = Modifier.size(AfterlensDimens.IconSize)
                )
            }
        }
    }
}
