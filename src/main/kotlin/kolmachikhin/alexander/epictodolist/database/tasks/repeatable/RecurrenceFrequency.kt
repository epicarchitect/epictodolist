package kolmachikhin.alexander.epictodolist.database.tasks.repeatable

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

sealed interface RecurrenceFrequency {

    val interval: Int

    fun occursOn(
        targetDate: LocalDate,
        startDate: LocalDate,
    ): Boolean

    fun previousOccurrenceOnOrBefore(
        lastDate: LocalDate,
        startDate: LocalDate,
    ): LocalDate?

    fun nextOccurrenceOnOrAfter(
        firstDate: LocalDate,
        startDate: LocalDate,
    ): LocalDate?

    data class Daily(override val interval: Int) : RecurrenceFrequency {
        init {
            require(interval > 0)
        }

        override fun occursOn(
            targetDate: LocalDate,
            startDate: LocalDate,
        ): Boolean {
            if (targetDate < startDate) return false
            val days = ChronoUnit.DAYS.between(startDate, targetDate)
            return days % interval == 0L
        }

        override fun previousOccurrenceOnOrBefore(
            lastDate: LocalDate,
            startDate: LocalDate,
        ): LocalDate? {
            if (lastDate < startDate) return null
            val days = ChronoUnit.DAYS.between(startDate, lastDate)
            return startDate.plusDays(days / interval * interval)
        }

        override fun nextOccurrenceOnOrAfter(
            firstDate: LocalDate,
            startDate: LocalDate,
        ): LocalDate {
            val minDate = maxOf(firstDate, startDate)
            val days = ChronoUnit.DAYS.between(startDate, minDate)
            val steps = (days + interval - 1) / interval
            return startDate.plusDays(steps * interval)
        }
    }

    data class Weekly(
        override val interval: Int,
        val dayOfWeekSet: Set<DayOfWeek>,
    ) : RecurrenceFrequency {
        init {
            require(interval > 0)
        }

        private fun allowedDays(startDate: LocalDate): Set<DayOfWeek> =
            dayOfWeekSet.ifEmpty { setOf(startDate.dayOfWeek) }

        override fun occursOn(
            targetDate: LocalDate,
            startDate: LocalDate,
        ): Boolean {
            if (targetDate < startDate) return false
            val days = ChronoUnit.DAYS.between(startDate, targetDate)
            val weeks = days / 7
            return weeks % interval == 0L && targetDate.dayOfWeek in allowedDays(startDate)
        }

        override fun previousOccurrenceOnOrBefore(
            lastDate: LocalDate,
            startDate: LocalDate,
        ): LocalDate? {
            if (lastDate < startDate) return null
            val allowed = allowedDays(startDate)
            val days = ChronoUnit.DAYS.between(startDate, lastDate)
            var activeWeek = (days / 7 / interval) * interval
            var result: LocalDate? = null
            while (activeWeek >= 0 && result == null) {
                val blockStart = startDate.plusDays(activeWeek * 7)
                result = (0L..6L)
                    .map { blockStart.plusDays(it) }
                    .filter { it >= startDate && it <= lastDate && it.dayOfWeek in allowed }
                    .maxOrNull()
                activeWeek -= interval
            }
            return result
        }

        override fun nextOccurrenceOnOrAfter(
            firstDate: LocalDate,
            startDate: LocalDate,
        ): LocalDate? {
            val minDate = maxOf(firstDate, startDate)
            val allowed = allowedDays(startDate)
            val days = ChronoUnit.DAYS.between(startDate, minDate)
            var activeWeek = (days / 7 / interval) * interval
            var result: LocalDate? = null
            while (result == null) {
                val blockStart = startDate.plusDays(activeWeek * 7)
                result = (0L..6L)
                    .map { blockStart.plusDays(it) }
                    .filter { it >= minDate && it.dayOfWeek in allowed }
                    .minOrNull()
                activeWeek += interval
            }
            return result
        }
    }

    data class Monthly(
        override val interval: Int,
        val config: Config?,
    ) : RecurrenceFrequency {
        init {
            require(interval > 0)
        }

        sealed interface Config {
            data class OnDay(val dayOfMonth: Int) : Config {
                init {
                    require(dayOfMonth in 1..31)
                }
            }

            data class OnDayOfWeek(
                val weekIndex: Int,
                val dayOfWeek: DayOfWeek,
            ) : Config {
                init {
                    require(weekIndex in 0..4)
                }
            }
        }

        override fun occursOn(
            targetDate: LocalDate,
            startDate: LocalDate,
        ): Boolean {
            val validDate = targetDate >= startDate && monthsBetween(startDate, targetDate) % interval == 0
            if (!validDate) return false
            return when (val monthlyConfig = config) {
                null -> targetDate.dayOfMonth == startDate.dayOfMonth

                is Config.OnDay -> targetDate.dayOfMonth == monthlyConfig.dayOfMonth

                is Config.OnDayOfWeek -> {
                    targetDate.dayOfWeek == monthlyConfig.dayOfWeek &&
                        weekIndex(targetDate) == monthlyConfig.weekIndex
                }
            }
        }

        override fun previousOccurrenceOnOrBefore(
            lastDate: LocalDate,
            startDate: LocalDate,
        ): LocalDate? {
            if (lastDate < startDate) return null
            var activeMonth = monthsBetween(startDate, lastDate) / interval * interval
            var result: LocalDate? = null
            while (activeMonth >= 0 && result == null) {
                val month = YearMonth.from(startDate).plusMonths(activeMonth.toLong())
                val candidate = dateInMonth(month, startDate)
                if (candidate != null && candidate >= startDate && candidate <= lastDate) {
                    result = candidate
                }
                activeMonth -= interval
            }
            return result
        }

        override fun nextOccurrenceOnOrAfter(
            firstDate: LocalDate,
            startDate: LocalDate,
        ): LocalDate? {
            val minDate = maxOf(firstDate, startDate)
            val cycle = 12 / gcd(12, interval)
            var activeMonth = monthsBetween(startDate, minDate) / interval * interval
            var result: LocalDate? = null
            for (i in 0..cycle) {
                if (result != null) break
                val month = YearMonth.from(startDate).plusMonths(activeMonth.toLong())
                val candidate = dateInMonth(month, startDate)
                if (candidate != null && candidate >= minDate) result = candidate
                activeMonth += interval
            }
            return result
        }

        private fun dateInMonth(
            month: YearMonth,
            startDate: LocalDate,
        ): LocalDate? {
            val day = when (val monthlyConfig = config) {
                null -> startDate.dayOfMonth

                is Config.OnDay -> monthlyConfig.dayOfMonth

                is Config.OnDayOfWeek -> {
                    val first = month.atDay(1)
                    val offset = (monthlyConfig.dayOfWeek.value - first.dayOfWeek.value + 7) % 7
                    1 + offset + monthlyConfig.weekIndex * 7
                }
            }
            return if (day <= month.lengthOfMonth()) month.atDay(day) else null
        }

        private fun weekIndex(date: LocalDate): Int = (date.dayOfMonth - 1) / 7

        private fun monthsBetween(
            startDate: LocalDate,
            targetDate: LocalDate,
        ): Int = (targetDate.year - startDate.year) * 12 + (targetDate.monthValue - startDate.monthValue)
    }

    data class Yearly(override val interval: Int) : RecurrenceFrequency {
        init {
            require(interval > 0)
        }

        override fun occursOn(
            targetDate: LocalDate,
            startDate: LocalDate,
        ): Boolean {
            if (targetDate < startDate) return false
            val years = targetDate.year - startDate.year
            return years % interval == 0 &&
                targetDate.monthValue == startDate.monthValue &&
                targetDate.dayOfMonth == startDate.dayOfMonth
        }

        override fun previousOccurrenceOnOrBefore(
            lastDate: LocalDate,
            startDate: LocalDate,
        ): LocalDate? {
            if (lastDate < startDate) return null
            var activeYear = ((lastDate.year - startDate.year) / interval) * interval
            var result: LocalDate? = null
            for (i in 0..MAX_YEAR_ATTEMPTS) {
                if (result != null || activeYear < 0) break
                val candidate = dateInYear(startDate.year + activeYear, startDate)
                if (candidate != null && candidate >= startDate && candidate <= lastDate) {
                    result = candidate
                }
                activeYear -= interval
            }
            return result
        }

        override fun nextOccurrenceOnOrAfter(
            firstDate: LocalDate,
            startDate: LocalDate,
        ): LocalDate? {
            val minDate = maxOf(firstDate, startDate)
            var activeYear = ((minDate.year - startDate.year) / interval) * interval
            var result: LocalDate? = null
            for (i in 0..MAX_YEAR_ATTEMPTS) {
                if (result != null) break
                val candidate = dateInYear(startDate.year + activeYear, startDate)
                if (candidate != null && candidate >= minDate) result = candidate
                activeYear += interval
            }
            return result
        }

        private fun dateInYear(
            year: Int,
            startDate: LocalDate,
        ): LocalDate? {
            val month = YearMonth.of(year, startDate.monthValue)
            return if (startDate.dayOfMonth <= month.lengthOfMonth()) {
                month.atDay(startDate.dayOfMonth)
            } else {
                null
            }
        }
    }

    companion object {
        private const val MAX_YEAR_ATTEMPTS = 400

        fun fromLegacyDays(days: List<Boolean>?): RecurrenceFrequency? {
            val selectedDays = days
                ?.indices
                ?.filter { days[it] }
                ?.map { DayOfWeek.of(it + 1) }
                ?.toSet()
                .orEmpty()
            return when {
                selectedDays.isEmpty() -> null
                selectedDays.size == 7 -> Daily(1)
                else -> Weekly(1, selectedDays)
            }
        }

        private fun gcd(
            a: Int,
            b: Int,
        ): Int = if (b == 0) a else gcd(b, a % b)
    }
}
