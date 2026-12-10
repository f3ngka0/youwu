package com.fengkao.timetable.ui.theme

import com.fengkao.timetable.data.local.AppSettings
import com.fengkao.timetable.ui.today.computeWeeklyLoadRatios
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HorizonBackdropTest {
    @Test fun defaultSettingsUseSystemAutoLightSwissAndDarkNothing() {
        val defaults = AppSettings()
        assertEquals("system", defaults.themeMode)
        assertEquals("auto", defaults.backdropTheme)
        assertEquals("normal", defaults.fontStyle)
        assertEquals(BackdropTheme.SwissInstrument, BackdropTheme.resolve("auto", isDark = false))
        assertEquals(BackdropTheme.NothingDark, BackdropTheme.resolve("auto", isDark = true))
    }

    @Test fun weeklyLoadRatiosAmplifyRealisticScheduleContrast() {
        val ratios = computeWeeklyLoadRatios(
            listOf(22, 24, 26, 28, 30, 22, 20, 0),
            count = 8,
        )
        assertEquals(8, ratios.size)
        assertEquals(0f, ratios.last(), 0.001f)
        assertTrue("Peak week must reach 1.0, got ${ratios[4]}", ratios[4] >= 0.99f)
        assertTrue(
            "Light vs peak week must span strong contrast, light=${ratios[6]} peak=${ratios[4]}",
            ratios[4] - ratios[6] >= 0.70f,
        )
    }
}
