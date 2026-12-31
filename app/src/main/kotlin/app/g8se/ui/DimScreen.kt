package app.g8se.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.g8se.R
import kotlinx.coroutines.delay
import kotlin.random.Random

private const val HINT_MS = 4000L
private const val MOVE_MS = 60_000L

@Composable
fun DimScreen(
    battery: Battery?,
    setDimmed: (Boolean) -> Unit,
    onExit: () -> Unit,
) {
    var hint by remember { mutableStateOf(true) }
    var position by remember { mutableStateOf(randomPosition()) }
    LaunchedEffect(Unit) {
        delay(HINT_MS)
        hint = false
        while (true) {
            delay(MOVE_MS)
            position = randomPosition()
        }
    }
    DisposableEffect(Unit) {
        setDimmed(true)
        onDispose { setDimmed(false) }
    }
    BackHandler(onBack = onExit)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(interactionSource = null, indication = null, onClickLabel = "Show the interface", onClick = onExit),
        Alignment.Center,
    ) {
        if (hint) {
            Text("The controller stays on. Tap the screen to come back.", color = Palette.muted, fontSize = 17.sp)
        } else {
            Row(
                Modifier.align(position).padding(32.dp),
                Arrangement.spacedBy(12.dp),
                Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(R.drawable.ic_gamepad),
                    contentDescription = "Controller on",
                    modifier = Modifier.size(28.dp),
                    tint = Palette.sky.copy(alpha = 0.35f),
                )
                if (battery != null) {
                    BatteryLabel(battery, (if (battery.low) Palette.warning else Palette.sky).copy(alpha = 0.35f))
                }
            }
        }
    }
}

private fun randomPosition() = BiasAlignment(Random.nextFloat() * 2 - 1, Random.nextFloat() * 2 - 1)
