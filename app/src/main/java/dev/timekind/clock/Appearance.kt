package dev.timekind.clock

import android.content.Context
import android.os.UserManager
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

internal enum class TimekindPalette(val key: String, val label: String) {
    System("system", "System"),
    Moss("moss", "Moss"),
    Violet("violet", "Violet");

    companion object {
        fun fromKey(key: String?): TimekindPalette = entries.firstOrNull { it.key == key } ?: System
    }
}

internal data class TimekindAppearanceState(
    val palette: TimekindPalette,
    val onChange: (TimekindPalette) -> Unit,
    val colorfulFaces: Boolean = false,
    val onColorfulFacesChange: (Boolean) -> Unit = {}
)

internal val LocalTimekindAppearance = staticCompositionLocalOf {
    TimekindAppearanceState(TimekindPalette.System, onChange = {})
}

private const val PREFS = "appearance"
private const val PALETTE_KEY = "palette"

@Composable
internal fun TimekindAppearanceProvider(content: @Composable () -> Unit) {
    val context = LocalContext.current
    if (!context.getSystemService(UserManager::class.java).isUserUnlocked) {
        content()
        return
    }
    val preferences = remember(context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
    var palette by remember(preferences) {
        mutableStateOf(TimekindPalette.fromKey(preferences.getString(PALETTE_KEY, null)))
    }
    var colorfulFaces by remember(preferences) {
        mutableStateOf(preferences.getBoolean("colorful_faces", false))
    }
    val state = remember(preferences, palette, colorfulFaces) {
        TimekindAppearanceState(
            palette = palette,
            onChange = { chosen ->
                palette = chosen
                preferences.edit().putString(PALETTE_KEY, chosen.key).apply()
            },
            colorfulFaces = colorfulFaces,
            onColorfulFacesChange = { enabled ->
                colorfulFaces = enabled
                preferences.edit().putBoolean("colorful_faces", enabled).apply()
            }
        )
    }
    CompositionLocalProvider(LocalTimekindAppearance provides state, content = content)
}

internal fun appearanceScheme(palette: TimekindPalette, dark: Boolean): ColorScheme? = when (palette) {
    TimekindPalette.System -> null
    TimekindPalette.Moss -> if (dark) mossDark else mossLight
    TimekindPalette.Violet -> if (dark) violetDark else violetLight
}

// HCT tonal-spot schemes from fixed seeds; outline is retoned so every control boundary keeps 4.5:1.
private val mossLight: ColorScheme by lazy {
    lightColorScheme(
        primary = Color(0xFF556344), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD9E8C1), onPrimaryContainer = Color(0xFF3E4B2E),
        inversePrimary = Color(0xFFBDCCA6),
        secondary = Color(0xFF5C6051), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE1E4D1), onSecondaryContainer = Color(0xFF44483A),
        tertiary = Color(0xFF825513), onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDDB8), onTertiaryContainer = Color(0xFF653E00),
        background = Color(0xFFFBF9F3), onBackground = Color(0xFF1B1C19),
        surface = Color(0xFFFBF9F3), onSurface = Color(0xFF1B1C19),
        surfaceVariant = Color(0xFFE1E4D5), onSurfaceVariant = Color(0xFF45483D),
        surfaceTint = Color(0xFF556344),
        inverseSurface = Color(0xFF30312D), inverseOnSurface = Color(0xFFF2F1EB),
        error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A),
        outline = Color(0xFF5C6054), outlineVariant = Color(0xFFC5C8B9), scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFBF9F3), surfaceDim = Color(0xFFDBDAD4),
        surfaceContainer = Color(0xFFF0EEE8), surfaceContainerHigh = Color(0xFFEAE8E2),
        surfaceContainerHighest = Color(0xFFE4E2DD), surfaceContainerLow = Color(0xFFF5F3EE),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        primaryFixed = Color(0xFFD9E8C1), primaryFixedDim = Color(0xFFBDCCA6),
        onPrimaryFixed = Color(0xFF141F06), onPrimaryFixedVariant = Color(0xFF3E4B2E),
        secondaryFixed = Color(0xFFE1E4D1), secondaryFixedDim = Color(0xFFC4C8B5),
        onSecondaryFixed = Color(0xFF191D11), onSecondaryFixedVariant = Color(0xFF44483A),
        tertiaryFixed = Color(0xFFFFDDB8), tertiaryFixedDim = Color(0xFFF8BB71),
        onTertiaryFixed = Color(0xFF2B1700), onTertiaryFixedVariant = Color(0xFF653E00)
    )
}

private val mossDark: ColorScheme by lazy {
    darkColorScheme(
        primary = Color(0xFFBDCCA6), onPrimary = Color(0xFF283419),
        primaryContainer = Color(0xFF3E4B2E), onPrimaryContainer = Color(0xFFD9E8C1),
        inversePrimary = Color(0xFF556344),
        secondary = Color(0xFFC4C8B5), onSecondary = Color(0xFF2E3225),
        secondaryContainer = Color(0xFF44483A), onSecondaryContainer = Color(0xFFE1E4D1),
        tertiary = Color(0xFFF8BB71), onTertiary = Color(0xFF472A00),
        tertiaryContainer = Color(0xFF653E00), onTertiaryContainer = Color(0xFFFFDDB8),
        background = Color(0xFF131411), onBackground = Color(0xFFE4E2DD),
        surface = Color(0xFF131411), onSurface = Color(0xFFE4E2DD),
        surfaceVariant = Color(0xFF45483D), onSurfaceVariant = Color(0xFFC5C8B9),
        surfaceTint = Color(0xFFBDCCA6),
        inverseSurface = Color(0xFFE4E2DD), inverseOnSurface = Color(0xFF30312D),
        error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFFA4A799), outlineVariant = Color(0xFF45483D), scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF393936), surfaceDim = Color(0xFF131411),
        surfaceContainer = Color(0xFF1F201D), surfaceContainerHigh = Color(0xFF2A2A27),
        surfaceContainerHighest = Color(0xFF353531), surfaceContainerLow = Color(0xFF1B1C19),
        surfaceContainerLowest = Color(0xFF0E0F0C),
        primaryFixed = Color(0xFFD9E8C1), primaryFixedDim = Color(0xFFBDCCA6),
        onPrimaryFixed = Color(0xFF141F06), onPrimaryFixedVariant = Color(0xFF3E4B2E),
        secondaryFixed = Color(0xFFE1E4D1), secondaryFixedDim = Color(0xFFC4C8B5),
        onSecondaryFixed = Color(0xFF191D11), onSecondaryFixedVariant = Color(0xFF44483A),
        tertiaryFixed = Color(0xFFFFDDB8), tertiaryFixedDim = Color(0xFFF8BB71),
        onTertiaryFixed = Color(0xFF2B1700), onTertiaryFixedVariant = Color(0xFF653E00)
    )
}

private val violetLight: ColorScheme by lazy {
    lightColorScheme(
        primary = Color(0xFF5158A1), onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE0E0FF), onPrimaryContainer = Color(0xFF393F87),
        inversePrimary = Color(0xFFBEC2FF),
        secondary = Color(0xFF5A5D72), onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDEE1F9), onSecondaryContainer = Color(0xFF424659),
        tertiary = Color(0xFF8F4D29), onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDBCB), onTertiaryContainer = Color(0xFF723614),
        background = Color(0xFFFCF8FB), onBackground = Color(0xFF1C1B1E),
        surface = Color(0xFFFCF8FB), onSurface = Color(0xFF1C1B1E),
        surfaceVariant = Color(0xFFE3E1EF), onSurfaceVariant = Color(0xFF464651),
        surfaceTint = Color(0xFF5158A1),
        inverseSurface = Color(0xFF313033), inverseOnSurface = Color(0xFFF3F0F3),
        error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A),
        outline = Color(0xFF5D5D69), outlineVariant = Color(0xFFC7C5D3), scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFCF8FB), surfaceDim = Color(0xFFDCD9DC),
        surfaceContainer = Color(0xFFF0EDF0), surfaceContainerHigh = Color(0xFFEBE7EA),
        surfaceContainerHighest = Color(0xFFE5E1E5), surfaceContainerLow = Color(0xFFF6F2F6),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        primaryFixed = Color(0xFFE0E0FF), primaryFixedDim = Color(0xFFBEC2FF),
        onPrimaryFixed = Color(0xFF080E5B), onPrimaryFixedVariant = Color(0xFF393F87),
        secondaryFixed = Color(0xFFDEE1F9), secondaryFixedDim = Color(0xFFC2C5DD),
        onSecondaryFixed = Color(0xFF171B2C), onSecondaryFixedVariant = Color(0xFF424659),
        tertiaryFixed = Color(0xFFFFDBCB), tertiaryFixedDim = Color(0xFFFFB692),
        onTertiaryFixed = Color(0xFF341100), onTertiaryFixedVariant = Color(0xFF723614)
    )
}

private val violetDark: ColorScheme by lazy {
    darkColorScheme(
        primary = Color(0xFFBEC2FF), onPrimary = Color(0xFF212870),
        primaryContainer = Color(0xFF393F87), onPrimaryContainer = Color(0xFFE0E0FF),
        inversePrimary = Color(0xFF5158A1),
        secondary = Color(0xFFC2C5DD), onSecondary = Color(0xFF2C2F42),
        secondaryContainer = Color(0xFF424659), onSecondaryContainer = Color(0xFFDEE1F9),
        tertiary = Color(0xFFFFB692), onTertiary = Color(0xFF552001),
        tertiaryContainer = Color(0xFF723614), onTertiaryContainer = Color(0xFFFFDBCB),
        background = Color(0xFF131315), onBackground = Color(0xFFE5E1E5),
        surface = Color(0xFF131315), onSurface = Color(0xFFE5E1E5),
        surfaceVariant = Color(0xFF464651), onSurfaceVariant = Color(0xFFC7C5D3),
        surfaceTint = Color(0xFFBEC2FF),
        inverseSurface = Color(0xFFE5E1E5), inverseOnSurface = Color(0xFF313033),
        error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFFA6A4B2), outlineVariant = Color(0xFF464651), scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF39393B), surfaceDim = Color(0xFF131315),
        surfaceContainer = Color(0xFF201F22), surfaceContainerHigh = Color(0xFF2A2A2C),
        surfaceContainerHighest = Color(0xFF353437), surfaceContainerLow = Color(0xFF1C1B1E),
        surfaceContainerLowest = Color(0xFF0E0E10),
        primaryFixed = Color(0xFFE0E0FF), primaryFixedDim = Color(0xFFBEC2FF),
        onPrimaryFixed = Color(0xFF080E5B), onPrimaryFixedVariant = Color(0xFF393F87),
        secondaryFixed = Color(0xFFDEE1F9), secondaryFixedDim = Color(0xFFC2C5DD),
        onSecondaryFixed = Color(0xFF171B2C), onSecondaryFixedVariant = Color(0xFF424659),
        tertiaryFixed = Color(0xFFFFDBCB), tertiaryFixedDim = Color(0xFFFFB692),
        onTertiaryFixed = Color(0xFF341100), onTertiaryFixedVariant = Color(0xFF723614)
    )
}
