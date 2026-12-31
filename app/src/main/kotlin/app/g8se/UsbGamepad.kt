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
) {
    @Volatile
    private var running = false

    val isOpen get() = running

    fun open(device: UsbDevice): Boolean {
        val connection = manager.openDevice(device) ?: return false
        val gamepad = device.getInterface(0)
        val input = gamepad.getEndpoint(0)
        val request = UsbRequest()
        if (!connection.claimInterface(gamepad, true) || !request.initialize(connection, input)) {
            connection.close()
            return false
        }
        running = true
        thread(name = "usb-gamepad") {
            val buffer = ByteBuffer.allocate(input.maxPacketSize)
            var queued = false
            while (running) {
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
                if (!buffer.hasRemaining()) continue
                val id = buffer.get().toInt()
                onReport(id, ByteArray(buffer.remaining()).also(buffer::get))
            }
            running = false
            request.close()
            connection.close()
            onClosed()
        }
        return true
    }

    fun close() {
        running = false
    }

    companion object {
        const val VENDOR_ID = 0x3537
        const val PRODUCT_ID = 0x1138
        private const val WAIT_MS = 200L
    }
}
