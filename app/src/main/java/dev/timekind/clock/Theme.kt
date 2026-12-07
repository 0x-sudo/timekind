package dev.timekind.clock

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TimekindTheme(content: @Composable () -> Unit) = TimekindAppearanceProvider {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val palette = LocalTimekindAppearance.current.palette
    val scheme = remember(context, dark, palette) {
        appearanceScheme(palette, dark) ?: systemTimekindScheme(context, dark)
    }
    val typography = remember {
        val base = Typography()
        base.copy(
            displayLarge = base.displayLarge.timekind(FontWeight.Bold, 90f, numeric = true),
            displayMedium = base.displayMedium.timekind(FontWeight.Bold, 90f, numeric = true),
            displaySmall = base.displaySmall.timekind(FontWeight.Bold, 90f, numeric = true),
            headlineLarge = base.headlineLarge.timekind(FontWeight.Bold, 60f),
            headlineMedium = base.headlineMedium.timekind(FontWeight.Bold, 60f),
            headlineSmall = base.headlineSmall.timekind(FontWeight.Bold, 60f),
            titleLarge = base.titleLarge.timekind(),
            titleMedium = base.titleMedium.timekind(),
            titleSmall = base.titleSmall.timekind(),
            bodyLarge = base.bodyLarge.timekind(),
            bodyMedium = base.bodyMedium.timekind(),
            bodySmall = base.bodySmall.timekind(),
            labelLarge = base.labelLarge.timekind(),
            labelMedium = base.labelMedium.timekind(),
            labelSmall = base.labelSmall.timekind(),
            displayLargeEmphasized = base.displayLarge.timekind(FontWeight.ExtraBold, 100f, numeric = true),
            displayMediumEmphasized = base.displayMedium.timekind(FontWeight.ExtraBold, 100f, numeric = true),
            displaySmallEmphasized = base.displaySmall.timekind(FontWeight.ExtraBold, 100f, numeric = true),
            headlineLargeEmphasized = base.headlineLarge.timekind(FontWeight.Bold, 100f),
            headlineMediumEmphasized = base.headlineMedium.timekind(FontWeight.Bold, 100f),
            headlineSmallEmphasized = base.headlineSmall.timekind(FontWeight.Bold, 100f),
            titleLargeEmphasized = base.titleLarge.timekind(FontWeight.SemiBold, 100f),
            titleMediumEmphasized = base.titleMedium.timekind(FontWeight.SemiBold, 100f),
            titleSmallEmphasized = base.titleSmall.timekind(FontWeight.SemiBold, 100f),
            bodyLargeEmphasized = base.bodyLarge.timekind(FontWeight.Medium, 100f),
            bodyMediumEmphasized = base.bodyMedium.timekind(FontWeight.Medium, 100f),
            bodySmallEmphasized = base.bodySmall.timekind(FontWeight.Medium, 100f),
            labelLargeEmphasized = base.labelLarge.timekind(FontWeight.Medium, 100f),
            labelMediumEmphasized = base.labelMedium.timekind(FontWeight.Medium, 100f),
            labelSmallEmphasized = base.labelSmall.timekind(FontWeight.Medium, 100f)
        )
    }
    MaterialExpressiveTheme(scheme, MotionScheme.expressive(), typography = typography, content = content)
}

internal fun systemTimekindScheme(context: Context, dark: Boolean) =
    when {
        Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(context)
        Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = Color(0xFFABC8FF), onPrimary = Color(0xFF102F5D),
            primaryContainer = Color(0xFF294775), onPrimaryContainer = Color(0xFFD7E3FF),
            secondaryContainer = Color(0xFF3B475D), onSecondaryContainer = Color(0xFFD9E3FA),
            tertiaryContainer = Color(0xFF543F62), onTertiaryContainer = Color(0xFFF2DAFF)
        )
        else -> lightColorScheme(
            primary = Color(0xFF385A8D), onPrimary = Color.White,
            primaryContainer = Color(0xFFD7E3FF), onPrimaryContainer = Color(0xFF001B3F),
            secondaryContainer = Color(0xFFD9E3FA), onSecondaryContainer = Color(0xFF151F31),
            tertiaryContainer = Color(0xFFF2DAFF), onTertiaryContainer = Color(0xFF281433)
        )
    }

private fun TextStyle.timekind(
    weight: FontWeight = fontWeight ?: FontWeight.Normal,
    roundness: Float = 25f,
    numeric: Boolean = false
): TextStyle {
    val family = FontFamily(
        Font(
            R.font.timekind_flex,
            weight = weight,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight.weight),
                FontVariation.width(if (numeric) 108f else 100f),
                FontVariation.Setting("opsz", fontSize.value.coerceIn(12f, 74f)),
                FontVariation.Setting("ROND", roundness)
            )
        )
    )
    return copy(
        fontFamily = family,
        fontWeight = weight,
        fontFeatureSettings = if (numeric) "tnum" else fontFeatureSettings
    )
}

internal fun TextStyle.instrumentDigits(size: TextUnit = 64.sp): TextStyle =
    copy(fontSize = size, lineHeight = (size.value * 1.05f).sp)
        .timekind(FontWeight(850), roundness = 100f, numeric = true)
