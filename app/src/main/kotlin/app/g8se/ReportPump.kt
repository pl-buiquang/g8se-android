package app.g8se

import kotlin.concurrent.thread

class ReportPump(private val send: (ByteArray) -> Boolean) {
    private val lock = Object()
    private var latest = GamepadReport.of()
    private var sent: ByteArray? = null
    private var connected = false

    fun start() {
        thread(name = "report-pump", isDaemon = true) {
            while (true) {
                synchronized(lock) {
                    while (pending() == null) lock.wait()
                }
                sendPending()
                Thread.sleep(SEND_PERIOD_MS)
            }
        }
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
