package app.g8se

import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.hardware.usb.UsbRequest
import java.nio.ByteBuffer
import java.util.concurrent.TimeoutException
import kotlin.concurrent.thread

class UsbGamepad(
    private val manager: UsbManager,
    private val onReport: (id: Int, payload: ByteArray) -> Unit,
    private val onClosed: () -> Unit,
    private val onReleased: (released: Boolean) -> Unit,
) {
    private class Session {
        @Volatile
        var active = true
    }

    @Volatile
    private var session: Session? = null

    val isOpen get() = session != null

    fun open(device: UsbDevice): Boolean {
        val connection = manager.openDevice(device) ?: return false
        val gamepad = device.getInterface(0)
        val input = gamepad.getEndpoint(0)
        val request = UsbRequest()
        if (!connection.claimInterface(gamepad, true) || !request.initialize(connection, input)) {
            connection.close()
            return false
        }
        val current = Session()
        session = current
        thread(name = "usb-gamepad") {
            val buffer = ByteBuffer.allocate(input.maxPacketSize)
            var queued = false
            while (current.active) {
                if (!queued) {
                    buffer.clear()
                    if (!request.queue(buffer)) break
                    queued = true
                }
                try {
                    connection.requestWait(WAIT_MS) ?: break
                } catch (_: TimeoutException) {
                    continue
                }
                queued = false
                buffer.flip()
                if (!buffer.hasRemaining() || !current.active) continue
                val id = buffer.get().toInt()
                onReport(id, ByteArray(buffer.remaining()).also(buffer::get))
            }
            request.close()
            val released = connection.releaseInterface(gamepad)
            connection.close()
            if (!current.active) {
                onReleased(released)
            } else {
                session = null
                onClosed()
            }
        }
        return true
    }

    fun close() {
        session?.active = false
        session = null
    }

    companion object {
        const val VENDOR_ID = 0x3537
        const val PRODUCT_ID = 0x1138
        private const val WAIT_MS = 200L
    }
}
