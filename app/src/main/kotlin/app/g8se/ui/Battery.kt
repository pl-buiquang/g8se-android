package app.g8se.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val LOW_PERCENT = 15

data class Battery(
    val percent: Int,
    val charging: Boolean,
) {
    val low get() = percent <= LOW_PERCENT && !charging
}

@Composable
fun rememberBattery(): Battery? {
    val context = LocalContext.current
    var battery by remember { mutableStateOf<Battery?>(null) }
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    battery = Battery(level * 100 / scale, plugged != 0)
                }
            }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return battery
}

@Composable
fun BatteryLabel(
    battery: Battery,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val text = "${battery.percent}%"
    val description = if (battery.charging) "Phone battery $text, charging" else "Phone battery $text"
    Row(
        modifier.clearAndSetSemantics { contentDescription = description },
        Arrangement.spacedBy(6.dp),
        Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(24.dp, 12.dp)) {
            val line = 1.5.dp.toPx()
            val body = Size(size.width - 3.dp.toPx(), size.height)
            val inset = line * 2
            drawRoundRect(
                color,
                Offset(line / 2, line / 2),
                Size(body.width - line, body.height - line),
                CornerRadius(3.dp.toPx()),
                Stroke(line),
            )
            drawRect(
                color,
                Offset(inset, inset),
                Size((body.width - inset * 2) * battery.percent / 100f, body.height - inset * 2),
            )
            drawRect(color, Offset(body.width + line / 2, body.height * 0.3f), Size(2.dp.toPx(), body.height * 0.4f))
        }
        Text(text, color = color, fontSize = 14.sp, maxLines = 1)
    }
}
