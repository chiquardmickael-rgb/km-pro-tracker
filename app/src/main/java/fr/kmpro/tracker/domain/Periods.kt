package fr.kmpro.tracker.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class PeriodType(val label: String) {
    DAY("Jour"), WEEK("Semaine"), MONTH("Mois"), YEAR("Année"), CUSTOM("Entre deux dates")
}

/** Intervalle de dates inclusif. */
data class DateRange(val start: LocalDate, val end: LocalDate) {
    operator fun contains(d: LocalDate): Boolean = !d.isBefore(start) && !d.isAfter(end)
    fun containsEpochDay(day: Long): Boolean = day >= start.toEpochDay() && day <= end.toEpochDay()
    fun label(): String = if (start == end) Dates.format(start) else "du ${Dates.format(start)} au ${Dates.format(end)}"
}

object Periods {
    fun range(type: PeriodType, ref: LocalDate, customStart: LocalDate? = null, customEnd: LocalDate? = null): DateRange =
        when (type) {
            PeriodType.DAY -> DateRange(ref, ref)
            PeriodType.WEEK -> {
                val s = ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                DateRange(s, s.plusDays(6))
            }
            PeriodType.MONTH -> DateRange(ref.withDayOfMonth(1), ref.with(TemporalAdjusters.lastDayOfMonth()))
            PeriodType.YEAR -> DateRange(ref.withDayOfYear(1), ref.with(TemporalAdjusters.lastDayOfYear()))
            PeriodType.CUSTOM -> {
                val s = customStart ?: ref
                val e = customEnd ?: s
                if (e.isBefore(s)) DateRange(e, s) else DateRange(s, e)
            }
        }
}

object Dates {
    val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    fun format(d: LocalDate): String = d.format(DATE)
    fun formatEpochDay(day: Long): String = format(LocalDate.ofEpochDay(day))
    fun parse(text: String): LocalDate? = runCatching { LocalDate.parse(text.trim(), DATE) }.getOrNull()
    fun formatMinutes(min: Int?): String = if (min == null) "" else "%02d:%02d".format(min / 60, min % 60)
    fun parseMinutes(text: String): Int? {
        val p = text.trim().split(':', 'h', 'H')
        if (p.size != 2) return null
        val h = p[0].toIntOrNull() ?: return null
        val m = p[1].ifBlank { "0" }.toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
    fun formatDuration(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%dh%02d".format(h, m) else "%d min %02d s".format(m, s)
    }
}
