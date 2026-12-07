package dev.timekind.clock.alarm

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.timekind.clock.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow

private val bayer = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

@Composable
internal fun WakeSignal(face: Color, ink: Color, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier.fillMaxWidth().height(140.dp).drawWithCache {
            val cell = 2.dp.roundToPx().coerceAtLeast(1)
            val width = size.width / cell
            val height = size.height / cell
            val echoes = Path()
            // Ordered dither keeps the side echoes crisp and the space around the bell clear.
            for (y in 0 until height.toInt()) {
                val dy = (y - height * 0.52) / width
                for (x in 0 until width.toInt()) {
                    val dx = x / width - 0.5
                    val radius = hypot(dx + 0.19 * dy, dy * 1.5)
                    val side = (abs(dx) / radius.coerceAtLeast(0.001)).coerceAtMost(1.0)
                    val fade = minOf(1.0, (radius - 0.18) * 22, (0.60 - radius) * 9).coerceAtLeast(0.0)
                    val ridge = cos((radius - 0.22) * 68).coerceAtLeast(0.0)
                    val density = fade * side.pow(2.5) * ridge.pow(0.62)
                    if (density > (bayer[(y % 4) * 4 + x % 4] + 0.5) / 16) {
                        echoes.addRect(
                            Rect(
                                (x * cell).toFloat(), (y * cell).toFloat(),
                                ((x + 1) * cell).toFloat(), ((y + 1) * cell).toFloat(),
                            ),
                        )
                    }
                }
            }
            onDrawBehind {
                drawRect(face)
                drawPath(echoes, ink)
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.solar_bell),
            contentDescription = null,
            modifier = Modifier.size(minOf(maxWidth * 0.32f, maxHeight * 0.82f)).rotate(-16f),
            tint = ink,
        )
    }
}
