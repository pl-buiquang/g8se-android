package app.g8se.ui

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.g8se.Bridge
import app.g8se.BridgeState
import app.g8se.ControllerStatus
import app.g8se.GamepadState
import app.g8se.HostStatus
import app.g8se.LogEntry
import app.g8se.LogLevel
import app.g8se.toHex
import kotlinx.coroutines.delay

class BridgeActions(
    val enableBluetooth: () -> Unit,
    val makeVisible: () -> Unit,
    val openPermissions: () -> Unit,
    val shareLog: () -> Unit,
    val setDimmed: (Boolean) -> Unit,
    val useOnPhone: () -> Unit,
)

private enum class Tab(
    val label: String,
) {
    CONTROLLER("Controller"),
    LOG("Log"),
    DEBUG("Debug"),
}

@Composable
fun BridgeScreen(
    bridge: Bridge,
    allowed: Boolean,
    actions: BridgeActions,
) = BridgeTheme {
    val state by bridge.state.collectAsState()
    var debug by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(Tab.CONTROLLER) }
    var choosing by remember { mutableStateOf(false) }
    var dimmed by remember { mutableStateOf(false) }
    val battery = rememberBattery()
    val playable = state.host is HostStatus.Connected && state.controller == ControllerStatus.Ready
    LaunchedEffect(playable) {
        if (!playable) dimmed = false
    }
    val view = LocalView.current
    LaunchedEffect(playable) { view.keepScreenOn = playable }
    if (dimmed && playable) {
        DimScreen(battery, actions.setDimmed) { dimmed = false }
        return@BridgeTheme
    }
    val tab = if (selected == Tab.DEBUG && !debug) Tab.CONTROLLER else selected

    val connection: @Composable (Modifier) -> Unit = { modifier ->
        ConnectionPanel(state, battery, allowed, debug, { debug = it }, { choosing = true }, { dimmed = true }, bridge, actions, modifier)
    }
    val details: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, Arrangement.spacedBy(12.dp)) {
            Tabs(tab, debug) { selected = it }
            Box(Modifier.weight(1f).fillMaxWidth().glass()) {
                when (tab) {
                    Tab.CONTROLLER -> LiveGamepad(bridge)
                    Tab.LOG -> LogPanel(bridge, debug, actions.shareLog)
                    Tab.DEBUG -> DebugPanel(bridge, state)
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().nightSky().safeDrawingPadding().padding(16.dp)) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp)) {
                connection(Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()))
                details(Modifier.weight(0.58f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp)) {
                connection(Modifier.fillMaxWidth())
                details(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }

    if (choosing) {
        DeviceSheet(
            devices = remember { bridge.pairedDevices() },
            onDismiss = { choosing = false },
            onMakeVisible = actions.makeVisible,
            onChoose = bridge::connect,
        )
    }
}

@Composable
private fun ConnectionPanel(
    state: BridgeState,
    battery: Battery?,
    allowed: Boolean,
    debug: Boolean,
    onDebugChange: (Boolean) -> Unit,
    onChoose: () -> Unit,
    onDim: () -> Unit,
    bridge: Bridge,
    actions: BridgeActions,
    modifier: Modifier,
) {
    Column(modifier, Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "G8 SE Bridge",
                Modifier.weight(1f),
                color = Palette.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            if (battery != null) {
                BatteryLabel(
                    battery,
                    if (battery.low) Palette.warning else Palette.muted,
                    Modifier.padding(end = 12.dp),
                )
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .toggleable(debug, role = Role.Switch, onValueChange = onDebugChange)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 4.dp),
                Arrangement.spacedBy(8.dp),
                Alignment.CenterVertically,
            ) {
                Text("Debug", color = Palette.muted, fontSize = 14.sp)
                Switch(
                    debug,
                    null,
                    colors =
                        SwitchDefaults.colors(
                            checkedTrackColor = Palette.azure,
                            checkedThumbColor = Color.White,
                            uncheckedTrackColor = Color.White.copy(alpha = 0.08f),
                            uncheckedBorderColor = Color.White.copy(alpha = 0.3f),
                            uncheckedThumbColor = Palette.muted,
                        ),
                )
            }
        }
        Column(Modifier.fillMaxWidth().glass().padding(16.dp), Arrangement.spacedBy(14.dp)) {
            ControllerRow(state.controller)
            HostRow(state, allowed)
        }
        val host = state.host
        if (host is HostStatus.Connected && !host.openedHere) {
            Hint("${host.name} opened this connection, which can make it slow. If buttons lag, disconnect the phone on that device, then connect from here.")
        }
        ConnectionButtons(state, allowed, onChoose, onDim, bridge, actions)
        if (state.controller == ControllerStatus.Ready) {
            GlassButton("Use on this phone", Modifier.fillMaxWidth(), onClick = actions.useOnPhone)
        }
    }
}

@Composable
private fun ControllerRow(status: ControllerStatus) {
    val (color, detail) =
        when (status) {
            ControllerStatus.Ready -> Palette.good to "Connected by USB"
            ControllerStatus.Absent -> Palette.muted to "Plug it into the phone"
            ControllerStatus.Failed -> Palette.warning to "Could not open it. Unplug it and plug it back in."
            is ControllerStatus.Unsupported ->
                Palette.warning to "Wrong mode (${status.id}). Hold View + Menu for 2 s until the light is dark blue, then replug."
        }
    StatusRow("Controller", detail, color)
}

@Composable
private fun HostRow(
    state: BridgeState,
    allowed: Boolean,
) {
    val host = state.host
    val (color, detail) =
        when {
            !allowed -> Palette.warning to "Needs the Nearby devices permission"
            !state.bluetoothOn -> Palette.warning to "Bluetooth is off"
            !state.hidSupported -> Palette.warning to "This phone cannot act as a Bluetooth gamepad"
            host is HostStatus.Connected -> Palette.good to "Connected by Bluetooth"
            host is HostStatus.Connecting -> Palette.sky to "Connecting…"
            state.registered -> Palette.muted to "Ready to connect"
            else -> Palette.muted to "Starting Bluetooth…"
        }
    val name =
        when (host) {
            is HostStatus.Connected -> host.name
            is HostStatus.Connecting -> host.name
            HostStatus.None -> "Computer"
        }
    StatusRow(name, detail, color)
}

@Composable
private fun StatusRow(
    title: String,
    detail: String,
    color: Color,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).background(color.copy(alpha = 0.22f), CircleShape), Alignment.Center) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
        }
        Column {
            Text(title, color = Palette.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Palette.muted, fontSize = 14.sp)
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.warning.copy(alpha = 0.14f))
            .padding(12.dp),
        color = Palette.warning,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )
}

@Composable
private fun ConnectionButtons(
    state: BridgeState,
    allowed: Boolean,
    onChoose: () -> Unit,
    onDim: () -> Unit,
    bridge: Bridge,
    actions: BridgeActions,
) {
    val wide = Modifier.fillMaxWidth()
    val last = state.lastHostName
    when {
        !allowed -> GlassButton("Open permissions", wide, primary = true, onClick = actions.openPermissions)
        !state.bluetoothOn -> GlassButton("Turn on Bluetooth", wide, primary = true, onClick = actions.enableBluetooth)
        state.host is HostStatus.Connected -> {
            val ready = state.controller == ControllerStatus.Ready
            GlassButton("Dim screen and play", wide, primary = true, enabled = ready, onClick = onDim)
            GlassButton("Disconnect", wide, onClick = bridge::disconnect)
        }
        last == null -> GlassButton("Choose a device", wide, primary = true, enabled = state.registered, onClick = onChoose)
        else -> {
            val ready = state.registered && state.host == HostStatus.None
            GlassButton("Connect to $last", wide, primary = true, enabled = ready, onClick = bridge::connectLast)
            GlassButton("Other device", wide, enabled = ready, onClick = onChoose)
        }
    }
}

@Composable
private fun Tabs(
    selected: Tab,
    debug: Boolean,
    onSelect: (Tab) -> Unit,
) {
    Row(Modifier.fillMaxWidth().glass(14).padding(4.dp), Arrangement.spacedBy(4.dp)) {
        Tab.entries.filter { debug || it != Tab.DEBUG }.forEach { tab ->
            val active = tab == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) Palette.sky.copy(alpha = 0.26f) else Color.Transparent)
                    .selectable(active, role = Role.Tab) { onSelect(tab) }
                    .heightIn(min = 44.dp),
                Alignment.Center,
            ) {
                Text(
                    tab.label,
                    color = if (active) Palette.text else Palette.muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun LiveGamepad(bridge: Bridge) {
    val report by bridge.report.collectAsState()
    GamepadView({ GamepadState.decode(report) }, Modifier.fillMaxSize().padding(16.dp))
}

@Composable
private fun LogPanel(
    bridge: Bridge,
    debug: Boolean,
    onShare: () -> Unit,
) {
    val entries by bridge.log.entries.collectAsState()
    val shown = remember(entries, debug) { entries.filter { debug || it.level != LogLevel.DEBUG }.asReversed() }
    Column(Modifier.fillMaxSize().padding(12.dp), Arrangement.spacedBy(8.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(shown, key = LogEntry::id) { entry ->
                Row(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(10.dp)) {
                    Text(
                        entry.time.format(LogEntry.TIME_FORMAT),
                        color = Palette.muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        entry.message,
                        color =
                            when (entry.level) {
                                LogLevel.DEBUG -> Palette.muted
                                LogLevel.INFO -> Palette.text
                                LogLevel.WARNING -> Palette.warning
                            },
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton("Share", Modifier.weight(1f), enabled = entries.isNotEmpty(), onClick = onShare)
            GlassButton("Clear", Modifier.weight(1f), enabled = entries.isNotEmpty(), onClick = bridge.log::clear)
        }
    }
}

@Composable
private fun DebugPanel(
    bridge: Bridge,
    state: BridgeState,
) {
    val report by bridge.report.collectAsState()
    var usbRate by remember { mutableStateOf(0) }
    var sentRate by remember { mutableStateOf(0) }
    LaunchedEffect(bridge) {
        var usb = bridge.counters.usbReports.get()
        var sent = bridge.counters.sentReports.get()
        while (true) {
            delay(1000)
            val nextUsb = bridge.counters.usbReports.get()
            val nextSent = bridge.counters.sentReports.get()
            usbRate = nextUsb - usb
            sentRate = nextSent - sent
            usb = nextUsb
            sent = nextSent
        }
    }
    val connected = state.host is HostStatus.Connected
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Text(
            report.toHex(),
            color = Palette.sky,
            fontSize = 17.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.fillMaxWidth()) {
            Stat("From USB", "$usbRate/s", Modifier.weight(1f))
            Stat("Sent", "$sentRate/s", Modifier.weight(1f))
            Stat("Refused", "${bridge.counters.refusedReports.get()}", Modifier.weight(1f))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .glass(14)
                .pointerInput(bridge) {
                    detectTapGestures(
                        onPress = {
                            bridge.press(true)
                            tryAwaitRelease()
                            bridge.press(false)
                        },
                    )
                },
            Alignment.Center,
        ) {
            Text("Hold to send A", color = Palette.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        GlassButton(
            if (state.delayTestRunning) "Delay test running…" else "Send delay test",
            Modifier.fillMaxWidth(),
            enabled = connected && !state.delayTestRunning,
            onClick = bridge::runDelayTest,
        )
        Text(
            "The delay test sends 18 seconds of numbered reports for a script on the computer to time.",
            color = Palette.muted,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun Stat(
    label: String,
    value: String,
    modifier: Modifier,
) {
    Column(modifier) {
        Text(value, color = Palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Palette.muted, fontSize = 13.sp)
    }
}

@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceSheet(
    devices: List<BluetoothDevice>,
    onDismiss: () -> Unit,
    onMakeVisible: () -> Unit,
    onChoose: (BluetoothDevice) -> Unit,
) {
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Palette.navy) {
        Column(Modifier.padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            Text("Connect to", color = Palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            devices.forEach { device ->
                Text(
                    device.name ?: device.address,
                    Modifier
                        .fillMaxWidth()
                        .glass(14)
                        .clickable {
                            onChoose(device)
                            onDismiss()
                        }.padding(16.dp),
                    color = Palette.text,
                    fontSize = 16.sp,
                )
            }
            Text(
                "Not listed? Make the phone visible, then pair it from the computer's Bluetooth settings.",
                Modifier.fillMaxWidth().padding(top = 8.dp),
                color = Palette.muted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            GlassButton("Make the phone visible", Modifier.fillMaxWidth()) {
                onDismiss()
                onMakeVisible()
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
