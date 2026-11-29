package app.indexlauncher.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.unit.Density
import app.indexlauncher.R
import app.indexlauncher.model.TypographySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AlloTypographyTest {
    private fun roles(typography: Typography) = with(typography) {
        listOf(displayLarge, displayMedium, displaySmall, headlineLarge, headlineMedium, headlineSmall,
            titleLarge, titleMedium, titleSmall, bodyLarge, bodyMedium, bodySmall, labelLarge, labelMedium, labelSmall)
    }

    private fun axes(style: TextStyle): Map<String, Float> {
        val font = (style.fontFamily as FontListFontFamily).fonts.single() as ResourceFont
        assertEquals(R.font.allo_variable, font.resId)
        assertEquals(style.fontWeight, font.weight)
        assertEquals(FontSynthesis.None, style.fontSynthesis)
        return font.variationSettings.settings.associate { it.axisName to it.toVariationValue(null) }
    }

    @Test fun everyRoleAndBubbleUsesAlloWithExplicitAxes() {
        val profile = TypographySettings(baseWeight = 450, roundness = 73)
        val result = alloTypography(profile, Density(1f))
        for (style in roles(result.material) + result.alphabetBubble) {
            val axes = axes(style)
            assertEquals(style.fontWeight!!.weight.toFloat(), axes.getValue("wght"))
            assertEquals(73f, axes.getValue("ROND"))
            assertEquals(profile.opticalSizeFor(style.fontSize.value), axes.getValue("opsz"))
        }
        assertEquals(550, result.material.titleMedium.fontWeight!!.weight)
        assertEquals(750, result.alphabetBubble.fontWeight!!.weight)
        assertEquals(32f, axes(result.alphabetBubble).getValue("opsz"))
    }

    @Test fun automaticSizeRespectsFontScaleNotPixelDensity() {
        val density = Density(3f, fontScale = 1.5f)
        val result = alloTypography(TypographySettings.Default, density)
        // Modern sp scaling is nonlinear: 18sp at scale 1.5 is 24dp, not 27dp.
        assertEquals(24f, axes(result.material.titleMedium).getValue("opsz"))
        assertEquals(with(density) { result.material.bodyLarge.fontSize.toDp().value },
            axes(result.material.bodyLarge).getValue("opsz"))
    }

    @Test fun manualOpticalSizeIsLiteralEvenAtLargeFontScale() {
        val profile = TypographySettings(900, 100, false, 9)
        val result = alloTypography(profile, Density(3f, fontScale = 2f))
        for (style in roles(result.material) + result.alphabetBubble) {
            val axes = axes(style)
            assertEquals(9f, axes.getValue("opsz"))
            assertEquals(900f, axes.getValue("wght"))
        }
    }

    @Test fun matchingRolesReuseFontFamilies() {
        val result = alloTypography(TypographySettings.Default, Density(1f))
        assertSame(result.material.displayLarge.fontFamily, result.material.headlineLarge.fontFamily)
    }
}
