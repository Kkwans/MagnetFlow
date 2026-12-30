package com.magnetflow.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SkipIntroControllerTest {

    @Test
    fun initialSeekPrioritizesResumeOverFixedSkipIntro() {
        assertEquals(45_000L, SkipIntroController.initialSeekPositionMs(resumePositionMs = 45_000L, skipIntroSec = 90))
        assertEquals(90_000L, SkipIntroController.initialSeekPositionMs(resumePositionMs = 0L, skipIntroSec = 90))
        assertEquals(0L, SkipIntroController.initialSeekPositionMs(resumePositionMs = 1_000L, skipIntroSec = 0))
    }

    @Test
    fun detectsOpeningChaptersAndComputesNextTarget() {
        val chapters = listOf(
            ChapterInfo(0, "Opening Theme", 10_000L, 100_000L),
            ChapterInfo(1, "Part A", 100_000L, 600_000L),
            ChapterInfo(2, "片头 OP", 600_000L, 690_000L),
        )
        val op = SkipIntroController.activeOpeningChapter(30_000L, chapters)
        assertNotNull(op)
        assertEquals(100_000L, SkipIntroController.nextSkipTargetMs(op!!, chapters))
        assertNull(SkipIntroController.activeOpeningChapter(200_000L, chapters))
        assertNotNull(SkipIntroController.activeOpeningChapter(610_000L, chapters))
    }
}
