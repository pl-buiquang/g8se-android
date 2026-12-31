package app.g8se

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GamepadStateTest {
    @Test
    fun neutralReportDecodesToTheRestState() {
        assertEquals(GamepadState(), GamepadState.decode(GamepadReport.of()))
    }

    @Test
    fun axesAndTriggersCoverTheirFullRange() {
        val state = GamepadState.decode(bytes(0x00, 0xFF, 0xFF, 0x00, 0x0F, 0, 0, 0xFF, 0x00))
        assertEquals(listOf(-1f, 1f, 1f, -1f), listOf(state.leftX, state.leftY, state.rightX, state.rightY))
        assertEquals(1f, state.rightTrigger)
        assertEquals(0f, state.leftTrigger)
    }

    @Test
    fun buttonsUseBothBytes() {
        val state = GamepadState.decode(bytes(0x80, 0x80, 0x80, 0x80, 0x0F, 0x08, 0x10, 0, 0))
        assertEquals(setOf(GamepadButton.X, GamepadButton.HOME), GamepadButton.entries.filter(state::isPressed).toSet())
    }

    @Test
    fun hatDiagonalsPressTwoDirections() {
        val upLeft = GamepadState(hat = 7)
        assertTrue(upLeft.up && upLeft.left)
        assertFalse(upLeft.down || upLeft.right)
        val neutral = GamepadState()
        assertFalse(neutral.up || neutral.right || neutral.down || neutral.left)
    }

    private fun bytes(vararg values: Int) = values.map { it.toByte() }.toByteArray()
}
