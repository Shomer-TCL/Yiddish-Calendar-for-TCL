package com.shomer.calendar

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate

/** One assignment, with identity independent of display language. [side] is null for Daf Yomi. */
data class LearningReading(val tractate: String, val hebrew: String, val page: Int, val side: Char?)

private const val MAX_BYTES = 64 * 1024
private const val MAX_SPANS = 1000

/**
 * Read-only, fully offline Hebcal learning data (CC BY 4.0).
 * Source: https://www.hebcal.com/home/195/jewish-calendar-rest-api
 *
 * No request is sent from the phone. A small immutable, shared table is loaded
 * once per process. If the asset is absent or invalid, no assignment is
 * invented. Callers may fall back to the existing KosherJava Daf Yomi lookup.
 */
class LearningSchedules(context: Context) {
    private val table: LearningScheduleTable? = shared(context.applicationContext ?: context)
    fun daf(date: LocalDate): LearningReading? = table?.lookup(false, date)
    fun amud(date: LocalDate): LearningReading? = table?.lookup(true, date)

    companion object {
        @Volatile private var initialized = false
        private var cached: LearningScheduleTable? = null

        private fun shared(context: Context): LearningScheduleTable? {
            if (initialized) return cached
            return synchronized(this) {
                if (!initialized) {
                    cached = runCatching {
                        context.assets.open("hebcal-learning.tsv").use { LearningScheduleTable.read(it) }
                    }.getOrNull()
                    initialized = true
                }
                cached
            }
        }
    }
}

/** Compact, contiguous spans generated and round-trip validated against the actual Hebcal API rows. */
internal class LearningScheduleTable private constructor(
    private val daf: List<Span>,
    private val amud: List<Span>,
) {
    private data class Span(
        val firstDay: Long,
        val count: Int,
        val tractate: String,
        val hebrew: String,
        val firstPage: Int,
        val firstSide: Char?,
    ) {
        fun at(day: Long): LearningReading {
            val offset = (day - firstDay).toInt()
            if (firstSide == null) return LearningReading(tractate, hebrew, firstPage + offset, null)
            val halfPage = firstPage * 2 + (if (firstSide == 'b') 1 else 0) + offset
            return LearningReading(tractate, hebrew, halfPage / 2, if (halfPage % 2 == 0) 'a' else 'b')
        }
    }

    fun lookup(amudYomi: Boolean, date: LocalDate): LearningReading? {
        val spans = if (amudYomi) amud else daf
        val day = date.toEpochDay()
        var lo = 0
        var hi = spans.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val span = spans[mid]
            when {
                day < span.firstDay -> hi = mid - 1
                day >= span.firstDay + span.count -> lo = mid + 1
                else -> return span.at(day)
            }
        }
        return null
    }

    companion object {
        private val tractatePattern = Regex("[A-Za-z .'-]{1,64}")
        private val hebrewPattern = Regex("[א-ת ׳״'-]{1,64}")

        fun read(input: InputStream): LearningScheduleTable {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(n > 0 && out.size() + n <= MAX_BYTES) { "Invalid learning table size" }
                out.write(buffer, 0, n)
            }
            return parse(out.toString("UTF-8"))
        }

        fun parse(data: String): LearningScheduleTable {
            require(data.length <= MAX_BYTES) { "Invalid learning table size" }
            val lines = data.lineSequence().filter { it.isNotEmpty() }.iterator()
            require(lines.hasNext()) { "Missing learning table header" }
            val header = lines.next().split('\t')
            require(header.size == 4 && header[0] == "HEBCAL_LEARNING_1")
            val first = LocalDate.parse(header[1])
            val amudFirst = LocalDate.parse(header[2])
            val last = LocalDate.parse(header[3])
            require(first >= LocalDate.of(1923, 1, 1))
            require(amudFirst == LocalDate.of(2023, 10, 16))
            require(first <= amudFirst && amudFirst <= last)
            require(last.toEpochDay() - first.toEpochDay() <= 36526)
            val spans = mapOf("D" to mutableListOf<Span>(), "A" to mutableListOf<Span>())
            val next = mutableMapOf("D" to first.toEpochDay(), "A" to amudFirst.toEpochDay())
            val hebrewNames = mutableMapOf<String, String>()
            var totalSpans = 0
            while (lines.hasNext()) {
                val fields = lines.next().split('\t')
                require(++totalSpans <= MAX_SPANS && fields.size == 7)
                val series = fields[0]
                val rows = requireNotNull(spans[series])
                val start = fields[1].toLong()
                val count = fields[2].toInt()
                require(start == next[series] && count in 1..2000)
                require(start + count - 1 <= last.toEpochDay())
                val name = fields[3]
                val he = fields[4]
                require(tractatePattern.matches(name) && hebrewPattern.matches(he))
                require(name.trim() == name && he.trim() == he)
                require(hebrewNames.getOrPut(name) { he } == he)
                val page = fields[5].toInt()
                require(page in 2..999)
                val side = when {
                    series == "D" && fields[6] == "-" -> null
                    series == "A" && fields[6] in setOf("a", "b") -> fields[6][0]
                    else -> error("Invalid learning assignment side")
                }
                val span = Span(start, count, name, he, page, side)
                require(span.at(start + count - 1).page in 2..999)
                rows += span
                next[series] = start + count
            }
            require(next.values.all { it == last.toEpochDay() + 1 })
            return LearningScheduleTable(spans.getValue("D"), spans.getValue("A"))
        }
    }
}
