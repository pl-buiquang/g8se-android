package app.g8se

import android.util.Log
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.locks.LockSupport
import kotlin.concurrent.thread

object DelayTest {
    private const val PRESSES = 12
    private const val PRESS_PERIOD_MS = 700L
    private const val STREAM_REPORTS = 1250
    private const val STREAM_PERIOD_NS = 8_000_000L

    fun run(
        onDone: () -> Unit,
        send: (ByteArray) -> Boolean,
    ) {
        thread(name = "delay-test") {
            repeat(PRESSES) { index ->
                timed("press", index, send, GamepadReport.of(buttons = (index + 1) % 2))
                Thread.sleep(PRESS_PERIOD_MS)
            }
            val start = System.nanoTime()
            repeat(STREAM_REPORTS) { index ->
                LockSupport.parkNanos(start + index * STREAM_PERIOD_NS - System.nanoTime())
                timed("stream", index, send, GamepadReport.of(x = index % 256))
            }
            send(GamepadReport.of())
            onDone()
        }
    }

    private fun timed(phase: String, index: Int, send: (ByteArray) -> Boolean, report: ByteArray) {
        val sentAt = ChronoUnit.MICROS.between(Instant.EPOCH, Instant.now())
        val accepted = send(report)
        Log.i("g8sedelay", "$phase $index $sentAt $accepted")
    }
}
