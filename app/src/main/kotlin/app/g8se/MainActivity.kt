package app.g8se

import android.Manifest.permission.BLUETOOTH_ADVERTISE
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.POST_NOTIFICATIONS
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.g8se.ui.BridgeActions
import app.g8se.ui.BridgeScreen

@SuppressLint("MissingPermission")
class MainActivity : ComponentActivity() {
    private val permissions = arrayOf(BLUETOOTH_CONNECT, BLUETOOTH_ADVERTISE)
    private val bridge by lazy { (application as BridgeApp).bridge }
    private var allowed by mutableStateOf(false)

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        window.insetsController?.apply {
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsets.Type.systemBars())
        }
        val actions =
            BridgeActions(
                enableBluetooth = { startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                makeVisible = { startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)) },
                openPermissions = {
                    startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", packageName, null),
                        ),
                    )
                },
                shareLog = ::shareLog,
                setDimmed = ::setDimmed,
                useOnPhone = { BridgeService.stop(this) },
            )
        setContent { BridgeScreen(bridge, allowed, actions) }
        if (!permissionsGranted() || checkSelfPermission(POST_NOTIFICATIONS) != PERMISSION_GRANTED) permissionRequest.launch(permissions + POST_NOTIFICATIONS)
    }

    override fun onResume() {
        super.onResume()
        allowed = permissionsGranted()
        if (allowed) {
            bridge.onVisible()
            BridgeService.start(this)
        }
    }

    override fun onStop() {
        super.onStop()
        if (allowed) bridge.onHidden()
    }

    private fun permissionsGranted() = permissions.all { checkSelfPermission(it) == PERMISSION_GRANTED }

    private fun setDimmed(dimmed: Boolean) {
        window.attributes =
            window.attributes.apply {
                screenBrightness = if (dimmed) DIMMED_BRIGHTNESS else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
    }

    private fun shareLog() {
        val text = bridge.log.entries.value.joinToString("\n")
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, null))
    }

    private companion object {
        const val DIMMED_BRIGHTNESS = 0.01f
    }
}
