package com.dripclient.app.domain

import com.dripclient.app.data.license.LicenseRules
import com.dripclient.app.data.license.LicenseSnapshot
import com.dripclient.app.data.license.LicenseState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** Pure logic required by AGENTS.md: key format, presets, score, stats, progress, license, geometry. */
class DomainRulesTest {

    // ---------------------------------------------------------------- key format

    @Test
    fun keyNormalizedFromMessyInput() {
        assertEquals("DRIP-1234-5678-9ABC-DEFG", KeyFormat.normalize("drip 1234 5678 9abc defg"))
        assertEquals("DRIP-0000-0000-0000-0000", KeyFormat.normalize("OOOO-OOOO-OOOO-OOOO"))
    }

    @Test
    fun keyRejectsWrongLengthAndBadLetters() {
        assertNull(KeyFormat.normalize("DRIP-1234"))
        assertNull(KeyFormat.normalize("DRIP-1234-5678-9ABC-DEFU"))
        assertTrue(KeyFormat.isValidNormalized("DRIP-1234-5678-9ABC-DEFG"))
        assertFalse(KeyFormat.isValidNormalized("DRIP-1234-5678-9ABC-DEF"))
    }

    // ---------------------------------------------------------------- presets

    @Test
    fun presetExportImportRoundTrip() {
        val values = PresetValues.of(
            SensitivityField.GENERAL to 70,
            SensitivityField.RED_DOT to 65,
            SensitivityField.X2_SCOPE to 60,
            SensitivityField.X4_SCOPE to 55,
            SensitivityField.AWM_SCOPE to 50,
            SensitivityField.FREE_LOOK to 45,
        )
        val parsed = PresetValidator.importJson(PresetValidator.exportJson("My setup", values))
        assertTrue(parsed is ImportResult.Success)
        val success = parsed as ImportResult.Success
        assertEquals("My setup", success.name)
        assertEquals(values.asMap(), success.values.asMap())
    }

    @Test
    fun presetRejectsGarbageAndLimits() {
        assertTrue(PresetValidator.importJson("not json") is ImportResult.Failure)
        assertTrue(PresetValidator.importJson("{}") is ImportResult.Failure)
        assertTrue(PresetValidator.nameProblem("") != null)
        assertTrue(PresetValidator.nameProblem("x".repeat(PresetValidator.MAX_NAME_LENGTH + 1)) != null)
        assertNull(PresetValidator.nameProblem("ok"))
        assertFalse(PresetValidator.canAdd(PresetValidator.MAX_PRESETS))
        assertTrue(PresetValidator.canAdd(0))
        assertEquals(100, PresetValidator.clampValue(500))
    }

    // ---------------------------------------------------------------- score

    @Test
    fun trainingScoreMatchesSpec() {
        // 2 hits (100 ms, 200 ms), 1 miss: 200 + 83 + 66 - 20
        assertEquals(329, ScoreCalculator.score(listOf(100, 200), 1))
        assertEquals(0, ScoreCalculator.score(emptyList(), 3))
        assertEquals(100, ScoreCalculator.score(listOf(1000), 0))
        assertEquals(75, ScoreCalculator.accuracyPercent(3, 1))
        assertEquals(0, ScoreCalculator.accuracyPercent(0, 0))
        val result = ScoreCalculator.result(listOf(100, 200), 1)
        assertEquals(2, result.hits)
        assertEquals(1, result.misses)
        assertEquals(100, result.bestReactionMs)
        assertEquals(150, result.averageReactionMs)
    }

    // ---------------------------------------------------------------- stats

    @Test
    fun matchStatsSummarize() {
        val matches = listOf(
            MatchRecord(
                playedAtEpochSeconds = 1_000,
                mode = MatchMode.BR_RANKED,
                kills = 5,
                headshots = 2,
                damage = 500,
                placement = 1,
            ),
            MatchRecord(
                playedAtEpochSeconds = 2_000,
                mode = MatchMode.BR_RANKED,
                kills = 1,
                headshots = 1,
                damage = 100,
                placement = 10,
            ),
        )
        val summary = StatsCalculator.summarize(matches)
        assertEquals(2, summary.matches)
        assertEquals(1, summary.wins)
        assertEquals(50, summary.winRatePercent)
        assertEquals(6, summary.kills)
        assertEquals(6.0, summary.kdRatio, 0.001)
        assertEquals(3.0, summary.averageKills, 0.001)
        assertEquals(300.0, summary.averageDamage, 0.001)
        assertEquals(50, summary.headshotRatePercent)
        assertEquals(listOf(5, 1), summary.killsTrend)
        assertTrue(StatsCalculator.toCsv(matches).startsWith("date,time,mode,kills"))
    }

    @Test
    fun matchFilterByModeAndWindow() {
        val now = 10 * 86_400L
        val matches = listOf(
            MatchRecord(playedAtEpochSeconds = now - 86_400L, mode = MatchMode.CLASH_SQUAD, kills = 3),
            MatchRecord(playedAtEpochSeconds = now - 10 * 86_400L, mode = MatchMode.BR_RANKED, kills = 1),
        )
        assertEquals(1, StatsCalculator.filter(matches, MatchMode.CLASH_SQUAD, TrendWindow.ALL, now).size)
        assertEquals(1, StatsCalculator.filter(matches, null, TrendWindow.SEVEN_DAYS, now).size)
        assertEquals(2, StatsCalculator.filter(matches, null, TrendWindow.ALL, now).size)
    }

    // ---------------------------------------------------------------- progress

    @Test
    fun progressXpAndLevel() {
        val sessions = listOf(TrainingSessionPoint(0, score = 250, bestReactionMs = 180, durationSeconds = 60))
        assertEquals(25, ProgressCalculator.xpForSessions(sessions))
        assertEquals(1, ProgressCalculator.levelFor(199))
        assertEquals(2, ProgressCalculator.levelFor(200))
        assertEquals(50, ProgressCalculator.xpIntoLevel(250))
        val lessons = listOf(LessonCompletionPoint("a", 0), LessonCompletionPoint("a", 10), LessonCompletionPoint("b", 20))
        assertEquals(50, ProgressCalculator.xpForLessons(lessons))
        assertEquals(75, ProgressCalculator.totalXp(sessions, lessons))
    }

    @Test
    fun progressStreakCountsConsecutiveDays() {
        val zone = ZoneId.of("UTC")
        val now = 1_700_000_000L
        val today = now / 86_400L
        val active = setOf(today, today - 1, today - 2, today - 5)
        assertEquals(3, ProgressCalculator.streakDays(active, now, zone))
        assertEquals(0, ProgressCalculator.streakDays(emptySet(), now, zone))
    }

    // ---------------------------------------------------------------- license

    @Test
    fun licenseRulesDeriveStates() {
        val now = 1_000_000_000L
        val base = LicenseSnapshot(
            keyPrefix = "DRIP-1234",
            userLabel = "tester",
            expiresAtEpochSeconds = null,
            lastServerStatus = "ACTIVE",
            devicesUsed = 1,
            devicesMax = 2,
            lastValidatedAtEpochSeconds = now - 60,
        )
        assertTrue(LicenseRules.derive(base, now) is LicenseState.Active)
        assertTrue(
            LicenseRules.derive(base.copy(lastValidatedAtEpochSeconds = now - 13 * 3600L), now) is LicenseState.Grace,
        )
        assertTrue(
            LicenseRules.derive(base.copy(lastValidatedAtEpochSeconds = now - 73 * 3600L), now) is LicenseState.Unlicensed,
        )
        assertTrue(
            LicenseRules.derive(base.copy(expiresAtEpochSeconds = now - 1), now) is LicenseState.Blocked,
        )
        assertTrue(LicenseRules.derive(base.copy(lastServerStatus = "DISABLED"), now) is LicenseState.Blocked)
        assertTrue(LicenseRules.derive(null, now) is LicenseState.Unlicensed)
        assertFalse(LicenseRules.derive(null, now).allowsOverlay)
        assertTrue(LicenseRules.needsRevalidation(0L, now))
        assertFalse(LicenseRules.needsRevalidation(now - 60, now))
        assertTrue(LicenseRules.needsRevalidation(now - 13 * 3600L, now))
    }

    // ---------------------------------------------------------------- geometry

    @Test
    fun panelSizeAndPositionClamped() {
        val screen = SizeI(1080, 2400)
        val tiny = OverlayMath.clampPanelSize(screen, 10, 10, 260, 220)
        assertEquals(260, tiny.width)
        assertEquals(220, tiny.height)
        val huge = OverlayMath.clampPanelSize(screen, 5000, 5000, 260, 220)
        assertEquals(993, huge.width)
        assertEquals(2208, huge.height)
        assertEquals(PointI(0, 0), OverlayMath.clampPosition(screen, -50, -50, 300, 400))
        assertEquals(PointI(780, 2000), OverlayMath.clampPosition(screen, 5000, 5000, 300, 400))
    }

    @Test
    fun bubbleSnapsToNearestEdge() {
        val screen = SizeI(1080, 2400)
        assertEquals(0, OverlayMath.snapTargetX(screen, 100, 56))
        assertEquals(1024, OverlayMath.snapTargetX(screen, 700, 56))
        assertEquals(PointI(0, 900), OverlayMath.snappedBubblePosition(screen, 120, 900, 56))
        assertEquals(
            RectI(43, 96, 993, 2208),
            OverlayMath.maximizedBounds(screen, insetTopPx = 96),
        )
        assertEquals(40, OverlayMath.crosshairBoxSize(32, 8))
    }

    @Test
    fun crosshairCentredAndOffset() {
        val screen = SizeI(1000, 1000)
        assertEquals(PointI(480, 480), OverlayMath.crosshairPosition(screen, 40, 0, 0))
        assertEquals(PointI(500, 480), OverlayMath.crosshairPosition(screen, 40, 20, 0))
        assertEquals(PointI(0, 480), OverlayMath.crosshairPosition(screen, 40, -500, 0))
    }

    @Test
    fun crosshairSpecClampsAndParses() {
        assertEquals(8, CrosshairSpec.clampSize(0))
        assertEquals(96, CrosshairSpec.clampSize(500))
        assertEquals(1, CrosshairSpec.clampThickness(0))
        assertEquals(0, CrosshairSpec.clampGap(-3))
        assertEquals(0.8f, CrosshairSpec.clampOpacity(1f), 0.0001f)
        assertEquals(0.2f, CrosshairSpec.clampOpacity(0f), 0.0001f)
        assertEquals(-40, CrosshairSpec.clampOffset(-500))
        assertEquals(0xFFB026FF.toInt(), CrosshairSpec.parseHexColor("#B026FF"))
        assertNull(CrosshairSpec.parseHexColor("B026FF"))
        assertNull(CrosshairSpec.parseHexColor("#GGGGGG"))
        assertEquals("#B026FF", CrosshairSpec.toHex(0xFFB026FF.toInt()))
        assertEquals(0.8f, CrosshairSpec.OPACITY_MAX, 0.0001f)
    }

    @Test
    fun settingsDefaultsAreInRange() {
        val defaults = com.dripclient.app.data.settings.Settings.DEFAULT
        assertTrue(defaults.bubbleSizeDp in OverlayMath.BUBBLE_MIN_DP..OverlayMath.BUBBLE_MAX_DP)
        assertTrue(defaults.panelOpacityPercent in 50..100)
        assertTrue(defaults.bubbleOpacityPercent in 30..100)
        assertFalse(defaults.crosshairEnabled)
        assertTrue(defaults.accent.argb == 0xFFB026FF)
    }
}
