package app.g8se.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private const val HINT_MS = 4000L

@Composable
fun DimScreen(
    setDimmed: (Boolean) -> Unit,
    onExit: () -> Unit,
) {
    var hint by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(HINT_MS)
        hint = false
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
        if (hint) Text("The controller stays on. Tap the screen to come back.", color = Palette.muted, fontSize = 17.sp)
    }
}
