package app.g8se

import kotlin.concurrent.thread

class ReportPump(private val send: (ByteArray) -> Boolean) {
    private val lock = Object()
    private var latest = GamepadReport.of()
    private var sent: ByteArray? = null
    private var connected = false
    private var worker: Thread? = null

    fun start() {
        worker =
            thread(name = "report-pump") {
                try {
                    while (true) {
                        synchronized(lock) {
                            while (pending() == null) lock.wait()
                        }
                        sendPending()
                        Thread.sleep(SEND_PERIOD_MS)
                    }
                } catch (_: InterruptedException) {
                }
            }
    }

    fun stop() {
        worker?.interrupt()
    }

    fun setConnected(value: Boolean) =
        synchronized(lock) {
            connected = value
            sent = null
            lock.notifyAll()
        }

    fun submit(payload: ByteArray) =
        synchronized(lock) {
            latest = payload
            lock.notifyAll()
        }

    fun current(): ByteArray = synchronized(lock) { latest }

    internal fun sendPending() {
        val payload = synchronized(lock) { pending() } ?: return
        if (send(payload)) {
            synchronized(lock) { sent = payload }
        }
    }

    private fun pending(): ByteArray? = latest.takeIf { connected && !it.contentEquals(sent) }

    private companion object {
        const val SEND_PERIOD_MS = 8L
    }
}
