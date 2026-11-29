package app.indexlauncher.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import app.indexlauncher.R
import app.indexlauncher.model.TypographySettings

internal data class AlloTypography(val material: Typography, val alphabetBubble: TextStyle)

internal val LocalAlphabetBubbleStyle = staticCompositionLocalOf {
    TextStyle(fontSize = 36.sp, fontWeight = FontWeight.Bold)
}

/** Build once per profile/density, never per app row. Explicit axes avoid synthetic bold. */
@OptIn(ExperimentalTextApi::class)
internal fun alloTypography(settings: TypographySettings, density: Density): AlloTypography {
    val baseline = Typography(
        headlineSmall = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    )
    val families = mutableMapOf<Pair<Int, Float>, FontFamily>()
    fun apply(style: TextStyle): TextStyle {
        val weight = settings.weightFor(style.fontWeight?.weight ?: 400)
        // toDp includes modern Android's nonlinear sp scaling, without physical pixel density.
        val opticalSize = settings.opticalSizeFor(with(density) { style.fontSize.toDp().value })
        val family = families.getOrPut(weight to opticalSize) {
            FontFamily(
                Font(
                    resId = R.font.allo_variable,
                    weight = FontWeight(weight),
                    variationSettings = FontVariation.Settings(
                        FontVariation.weight(weight),
                        FontVariation.Setting("ROND", settings.roundness.toFloat()),
                        // Manual values are literal axis units and must not scale with accessibility size.
                        FontVariation.Setting("opsz", opticalSize),
                    ),
                ),
            )
        }
        return style.copy(fontFamily = family, fontWeight = FontWeight(weight), fontSynthesis = FontSynthesis.None)
    }
    return AlloTypography(
        material = Typography(
            displayLarge = apply(baseline.displayLarge),
            displayMedium = apply(baseline.displayMedium),
            displaySmall = apply(baseline.displaySmall),
            headlineLarge = apply(baseline.headlineLarge),
            headlineMedium = apply(baseline.headlineMedium),
            headlineSmall = apply(baseline.headlineSmall),
            titleLarge = apply(baseline.titleLarge),
            titleMedium = apply(baseline.titleMedium),
            titleSmall = apply(baseline.titleSmall),
            bodyLarge = apply(baseline.bodyLarge),
            bodyMedium = apply(baseline.bodyMedium),
            bodySmall = apply(baseline.bodySmall),
            labelLarge = apply(baseline.labelLarge),
            labelMedium = apply(baseline.labelMedium),
            labelSmall = apply(baseline.labelSmall),
        ),
        alphabetBubble = apply(TextStyle(fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold)),
    )
}
