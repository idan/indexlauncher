package app.indexlauncher.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TypographySettingsTest {
    @Test fun defaultsMatchAlloAndKeepHierarchy() {
        val settings = TypographySettings.Default
        assertEquals(400, settings.baseWeight)
        assertEquals(50, settings.roundness)
        assertEquals(14, settings.opticalSize)
        assertEquals(true, settings.automaticOpticalSize)
        assertEquals(500, settings.weightFor(500))
        assertEquals(700, settings.weightFor(700))
    }

    @Test fun weightShiftsAndClampsEveryRole() {
        assertEquals(550, TypographySettings(baseWeight = 450).weightFor(500))
        assertEquals(100, TypographySettings(baseWeight = 100).weightFor(100))
        assertEquals(900, TypographySettings(baseWeight = 900).weightFor(700))
    }

    @Test fun automaticOpticalSizeFollowsRenderedSizeWithinFontRange() {
        val settings = TypographySettings.Default
        assertEquals(9f, settings.opticalSizeFor(5f))
        assertEquals(18.5f, settings.opticalSizeFor(18.5f))
        assertEquals(32f, settings.opticalSizeFor(72f))
    }

    @Test fun manualOpticalSizeDoesNotFollowRenderedSize() {
        val settings = TypographySettings(automaticOpticalSize = false, opticalSize = 14)
        assertEquals(14f, settings.opticalSizeFor(9f))
        assertEquals(14f, settings.opticalSizeFor(96f))
    }

    @Test fun persistedValuesAreClamped() {
        assertEquals(TypographySettings(100, 100, false, 9), TypographySettings.fromValues(-100, 500, false, 0))
        assertEquals(TypographySettings(900, 0, true, 32), TypographySettings.fromValues(1000, -1, true, 99))
    }

    @Test(expected = IllegalArgumentException::class) fun invalidWeightRejected() {
        TypographySettings(baseWeight = 99)
    }

    @Test(expected = IllegalArgumentException::class) fun invalidRoundnessRejected() {
        TypographySettings(roundness = 101)
    }

    @Test(expected = IllegalArgumentException::class) fun invalidOpticalSizeRejected() {
        TypographySettings(opticalSize = 33)
    }
}
