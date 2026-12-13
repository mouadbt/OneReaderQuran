package io.github.mouadbt.onereaderquran.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Outline icons from the design (24 grid, 1.9 stroke, round caps). */
object AppIcons {
    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0"

    private fun stroke(name: String, vararg paths: String, mirror: Boolean = false): ImageVector {
        val b = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = mirror,
        )
        for (d in paths) {
            b.addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Bookmark = stroke("bookmark", "M6 3.5h12v17l-6-4.5-6 4.5z")
    val Sun = stroke(
        "sun", circle(12f, 12f, 5f),
        "M12 2.5v1.2M12 20.3v1.2M2.5 12h1.2M20.3 12h1.2M5.3 5.3l.9.9M17.8 17.8l.9.9M5.3 18.7l.9-.9M17.8 6.2l.9-.9",
    )
    val TextSize = stroke("text", "M3 5h11M8.5 5v14M11 11h10M16 11v8")
    val Search = stroke("search", circle(11f, 11f, 6.5f), "M16 16l4.5 4.5")
    val Close = stroke("close", "M6 6l12 12M18 6L6 18")
    val Plus = stroke("plus", "M12 5v14M5 12h14")
    val Check = stroke("check", "M5 12.5l4.5 4.5L19 7.5")
    val Down = stroke("down", "M7 10l5 5 5-5")
    val List = stroke("list", "M5 7h14M5 12h14M5 17h9")
    val Arrow = stroke("arrow", "M5 12h14M13 6l6 6-6 6", mirror = true)
    val Gear = stroke(
        "gear",
        "M9.97,2.00 L14.03,2.00 L14.53,4.84 L15.27,5.14 L17.64,3.50 L20.50,6.36 L18.86,8.73 L19.16,9.47 " +
            "L22.00,9.97 L22.00,14.03 L19.16,14.53 L18.86,15.27 L20.50,17.64 L17.64,20.50 L15.27,18.86 " +
            "L14.53,19.16 L14.03,22.00 L9.97,22.00 L9.47,19.16 L8.73,18.86 L6.36,20.50 L3.50,17.64 " +
            "L5.14,15.27 L4.84,14.53 L2.00,14.03 L2.00,9.97 L4.84,9.47 L5.14,8.73 L3.50,6.36 L6.36,3.50 " +
            "L8.73,5.14 L9.47,4.84Z",
        circle(12f, 12f, 3.2f),
    )
    val Copy = stroke(
        "copy",
        "M11 8h6a3 3 0 0 1 3 3v6a3 3 0 0 1-3 3h-6a3 3 0 0 1-3-3v-6a3 3 0 0 1 3-3z",
        "M16 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h2",
    )
    val Share = stroke(
        "share", circle(18f, 5.5f, 2.5f), circle(6f, 12f, 2.5f), circle(18f, 18.5f, 2.5f),
        "M8.2 10.8l7.6-4.1M8.2 13.2l7.6 4.1",
    )
    val Trash = stroke("trash", "M5 7h14M10 7V5h4v2M7 7l1 12h8l1-12")
    val Info = stroke("info", circle(12f, 12f, 9f), "M12 11v5M12 8v.01")
}
