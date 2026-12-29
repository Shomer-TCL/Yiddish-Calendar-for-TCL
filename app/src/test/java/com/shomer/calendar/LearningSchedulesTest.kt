package com.shomer.calendar

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.time.LocalDate

/** Offline fixture coverage and defensive span parser, independent of display or system locale. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class LearningSchedulesTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val start = LocalDate.of(2016, 1, 1)
    private val amudStart = LocalDate.of(2023, 10, 16)
    private val end = LocalDate.of(2040, 12, 31)
    private fun date(s: String) = LocalDate.parse(s)

    @Test fun actualHebcalAssignmentsAndCycleBoundary() {
        val table = LearningSchedules(ctx)
        assertEquals(LearningReading("Gitin", "גיטין", 19, null), table.daf(start))
        assertNull(table.daf(start.minusDays(1)))
        assertNull(table.amud(amudStart.minusDays(1)))
        assertEquals(LearningReading("Berachot", "ברכות", 2, 'a'), table.amud(amudStart))
        assertEquals(LearningReading("Berachot", "ברכות", 2, 'b'), table.amud(amudStart.plusDays(1)))
        assertEquals(LearningReading("Berachot", "ברכות", 3, 'a'), table.amud(amudStart.plusDays(2)))
        assertEquals(LearningReading("Temurah", "תמורה", 9, null), table.daf(date("2026-12-29")))
        assertEquals(LearningReading("Sukkah", "סוכה", 37, 'b'), table.amud(date("2026-12-29")))
        assertEquals(LearningReading("Sukkah", "סוכה", 38, 'a'), table.amud(date("2026-12-30")))
        assertEquals(LearningReading("Sukkah", "סוכה", 38, 'b'), table.amud(date("2026-12-31")))
        assertEquals(LearningReading("Menachot", "מנחות", 46, null), table.daf(end))
        assertEquals(LearningReading("Pesachim", "פסחים", 120, 'a'), table.amud(end))
        assertNull(table.daf(end.plusDays(1)))
        assertNull(table.amud(end.plusDays(1)))
    }

    @Test fun everyCoveredDateIsAvailableAndIndependent() {
        val table = LearningSchedules(ctx)
        var day = start
        var dafCount = 0
        var amudCount = 0
        while (day <= end) {
            val daf = requireNotNull(table.daf(day)) { "Missing Daf on $day" }
            assertTrue(daf.page >= 2)
            assertNull(daf.side)
            dafCount++
            val amud = table.amud(day)
            if (day >= amudStart) {
                assertNotNull("Missing Amud on $day", amud)
                assertTrue(amud!!.page >= 2)
                assertTrue(amud.side == 'a' || amud.side == 'b')
                amudCount++
            } else assertNull(amud)
            day = day.plusDays(1)
        }
        assertEquals(9132, dafCount)
        assertEquals(6287, amudCount)
    }

    @Test fun malformedOrOverlargeTableIsRejected() {
        val data = ctx.assets.open("hebcal-learning.tsv").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val rows = data.trimEnd().lines()
        fun mustReject(value: String) {
            assertTrue(runCatching { LearningScheduleTable.parse(value) }.isFailure)
        }
        mustReject("")
        mustReject(data.replaceFirst("HEBCAL_LEARNING_1", "BAD_VERSION"))
        mustReject(rows.dropLast(1).joinToString("\n"))
        mustReject((rows.take(2) + rows[1] + rows.drop(2)).joinToString("\n"))
        mustReject(data.replaceFirst("\t-\n", "\tb\n"))
        mustReject(data.replaceFirst("\t2\ta\n", "\t2\tx\n"))
        assertTrue(runCatching { LearningScheduleTable.read(ByteArrayInputStream(ByteArray(65_537))) }.isFailure)
    }
}
