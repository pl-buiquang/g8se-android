package app.g8se

import kotlin.concurrent.thread

class ReportPump(private val send: (id: Int, payload: ByteArray) -> Boolean) {
    private val lock = Object()
    private val latest = sortedMapOf(GamepadReport.ID to GamepadReport.of())
    private val sent = mutableMapOf<Int, ByteArray>()
    private var connected = false
    private var worker: Thread? = null

    fun start() {
        worker =
            thread(name = "report-pump") {
                try {
                    while (true) {
                        synchronized(lock) {
                            while (pending().isEmpty()) lock.wait()
                        }
                        sendChanges()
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
            sent.clear()
            lock.notifyAll()
        }

    fun submit(
        id: Int,
        payload: ByteArray,
    ) = synchronized(lock) {
        latest[id] = payload
        lock.notifyAll()
    }

    fun releaseAll() {
        submit(GamepadReport.ID, GamepadReport.of())
        submit(GamepadReport.CONSUMER_ID, byteArrayOf(0))
    }

    fun current(id: Int): ByteArray? = synchronized(lock) { latest[id] }

    internal fun sendChanges() {
        val changes = synchronized(lock) { pending() }
        for ((id, payload) in changes) {
            if (!send(id, payload)) return
            synchronized(lock) { sent[id] = payload }
        }
    }

    private fun pending(): Map<Int, ByteArray> =
        if (connected) latest.filter { (id, payload) -> !payload.contentEquals(sent[id]) } else emptyMap()

    private companion object {
        const val SEND_PERIOD_MS = 8L
    }
}
