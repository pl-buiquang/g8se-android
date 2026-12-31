package app.g8se.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.g8se.GamepadButton
import app.g8se.GamepadState

private const val WIDTH = 400f
private const val HEIGHT = 220f
private val idle = Color.White.copy(alpha = 0.10f)
private val outline = Color.White.copy(alpha = 0.28f)

@Composable
fun GamepadView(
    state: () -> GamepadState,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val painter = remember(measurer) { GamepadPainter(measurer) }
    Canvas(modifier) { with(painter) { draw(state()) } }
}

private class GamepadPainter(
    private val measurer: TextMeasurer,
) {
    fun DrawScope.draw(state: GamepadState) {
        val unit = minOf(size.width / WIDTH, size.height / HEIGHT)
        val origin = Offset((size.width - WIDTH * unit) / 2, (size.height - HEIGHT * unit) / 2)

        fun at(
            x: Float,
            y: Float,
        ) = origin + Offset(x * unit, y * unit)

        fun text(
            unitSize: Float,
        ): TextUnit = (unitSize * unit / density / fontScale).sp

        fun bar(
            x: Float,
            label: String,
            value: Float,
        ) {
            val box = Size(110 * unit, 20 * unit)
            val corner = CornerRadius(10 * unit)
            drawRoundRect(idle, at(x, 6f), box, corner)
            if (value > 0f) {
                drawRoundRect(
                    Brush.horizontalGradient(listOf(Palette.azure, Palette.sky), at(x, 0f).x, at(x + 110, 0f).x),
                    at(x, 6f),
                    box.copy(width = maxOf(box.height, box.width * value)),
                    corner,
                )
            }
            drawRoundRect(outline, at(x, 6f), box, corner, Stroke(unit))
            label(label, at(x + 55, 16f), text(11f), Palette.text)
        }

        fun pill(
            x: Float,
            y: Float,
            width: Float,
            label: String,
            pressed: Boolean,
        ) {
            val box = Size(width * unit, 20 * unit)
            val corner = CornerRadius(8 * unit)
            drawRoundRect(if (pressed) Palette.sky else idle, at(x, y), box, corner)
            drawRoundRect(outline, at(x, y), box, corner, Stroke(unit))
            label(label, at(x + width / 2, y + 10), text(10f), if (pressed) Palette.night else Palette.muted)
        }

        fun stick(
            x: Float,
            y: Float,
            horizontal: Float,
            vertical: Float,
            pressed: Boolean,
        ) {
            drawCircle(idle, 36 * unit, at(x, y))
            drawCircle(outline, 36 * unit, at(x, y), style = Stroke(unit))
            val moved = horizontal * horizontal + vertical * vertical > 0.01f
            val knob = at(x + horizontal * 18, y + vertical * 18)
            val colors =
                if (pressed || moved) {
                    listOf(Palette.sky, Palette.azure)
                } else {
                    listOf(Color(0xFF6D8398), Palette.steel)
                }
            drawCircle(Brush.linearGradient(colors, knob - Offset(0f, 20 * unit), knob + Offset(0f, 20 * unit)), 20 * unit, knob)
            drawCircle(if (pressed) Color.White else outline, 20 * unit, knob, style = Stroke((if (pressed) 3 else 1) * unit))
        }

        fun face(
            x: Float,
            y: Float,
            button: GamepadButton,
            color: Color,
        ) {
            val pressed = state.isPressed(button)
            if (pressed) drawCircle(color.copy(alpha = 0.3f), 21 * unit, at(x, y))
            drawCircle(if (pressed) color else idle, 15 * unit, at(x, y))
            drawCircle(if (pressed) color else outline, 15 * unit, at(x, y), style = Stroke(unit))
            label(button.label, at(x, y), text(13f), if (pressed) Palette.night else color)
        }

        fun direction(
            x: Float,
            y: Float,
            pressed: Boolean,
        ) {
            drawRoundRect(if (pressed) Palette.sky else idle, at(x - 11, y - 11), Size(22 * unit, 22 * unit), CornerRadius(5 * unit))
            drawRoundRect(outline, at(x - 11, y - 11), Size(22 * unit, 22 * unit), CornerRadius(5 * unit), Stroke(unit))
        }

        bar(20f, "LT", state.leftTrigger)
        bar(270f, "RT", state.rightTrigger)
        pill(20f, 34f, 110f, "LB", state.isPressed(GamepadButton.LB))
        pill(270f, 34f, 110f, "RB", state.isPressed(GamepadButton.RB))
        pill(146f, 78f, 42f, "View", state.isPressed(GamepadButton.VIEW))
        pill(212f, 78f, 42f, "Menu", state.isPressed(GamepadButton.MENU))
        pill(176f, 48f, 48f, "Home", state.isPressed(GamepadButton.HOME))

        stick(70f, 104f, state.leftX, state.leftY, state.isPressed(GamepadButton.L3))
        stick(270f, 172f, state.rightX, state.rightY, state.isPressed(GamepadButton.R3))

        direction(130f, 149f, state.up)
        direction(154f, 173f, state.right)
        direction(130f, 197f, state.down)
        direction(106f, 173f, state.left)

        face(330f, 74f, GamepadButton.Y, Color(0xFFFFC44D))
        face(360f, 104f, GamepadButton.B, Color(0xFFFF7A6B))
        face(330f, 134f, GamepadButton.A, Color(0xFF9BE15D))
        face(300f, 104f, GamepadButton.X, Color(0xFF6FC3FF))
    }

    private fun DrawScope.label(
        value: String,
        center: Offset,
        size: TextUnit,
        color: Color,
    ) {
        val layout = measurer.measure(value, TextStyle(fontSize = size, fontWeight = FontWeight.Bold))
        drawText(layout, color, center - Offset(layout.size.width / 2f, layout.size.height / 2f))
    }
}
