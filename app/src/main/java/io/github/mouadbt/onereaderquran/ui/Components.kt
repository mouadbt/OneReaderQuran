package io.github.mouadbt.onereaderquran.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Wavy-edged circle, like the M3 Expressive shape library (cookie, sunny, burst).
 * Same formula as the design canvas: r = R * (1 + amp * cos(lobes * t)).
 */
class PolarShape(private val lobes: Int, private val amp: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r0 = min(size.width, size.height) / 2f / (1f + amp)
        val steps = 180
        for (k in 0 until steps) {
            val t = 2.0 * PI * k / steps
            val r = r0 * (1f + amp * cos(lobes * t).toFloat())
            val x = cx + r * sin(t).toFloat()
            val y = cy - r * cos(t).toFloat()
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

object Shapes {
    val Cookie = PolarShape(9, 0.09f)
    val Sunny = PolarShape(12, 0.06f)
    val Burst = PolarShape(8, 0.13f)
}

/** Scale-down on press (expressive spatial spring). */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return this.graphicsLayer { scaleX = s; scaleY = s }
}

/** Corner morph on press: every corner moves towards 12dp, as in the design's `.press:active`. */
@Composable
fun morphShape(
    interaction: MutableInteractionSource,
    topStart: Dp,
    topEnd: Dp = topStart,
    bottomEnd: Dp = topEnd,
    bottomStart: Dp = topStart,
): Shape {
    val pressed by interaction.collectIsPressedAsState()
    val f by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "morph",
    )
    fun lerp(a: Dp) = a + (12.dp - a) * f
    return RoundedCornerShape(lerp(topStart), lerp(topEnd), lerp(bottomEnd), lerp(bottomStart))
}

/** Round 48dp icon button used in headers. */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    label: String,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.size(48.dp).pressScale(interaction).semantics { contentDescription = label },
        shape = morphShape(interaction, 24.dp),
        color = container,
        interactionSource = interaction,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

/** Number on an expressive shape (burst, cookie, sunny). */
@Composable
fun ShapeBadge(text: String, shape: Shape, size: Dp, fill: Color, color: Color, fontSize: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Surface(Modifier.size(size), shape = shape, color = fill) {}
        Text(text, color = color, fontSize = fontSize.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Connected button group (M3 Expressive): 2dp gaps, outer corners 26dp, inner corners 8dp,
 * the selected button becomes fully round.
 */
@Composable
fun ConnectedGroup(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: (Int) -> Boolean = { true },
    weights: List<Float> = options.map { 1f },
    textStyle: (Int) -> TextStyle = { TextStyle(fontSize = 14.sp) },
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            val last = options.size - 1
            val outer = 26.dp
            val inner = 8.dp
            val ts = if (on || i == 0) outer else inner
            val bs = ts
            val te = if (on || i == last) outer else inner
            val be = te
            GroupButton(
                label = label,
                on = on,
                enabled = enabled(i),
                topStart = ts, topEnd = te, bottomEnd = be, bottomStart = bs,
                onClick = { onSelect(i) },
                style = textStyle(i),
                modifier = Modifier.weight(weights[i]),
            )
        }
    }
}

@Composable
private fun RowScope.GroupButton(
    label: String,
    on: Boolean,
    enabled: Boolean,
    topStart: Dp,
    topEnd: Dp,
    bottomEnd: Dp,
    bottomStart: Dp,
    onClick: () -> Unit,
    style: TextStyle,
    modifier: Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(52.dp)
            .pressScale(interaction)
            .semantics { selected = on; role = Role.Tab },
        shape = morphShape(interaction, topStart, topEnd, bottomEnd, bottomStart),
        color = if (on) cs.primary else cs.surfaceContainerHigh,
        contentColor = if (on) cs.onPrimary else cs.onSurface,
        interactionSource = interaction,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                style = style.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                color = if (enabled) Color.Unspecified else cs.onSurface.copy(alpha = 0.38f),
                maxLines = 1,
            )
        }
    }
}

/** Search field: 52dp pill, search icon, plain text input. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp), color = cs.surfaceContainerHigh) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                Icon(AppIcons.Search, contentDescription = null, tint = cs.onSurface, modifier = Modifier.size(22.dp))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(placeholder, color = cs.onSurfaceVariant, fontSize = 16.sp, maxLines = 1)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 16.sp, color = cs.onSurface),
                    cursorBrush = SolidColor(cs.onSurface),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).semantics { contentDescription = placeholder },
                )
            }
            if (value.isNotEmpty()) {
                RoundIconButton(AppIcons.Close, "", Color.Transparent, { onValueChange("") })
            }
        }
    }
}

/** M3 Expressive wavy progress: a wave for the part read, a flat track for the rest. */
@Composable
fun WavyProgress(progress: Float, color: Color, track: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        if (layoutDirection == LayoutDirection.Rtl) {
            // Progress runs right to left in Arabic.
            withTransform({ scale(-1f, 1f) }) { drawWave(progress, color, track) }
        } else {
            drawWave(progress, color, track)
        }
    }
}

private fun DrawScope.drawWave(progress: Float, color: Color, track: Color) {
    run {
        val w = size.width
        val h = size.height
        val done = (w * progress.coerceIn(0f, 1f))
        val stroke = 4.dp.toPx()
        val amp = 3.dp.toPx()
        val wave = 20.dp.toPx()
        if (done > 0f) {
            val p = Path()
            var x = 0f
            p.moveTo(0f, h / 2)
            while (x <= done) {
                p.lineTo(x, h / 2 + amp * sin(x / wave * 2f * PI.toFloat()))
                x += 1.5f
            }
            drawPath(p, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        }
        val gap = 10.dp.toPx()
        if (done + gap < w - 2.dp.toPx()) {
            drawLine(track, Offset(done + gap, h / 2), Offset(w - 2.dp.toPx(), h / 2), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        drawCircle(color, radius = 2.dp.toPx(), center = Offset(w - 2.dp.toPx(), h / 2))
    }
}
