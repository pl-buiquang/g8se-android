package app.g8se

import kotlin.test.Test
import kotlin.test.assertEquals

class ReportPumpTest {
    private val sent = mutableListOf<Pair<Int, List<Byte>>>()
    private var accepts = true
    private val pump =
        ReportPump { id, payload ->
            if (accepts) sent += id to payload.toList()
            accepts
        }
    private val neutral = GamepadReport.ID to GamepadReport.of().toList()
    private val pressed = GamepadReport.of(GamepadReport.BUTTON_A)

    @Test
    fun nothingIsSentWithoutAHost() {
        pump.submit(GamepadReport.ID, pressed)
        pump.sendChanges()
        assertEquals(emptyList(), sent)
    }

    @Test
    fun connectingSendsTheCurrentState() {
        pump.setConnected(true)
        pump.sendChanges()
        assertEquals(listOf(neutral), sent)
    }

    @Test
    fun unchangedReportsAreSentOnce() {
        pump.setConnected(true)
        repeat(3) {
            pump.submit(GamepadReport.ID, pressed.copyOf())
            pump.sendChanges()
        }
        assertEquals(listOf(GamepadReport.ID to pressed.toList()), sent)
    }

    @Test
    fun refusedReportIsRetried() {
        pump.setConnected(true)
        accepts = false
        pump.sendChanges()
        accepts = true
        pump.sendChanges()
        assertEquals(listOf(neutral), sent)
    }

    @Test
    fun releaseAllReleasesButtonsAndMediaKeys() {
        pump.setConnected(true)
        pump.submit(GamepadReport.ID, pressed)
        pump.submit(GamepadReport.CONSUMER_ID, byteArrayOf(1))
        pump.sendChanges()
        sent.clear()
        pump.releaseAll()
        pump.sendChanges()
        assertEquals(listOf(neutral, GamepadReport.CONSUMER_ID to listOf<Byte>(0)), sent)
    }
}
