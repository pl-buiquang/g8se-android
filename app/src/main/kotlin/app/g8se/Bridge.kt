package app.g8se

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

sealed interface ControllerStatus {
    data object Absent : ControllerStatus

    data object Ready : ControllerStatus

    data object Failed : ControllerStatus

    data class Unsupported(
        val id: String,
    ) : ControllerStatus
}

sealed interface HostStatus {
    data object None : HostStatus

    data class Connecting(
        val name: String,
    ) : HostStatus

    data class Connected(
        val name: String,
        val openedHere: Boolean,
    ) : HostStatus
}

data class BridgeState(
    val visible: Boolean = false,
    val bluetoothOn: Boolean = true,
    val hidSupported: Boolean = true,
    val registered: Boolean = false,
    val controller: ControllerStatus = ControllerStatus.Absent,
    val host: HostStatus = HostStatus.None,
    val lastHostName: String? = null,
    val delayTestRunning: Boolean = false,
)

class Counters {
    val usbReports = AtomicInteger()
    val sentReports = AtomicInteger()
    val refusedReports = AtomicInteger()
}

@SuppressLint("MissingPermission")
class Bridge(
    private val context: Context,
) {
    val log = EventLog()
    val counters = Counters()

    private val mutableState = MutableStateFlow(BridgeState())
    val state: StateFlow<BridgeState> = mutableState

    private val mutableReport = MutableStateFlow(GamepadReport.of())
    val report: StateFlow<ByteArray> = mutableReport

    private val adapter: BluetoothAdapter = context.getSystemService(BluetoothManager::class.java).adapter
    private val usbManager = context.getSystemService(UsbManager::class.java)
    private val preferences = context.getSharedPreferences("bridge", Context.MODE_PRIVATE)

    @Volatile
    private var hid: BluetoothHidDevice? = null

    @Volatile
    private var host: BluetoothDevice? = null

    @Volatile
    private var testButtons = 0
    private var requested: BluetoothDevice? = null
    private val mainThread = Handler(Looper.getMainLooper())
    private var proxyRequested = false

    @Volatile
    private var lastInputAt = 0L
    private var askedFor: String? = null
    private var lastButtons = 0

    private val pump = ReportPump(::sendToHost)
    private val controller = UsbGamepad(usbManager, ::onUsbReport, ::onControllerClosed, ::onControllerReleased)

    private val usbReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) = refreshController(askPermission = false)
        }

    private val profileListener =
        object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(
                profile: Int,
                proxy: BluetoothProfile,
            ) {
                hid = proxy as BluetoothHidDevice
                mutableState.update { it.copy(bluetoothOn = true) }
                register()
            }

            override fun onServiceDisconnected(profile: Int) {
                hid = null
                forgetHost()
                mutableState.update { it.copy(bluetoothOn = adapter.isEnabled, registered = false) }
                log.warning("Bluetooth stopped")
            }
        }

    private val hidCallback =
        object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(
                pluggedDevice: BluetoothDevice?,
                isRegistered: Boolean,
            ) {
                mutableState.update { it.copy(registered = isRegistered) }
                log.info(if (isRegistered) "Phone registered as a gamepad" else "Gamepad registration ended")
            }

            override fun onConnectionStateChanged(
                device: BluetoothDevice,
                state: Int,
            ) = onHostChanged(device, state)

            override fun onGetReport(
                device: BluetoothDevice,
                type: Byte,
                id: Byte,
                bufferSize: Int,
            ) {
                if (type == BluetoothHidDevice.REPORT_TYPE_INPUT && id.toInt() == GamepadReport.ID) {
                    hid?.replyReport(device, type, id, pump.current())
                } else {
                    hid?.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                }
            }
        }

    init {
        val filter = IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        pump.start()
    }

    fun onVisible() {
        lastInputAt = SystemClock.elapsedRealtime()
        mutableState.update { it.copy(visible = true, bluetoothOn = adapter.isEnabled, lastHostName = lastHost()?.name) }
        if (!proxyRequested && adapter.isEnabled) {
            proxyRequested = adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
            mutableState.update { it.copy(hidSupported = proxyRequested) }
        }
        register()
        refreshController(askPermission = true)
    }

    fun onHidden() {
        mutableState.update { it.copy(visible = false) }
        log.debug("App in the background")
    }

    fun stop() {
        controller.close()
        submit(GamepadReport.of())
        if (mutableState.value.registered) hid?.unregisterApp()
        forgetHost()
        mutableState.update { it.copy(registered = false, controller = ControllerStatus.Absent) }
        log.info("Bridge stopped")
    }

    fun idleTime(): Duration = (SystemClock.elapsedRealtime() - lastInputAt).milliseconds

    fun pairedDevices(): List<BluetoothDevice> =
        adapter.bondedDevices.sortedWith(
            compareBy({ it.bluetoothClass?.majorDeviceClass != BluetoothClass.Device.Major.COMPUTER }, { it.name?.lowercase() }),
        )

    fun connect(device: BluetoothDevice) {
        val proxy = hid ?: return
        host?.let(proxy::disconnect)
        requested = device
        if (proxy.connect(device)) {
            preferences.edit().putString(LAST_HOST, device.address).apply()
            mutableState.update { it.copy(lastHostName = device.name) }
        } else {
            requested = null
            log.warning("Connection to ${device.name} refused")
        }
    }

    fun connectLast() {
        lastHost()?.let(::connect)
    }

    fun disconnect() {
        host?.let { hid?.disconnect(it) }
    }

    fun press(down: Boolean) {
        testButtons = if (down) GamepadReport.BUTTON_A else 0
        if (!controller.isOpen) submit(GamepadReport.of())
    }

    fun runDelayTest() {
        val device = host ?: return
        mutableState.update { it.copy(delayTestRunning = true) }
        val usbReports = counters.usbReports.get()
        log.info("Delay test started")
        DelayTest.run(
            onDone = {
                mutableState.update { it.copy(delayTestRunning = false) }
                log.info("Delay test finished: ${counters.usbReports.get() - usbReports} USB reports meanwhile")
            },
        ) { hid?.sendReport(device, GamepadReport.ID, it) == true }
    }

    private fun lastHost(): BluetoothDevice? {
        val address = preferences.getString(LAST_HOST, null) ?: return null
        return adapter.bondedDevices.find { it.address == address }
    }

    private fun register() {
        val proxy = hid ?: return
        if (mutableState.value.registered || !mutableState.value.visible) return
        val sdp =
            BluetoothHidDeviceAppSdpSettings(
                "G8 SE Bridge",
                "Gamepad",
                "DIY",
                BluetoothHidDevice.SUBCLASS2_GAMEPAD,
                GamepadReport.descriptor,
            )
        if (!proxy.registerApp(sdp, null, null, context.mainExecutor, hidCallback)) {
            mainThread.postDelayed(::warnIfNotRegistered, REGISTRATION_GRACE_MS)
        }
    }

    private fun warnIfNotRegistered() {
        val current = mutableState.value
        if (current.visible && !current.registered) log.warning("Gamepad registration refused")
    }

    private fun onHostChanged(
        device: BluetoothDevice,
        state: Int,
    ) {
        val name = device.name ?: device.address
        when (state) {
            BluetoothProfile.STATE_CONNECTING -> {
                mutableState.update { it.copy(host = HostStatus.Connecting(name)) }
                log.info("Connecting to $name")
            }
            BluetoothProfile.STATE_CONNECTED -> {
                host = device
                pump.setConnected(true)
                mutableState.update { it.copy(host = HostStatus.Connected(name, openedHere = device == requested)) }
                log.info("Connected to $name")
            }
            BluetoothProfile.STATE_DISCONNECTED -> {
                if (host == null || host == device) forgetHost()
                log.info("Disconnected from $name")
            }
        }
    }

    private fun forgetHost() {
        host = null
        requested = null
        pump.setConnected(false)
        mutableState.update { it.copy(host = HostStatus.None) }
    }

    private fun sendToHost(payload: ByteArray): Boolean {
        val device = host ?: return false
        val accepted = hid?.sendReport(device, GamepadReport.ID, payload) == true
        (if (accepted) counters.sentReports else counters.refusedReports).incrementAndGet()
        return accepted
    }

    private fun refreshController(askPermission: Boolean) {
        if (controller.isOpen) return
        val devices = usbManager.deviceList.values
        val device = devices.find { it.vendorId == UsbGamepad.VENDOR_ID && it.productId == UsbGamepad.PRODUCT_ID }
        if (device == null) {
            val other = devices.firstOrNull()?.let { "%04x:%04x".format(it.vendorId, it.productId) }
            setController(if (other == null) ControllerStatus.Absent else ControllerStatus.Unsupported(other))
        } else if (usbManager.hasPermission(device)) {
            setController(if (controller.open(device)) ControllerStatus.Ready else ControllerStatus.Failed)
        } else if (askPermission && askedFor != device.deviceName) {
            askedFor = device.deviceName
            val answer = Intent("app.g8se.USB_PERMISSION").setPackage(context.packageName)
            usbManager.requestPermission(
                device,
                PendingIntent.getBroadcast(context, 0, answer, PendingIntent.FLAG_IMMUTABLE),
            )
        }
    }

    private fun setController(status: ControllerStatus) {
        if (mutableState.value.controller == status) return
        mutableState.update { it.copy(controller = status) }
        when (status) {
            ControllerStatus.Absent -> log.info("Controller unplugged")
            ControllerStatus.Ready -> log.info("Controller ready")
            ControllerStatus.Failed -> log.warning("Opening the controller failed")
            is ControllerStatus.Unsupported -> log.warning("Unsupported USB device ${status.id}")
        }
    }

    private fun onUsbReport(
        id: Int,
        payload: ByteArray,
    ) {
        counters.usbReports.incrementAndGet()
        if (id == GamepadReport.ID && payload.size == GamepadReport.SIZE) {
            submit(payload)
        } else if (id == GamepadReport.MEDIA_KEYS_ID) {
            log.debug("Media keys ignored: ${payload.toHex()}")
        } else {
            log.warning("Unexpected report $id: ${payload.toHex()}")
        }
    }

    private fun submit(controllerPayload: ByteArray) {
        val payload = GamepadReport.withButtons(controllerPayload, testButtons)
        val state = GamepadState.decode(payload)
        if (state.buttons != lastButtons) {
            lastButtons = state.buttons
            val pressed = GamepadButton.entries.filter(state::isPressed).joinToString(" ") { it.label }
            log.debug("Buttons 0x%04x %s".format(state.buttons, pressed).trim())
        }
        if (!payload.contentEquals(mutableReport.value)) lastInputAt = SystemClock.elapsedRealtime()
        mutableReport.value = payload
        pump.submit(payload)
    }

    private fun onControllerClosed() {
        submit(GamepadReport.of())
        setController(ControllerStatus.Absent)
    }

    private fun onControllerReleased(released: Boolean) {
        if (released) {
            log.info("Controller given back to the phone")
        } else {
            log.warning("Giving the controller back failed: unplug it and plug it back in")
        }
    }

    private companion object {
        const val LAST_HOST = "last-host"
        const val REGISTRATION_GRACE_MS = 3000L
    }
}

fun ByteArray.toHex() = joinToString(" ") { "%02x".format(it) }
