package app.pomodoro.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Same on-screen size whatever the user's system font scale: the clock is a fixed layout element. */
@Composable
internal fun fixedSpOf(size: Float): TextUnit = with(LocalDensity.current) { size.dp.toSp() }

object Palette {
    val FocusAccent = Color(0xFFFF6B4A)
    val BreakAccent = Color(0xFF36D1B5)
    val FocusBase = Color(0xFF1A1215)
    val FocusGlow = Color(0xFF321A17)
    val BreakBase = Color(0xFF0F1A19)
    val BreakGlow = Color(0xFF13342F)
    val OnAccent = Color(0xFF1A1215)
    val Text = Color(0xFFF4F1F5)
    val Muted = Color(0xFFA39BAD)
    val Track = Color(0xFF2A2530)
    val ButtonFill = Color(0xFF2A2530)
    val DotIdle = Color(0xFF6B6376)
}

/** Circular progress with a round cap and a knob riding the leading edge. */
@Composable
fun ProgressRing(progress: Float, accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 12.dp.toPx()
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)

        drawArc(
            color = Palette.Track,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke),
        )
        drawArc(
            color = accent,
            startAngle = -90f,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )

        val angle = Math.toRadians(-90.0 + 360.0 * progress)
        val radius = diameter / 2f
        drawCircle(
            color = Palette.Text,
            radius = 8.dp.toPx(),
            center = Offset(
                x = center.x + radius * cos(angle).toFloat(),
                y = center.y + radius * sin(angle).toFloat(),
            ),
        )
    }
}

@Composable
fun SessionDots(current: Int, total: Int, onBreak: Boolean, accent: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (n in 1..total) {
            val done = n < current || (n == current && onBreak)
            val active = n == current && !onBreak
            val ring = if (done || active) accent else Palette.DotIdle
            val fill = when {
                done -> accent
                active -> accent.copy(alpha = 0.33f)
                else -> Color.Transparent
            }
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(fill)
                    .border(2.dp, ring, CircleShape),
            )
        }
    }
}

enum class Glyph { Play, Pause, Skip, Reset, Sliders, Minus, Plus, Moon }

@Composable
fun GlyphIcon(glyph: Glyph, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f // artwork is drawn on a 24 unit grid
        when (glyph) {
            Glyph.Play -> drawPath(
                Path().apply {
                    moveTo(7f * u, 4.5f * u)
                    lineTo(7f * u, 19.5f * u)
                    lineTo(20f * u, 12f * u)
                    close()
                },
                tint,
            )
            Glyph.Pause -> {
                drawRoundRect(tint, Offset(6f * u, 4f * u), Size(4f * u, 16f * u), CornerRadius(u))
                drawRoundRect(tint, Offset(14f * u, 4f * u), Size(4f * u, 16f * u), CornerRadius(u))
            }
            Glyph.Skip -> {
                drawPath(
                    Path().apply {
                        moveTo(5f * u, 5f * u)
                        lineTo(15f * u, 12f * u)
                        lineTo(5f * u, 19f * u)
                        close()
                    },
                    tint,
                )
                drawLine(tint, Offset(19f * u, 5f * u), Offset(19f * u, 19f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
            }
            Glyph.Reset -> {
                val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round)
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = -313.5f,
                    useCenter = false,
                    topLeft = Offset(4f * u, 4f * u),
                    size = Size(16f * u, 16f * u),
                    style = stroke,
                )
                drawLine(tint, Offset(4f * u, 4f * u), Offset(4f * u, 9f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
                drawLine(tint, Offset(4f * u, 9f * u), Offset(9f * u, 9f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
            }
            Glyph.Sliders -> {
                // Three tracks, each with a knob at a different position.
                for ((y, knobX) in listOf(6f to 8f, 12f to 16f, 18f to 11f)) {
                    drawLine(tint, Offset(4f * u, y * u), Offset(20f * u, y * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
                    drawCircle(tint, radius = 3f * u, center = Offset(knobX * u, y * u))
                }
            }
            Glyph.Moon -> {
                // A crescent: a disc with a smaller, offset disc cut out of it.
                val disc = Path().apply { addOval(Rect(Offset(4f * u, 4f * u), Size(16f * u, 16f * u))) }
                val bite = Path().apply { addOval(Rect(Offset(9f * u, 2f * u), Size(14f * u, 14f * u))) }
                drawPath(Path.combine(PathOperation.Difference, disc, bite), tint)
            }
            Glyph.Minus ->
                drawLine(tint, Offset(5f * u, 12f * u), Offset(19f * u, 12f * u), strokeWidth = 2.4f * u, cap = StrokeCap.Round)
            Glyph.Plus -> {
                drawLine(tint, Offset(5f * u, 12f * u), Offset(19f * u, 12f * u), strokeWidth = 2.4f * u, cap = StrokeCap.Round)
                drawLine(tint, Offset(12f * u, 5f * u), Offset(12f * u, 19f * u), strokeWidth = 2.4f * u, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun RoundButton(
    glyph: Glyph,
    description: String,
    size: Dp,
    fill: Color,
    tint: Color,
    iconSize: Dp,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Box(
        Modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(fill)
            .semantics { contentDescription = description }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        GlyphIcon(glyph, tint, iconSize)
    }
}
