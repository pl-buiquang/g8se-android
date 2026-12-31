package app.g8se

import kotlin.test.Test
import kotlin.test.assertEquals

class ReportPumpTest {
    private val sent = mutableListOf<List<Byte>>()
    private var accepts = true
    private val pump =
        ReportPump { payload ->
            if (accepts) sent += payload.toList()
            accepts
        }
    private val neutral = GamepadReport.of().toList()
    private val pressed = GamepadReport.of(GamepadReport.BUTTON_A)

    @Test
    fun nothingIsSentWithoutAHost() {
        pump.submit(pressed)
        pump.sendPending()
        assertEquals(emptyList(), sent)
    }

    @Test
    fun connectingSendsTheCurrentState() {
        pump.setConnected(true)
        pump.sendPending()
        assertEquals(listOf(neutral), sent)
    }

    @Test
    fun reconnectingSendsTheCurrentStateAgain() {
        pump.setConnected(true)
        pump.sendPending()
        pump.setConnected(false)
        pump.setConnected(true)
        pump.sendPending()
        assertEquals(listOf(neutral, neutral), sent)
    }

    @Test
    fun unchangedReportsAreSentOnce() {
        pump.setConnected(true)
        repeat(3) {
            pump.submit(pressed.copyOf())
            pump.sendPending()
        }
        assertEquals(listOf(pressed.toList()), sent)
    }

    @Test
    fun refusedReportIsRetried() {
        pump.setConnected(true)
        accepts = false
        pump.sendPending()
        accepts = true
        pump.sendPending()
        assertEquals(listOf(neutral), sent)
    }
}
