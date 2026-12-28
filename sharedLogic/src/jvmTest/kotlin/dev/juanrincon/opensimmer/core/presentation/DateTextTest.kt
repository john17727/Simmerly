package dev.juanrincon.opensimmer.core.presentation

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test

class DateTextTest {
    private val device = Locale.getDefault()
    private val thursday = LocalDate(2026, 11, 26)
    private val evening = LocalTime(18, 5)

    @AfterTest
    fun restoreLocale() = Locale.setDefault(device)

    private fun use(tag: String) = Locale.setDefault(Locale.forLanguageTag(tag))

    @Test
    fun theUsWritesTheMonthFirst() {
        use("en-US")

        assertThat(thursday.monthDayLabel()).isEqualTo("Nov 26")
        assertThat(thursday.longMonthDayLabel()).isEqualTo("November 26")
        assertThat(thursday.monthDayYearLabel()).isEqualTo("Nov 26, 2026")
        assertThat(thursday.monthYearLabel()).isEqualTo("November 2026")
        assertThat(thursday.shortDayLabel()).isEqualTo("Thu, Nov 26")
        assertThat(thursday.shortDayYearLabel()).isEqualTo("Thu, Nov 26, 2026")
        assertThat(thursday.dayTitle()).isEqualTo("Thursday, Nov 26")
        assertThat(thursday.longDayLabel()).isEqualTo("Thursday, November 26")
        assertThat(thursday.longDayYearLabel()).isEqualTo("Thursday, November 26, 2026")
    }

    @Test
    fun theUkWritesTheDayFirst() {
        use("en-GB")

        assertThat(thursday.monthDayLabel()).isEqualTo("26 Nov")
        assertThat(thursday.monthDayYearLabel()).isEqualTo("26 Nov 2026")
        assertThat(thursday.shortDayLabel()).isEqualTo("Thu, 26 Nov")
        assertThat(thursday.longDayYearLabel()).isEqualTo("Thursday, 26 November 2026")
    }

    @Test
    fun anotherLanguageKeepsItsRegionButNotItsWords() {
        use("de-DE")

        assertThat(thursday.dayTitle()).isEqualTo("Thursday, 26 Nov")
        assertThat(evening.clockLabel()).isEqualTo("18:05")
    }

    @Test
    fun weekdaysComeInThreeWidths() {
        use("en-US")

        assertThat(DayOfWeek.entries.map { it.displayName() })
            .isEqualTo(listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"))
        assertThat(DayOfWeek.entries.map { it.shortName() })
            .isEqualTo(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"))
        assertThat(DayOfWeek.entries.joinToString("") { it.narrowName() }).isEqualTo("MTWTFSS")
    }

    @Test
    fun theClockFollowsTheRegionUnlessToldOtherwise() {
        use("en-US")
        assertThat(evening.clockLabel()).isEqualTo("6:05 PM")
        assertThat(evening.clockLabel(is24Hour = true)).isEqualTo("18:05")
        assertThat(LocalTime(0, 30).clockLabel()).isEqualTo("12:30 AM")

        use("de-DE")
        assertThat(evening.clockLabel(is24Hour = false)).isEqualTo("6:05 pm")
    }

    @Test
    fun aWeekWritesTheSharedMonthOnce() {
        val [start, end] = LocalDate(2026, 11, 23) to LocalDate(2026, 11, 29)

        use("en-US")
        assertThat(weekRangeLabel(start, end)).isEqualTo("Nov 23 – 29")
        assertThat(weekRangeYearLabel(start, end)).isEqualTo("Nov 23 – 29, 2026")
        use("en-GB")
        assertThat(weekRangeLabel(start, end)).isEqualTo("23 – 29 Nov")
        assertThat(weekRangeYearLabel(start, end)).isEqualTo("23 – 29 Nov 2026")
    }

    @Test
    fun aWeekAcrossMonthsWritesBoth() {
        val [start, end] = LocalDate(2026, 11, 30) to LocalDate(2026, 12, 6)

        use("en-US")
        assertThat(weekRangeLabel(start, end)).isEqualTo("Nov 30 – Dec 6")
        assertThat(weekRangeYearLabel(start, end)).isEqualTo("Nov 30 – Dec 6, 2026")
        use("en-GB")
        assertThat(weekRangeLabel(start, end)).isEqualTo("30 Nov – 6 Dec")
    }

    /** The day must be found in the date, not in the year: 20 Feb 2020 has both. */
    @Test
    fun theDayIsNotConfusedWithTheYear() {
        use("en-US")

        assertThat(weekRangeYearLabel(LocalDate(2020, 2, 20), LocalDate(2020, 2, 26))).isEqualTo("Feb 20 – 26, 2020")
        assertThat(weekRangeYearLabel(LocalDate(2026, 2, 2), LocalDate(2026, 2, 8))).isEqualTo("Feb 2 – 8, 2026")
    }
}
