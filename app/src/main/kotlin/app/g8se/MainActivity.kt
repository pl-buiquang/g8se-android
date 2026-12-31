package app.g8se

import android.Manifest.permission.BLUETOOTH_ADVERTISE
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

@SuppressLint("MissingPermission", "SetTextI18n")
class MainActivity : Activity() {
    private val permissions = arrayOf(BLUETOOTH_CONNECT, BLUETOOTH_ADVERTISE)
    private val adapter: BluetoothAdapter by lazy { getSystemService(BluetoothManager::class.java).adapter }
    private lateinit var status: TextView
    @Volatile
    private var hid: BluetoothHidDevice? = null
    @Volatile
    private var host: BluetoothDevice? = null
    private var registered = false
    private var visible = false
    private var askedFor: String? = null
    private var lastButtons = 0
    private val usbManager: UsbManager by lazy { getSystemService(UsbManager::class.java) }
    private val pump =
        ReportPump { id, payload ->
            val device = host
            device != null && hid?.sendReport(device, id, payload) == true
        }
    private val controller by lazy { UsbGamepad(usbManager, ::onUsbReport, ::onControllerClosed) }

    private val profileListener =
        object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                hid = proxy as BluetoothHidDevice
                show("HID profile available")
                register()
            }

            override fun onServiceDisconnected(profile: Int) {
                hid = null
                host = null
                pump.setConnected(false)
                registered = false
                show("HID profile lost")
            }
        }

    private val hidCallback =
        object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, isRegistered: Boolean) {
                registered = isRegistered
                show(if (isRegistered) "Registered as a gamepad" else "Not registered")
            }

            override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        host = device
                        show("Connected to ${device.name}")
                        pump.setConnected(true)
                    }
                    BluetoothProfile.STATE_CONNECTING -> show("Connecting to ${device.name}")
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        host = null
                        pump.setConnected(false)
                        show("Disconnected from ${device.name}")
                    }
                }
            }

            override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
                val report = pump.current(id.toInt())
                if (type == BluetoothHidDevice.REPORT_TYPE_INPUT && report != null) {
                    hid?.replyReport(device, type, id, report)
                } else {
                    hid?.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(buildLayout())
        pump.start()
        if (permissionsGranted()) {
            openProfile()
        } else {
            requestPermissions(permissions, 0)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, names: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, names, results)
        if (permissionsGranted()) {
            openProfile()
        } else {
            show("Nearby devices permission refused")
        }
    }

    override fun onResume() {
        super.onResume()
        visible = true
        register()
        openController()
    }

    override fun onStop() {
        super.onStop()
        visible = false
        if (registered) {
            hid?.unregisterApp()
            registered = false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        controller.close()
        pump.stop()
        hid?.let { adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, it) }
    }

    private fun permissionsGranted() = permissions.all { checkSelfPermission(it) == PERMISSION_GRANTED }

    private fun openProfile() {
        if (!adapter.isEnabled) {
            show("Bluetooth is off: turn it on and reopen the app")
        } else if (!adapter.getProfileProxy(this, profileListener, BluetoothProfile.HID_DEVICE)) {
            show("This phone does not offer the HID device profile")
        }
    }

    private fun openController() {
        if (controller.isOpen) return
        val devices = usbManager.deviceList.values
        val device = devices.find { it.vendorId == UsbGamepad.VENDOR_ID && it.productId == UsbGamepad.PRODUCT_ID }
        if (device == null) {
            devices.forEach { show("Unsupported USB device %04x:%04x".format(it.vendorId, it.productId)) }
        } else if (usbManager.hasPermission(device)) {
            show(if (controller.open(device)) "Controller ready" else "Opening the controller failed")
        } else if (askedFor != device.deviceName) {
            askedFor = device.deviceName
            val answer = Intent("app.g8se.USB_PERMISSION").setPackage(packageName)
            usbManager.requestPermission(device, PendingIntent.getBroadcast(this, 0, answer, PendingIntent.FLAG_IMMUTABLE))
        }
    }

    private fun onUsbReport(
        id: Int,
        payload: ByteArray,
    ) {
        if (id == GamepadReport.ID && payload.size == GamepadReport.SIZE) {
            val buttons = (payload[5].toInt() and 0xFF) or ((payload[6].toInt() and 0xFF) shl 8)
            if (buttons != lastButtons) {
                lastButtons = buttons
                Log.i("g8se", "usb buttons=0x%04x".format(buttons))
            }
            pump.submit(id, payload)
        } else if (id == GamepadReport.CONSUMER_ID && payload.size == GamepadReport.CONSUMER_SIZE) {
            Log.i("g8se", "usb consumer=0x%02x".format(payload[0]))
            pump.submit(id, payload)
        } else {
            Log.w("g8se", "unexpected report: id=$id payload=${payload.joinToString(" ") { "%02x".format(it) }}")
        }
    }

    private fun onControllerClosed() {
        pump.releaseAll()
        runOnUiThread { show("Controller disconnected") }
    }

    private fun register() {
        val proxy = hid ?: return
        if (registered || !visible) return
        val sdp =
            BluetoothHidDeviceAppSdpSettings(
                "G8 SE Bridge",
                "Gamepad",
                "DIY",
                BluetoothHidDevice.SUBCLASS2_GAMEPAD,
                GamepadReport.descriptor,
            )
        if (!proxy.registerApp(sdp, null, null, mainExecutor, hidCallback)) {
            show("Registration refused")
        }
    }

    private fun chooseHost() {
        val proxy = hid ?: return
        val devices = adapter.bondedDevices.sortedBy { it.name }
        AlertDialog
            .Builder(this)
            .setTitle("Connect to")
            .setItems(devices.map { it.name }.toTypedArray()) { _, index ->
                host?.let { proxy.disconnect(it) }
                if (!proxy.connect(devices[index])) {
                    show("Connection refused")
                }
            }.show()
    }

    private fun send(pressed: Int) {
        if (host == null) show("No PC connected")
        pump.submit(GamepadReport.ID, GamepadReport.of(pressed))
    }

    private fun show(message: String) {
        Log.i("g8se", message)
        status.text = "$message\n${status.text}".lines().take(12).joinToString("\n")
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildLayout(): LinearLayout {
        status = TextView(this).apply { textSize = 18f }
        val pair =
            Button(this).apply {
                text = "Make visible to the PC"
                setOnClickListener {
                    if (permissionsGranted()) {
                        startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE))
                    }
                }
            }
        val connect =
            Button(this).apply {
                text = "Connect to…"
                setOnClickListener { chooseHost() }
            }
        val delay =
            Button(this).apply {
                text = "Delay test"
                setOnClickListener {
                    val device = host
                    val proxy = hid
                    if (device == null || proxy == null) {
                        show("No PC connected")
                    } else {
                        DelayTest.run { proxy.sendReport(device, GamepadReport.ID, it) }
                    }
                }
            }
        val a =
            Button(this).apply {
                text = "A"
                textSize = 48f
                setOnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> send(GamepadReport.BUTTON_A)
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> send(0)
                    }
                    false
                }
            }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(pair)
            addView(connect)
            addView(delay)
            addView(a, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            addView(status, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
    }
}
