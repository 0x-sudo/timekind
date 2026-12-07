package dev.timekind.clock

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal enum class InstrumentTone(
    val light: Pair<Color, Color>,
    val dark: Pair<Color, Color>,
) {
    Day(Color(0xFFDAEFFF) to Color(0xFF12344D), Color(0xFF183C58) to Color(0xFFDCEEFF)),
    Night(Color(0xFFE8E4FF) to Color(0xFF31294F), Color(0xFF2E294B) to Color(0xFFF0E9FF)),
    Alarm(Color(0xFFFFE6CA) to Color(0xFF502C12), Color(0xFF542E21) to Color(0xFFFFE8D1)),
    Timer(Color(0xFFCDEEE8) to Color(0xFF123E36), Color(0xFF124139) to Color(0xFFCBF2E6)),
    Stopwatch(Color(0xFFECDDFF) to Color(0xFF3F2258), Color(0xFF432B5E) to Color(0xFFF1DFFF)),
}

@Composable
internal fun instrumentFace(
    tone: InstrumentTone,
    fallbackContainer: Color,
    fallbackContent: Color,
): Pair<Color, Color> {
    val appearance = LocalTimekindAppearance.current
    if (appearance.palette != TimekindPalette.System || !appearance.colorfulFaces) {
        return fallbackContainer to fallbackContent
    }
    return if (isSystemInDarkTheme()) tone.dark else tone.light
}