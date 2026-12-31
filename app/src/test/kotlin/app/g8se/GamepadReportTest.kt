package app.g8se

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class GamepadReportTest {
    @Test
    fun neutralReportCentersSticksAndReleasesEverything() {
        assertContentEquals(bytes(0x80, 0x80, 0x80, 0x80, 0x0F, 0, 0, 0, 0), GamepadReport.of())
    }

    @Test
    fun buttonsAreLittleEndian() {
        assertContentEquals(bytes(0x80, 0x80, 0x80, 0x80, 0x0F, 0x01, 0, 0, 0), GamepadReport.of(GamepadReport.BUTTON_A))
        assertContentEquals(bytes(0x80, 0x80, 0x80, 0x80, 0x0F, 0, 0x80, 0, 0), GamepadReport.of(0x8000))
    }

    @Test
    fun addedButtonsKeepTheControllerInput() {
        val payload = bytes(0x10, 0x80, 0x80, 0x80, 0x02, 0x40, 0x04, 0xFF, 0)
        assertContentEquals(bytes(0x10, 0x80, 0x80, 0x80, 0x02, 0x41, 0x04, 0xFF, 0), GamepadReport.withButtons(payload, GamepadReport.BUTTON_A))
        assertContentEquals(payload, GamepadReport.withButtons(payload, 0))
    }

    @Test
    fun reportSizeMatchesDescriptor() {
        assertEquals(127, GamepadReport.descriptor.size)
        assertEquals(inputBits(GamepadReport.ID), GamepadReport.of().size * 8)
    }

    private fun inputBits(reportId: Int): Int {
        val data = GamepadReport.descriptor.map { it.toInt() and 0xFF }
        var index = 0
        var id = 0
        var size = 0
        var count = 0
        var total = 0
        while (index < data.size) {
            val prefix = data[index]
            val length = if (prefix and 3 == 3) 4 else prefix and 3
            val value = (0 until length).sumOf { data[index + 1 + it] shl (8 * it) }
            when (prefix and 0xFC) {
                0x84 -> id = value
                0x74 -> size = value
                0x94 -> count = value
                0x80 -> if (id == reportId) total += size * count
            }
            index += 1 + length
        }
        return total
    }

    private fun bytes(vararg values: Int) = values.map { it.toByte() }.toByteArray()
}
