package app.g8se.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Palette {
    val night = Color(0xFF0E141B)
    val navy = Color(0xFF1B2838)
    val steel = Color(0xFF2A475E)
    val sky = Color(0xFF66C0F4)
    val azure = Color(0xFF1A9FFF)
    val text = Color(0xFFE8F1F8)
    val muted = Color(0xFF9DB2C4)
    val good = Color(0xFFA4D007)
    val warning = Color(0xFFFFB84D)
}

@Composable
fun BridgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme =
            darkColorScheme(
                primary = Palette.sky,
                background = Palette.night,
                surface = Palette.navy,
                onSurface = Palette.text,
                surfaceContainerLow = Palette.navy,
            ),
        content = content,
    )
}

fun Modifier.nightSky() =
    drawBehind {
        drawRect(Brush.linearGradient(listOf(Palette.navy, Palette.night), end = Offset(size.width * 0.6f, size.height)))
        drawRect(
            Brush.radialGradient(
                listOf(Palette.azure.copy(alpha = 0.38f), Color.Transparent),
                center = Offset(size.width * 0.12f, 0f),
                radius = size.maxDimension * 0.55f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                listOf(Palette.steel.copy(alpha = 0.75f), Color.Transparent),
                center = Offset(size.width, size.height * 0.85f),
                radius = size.maxDimension * 0.5f,
            ),
        )
    }

fun Modifier.glass(radius: Int = 20): Modifier {
    val shape = RoundedCornerShape(radius.dp)
    return clip(shape)
        .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.04f))))
        .border(
            1.dp,
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.05f))),
            shape,
        )
}

@Composable
fun GlassButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val surface =
        if (primary) {
            Modifier
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF47BFFF), Color(0xFF1A6FE0))))
                .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
        } else {
            Modifier.glass(14)
        }
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .then(surface)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(PaddingValues(horizontal = 16.dp, vertical = 12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (primary) Color.White else Palette.text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            maxLines = 1,
        )
    }
}
