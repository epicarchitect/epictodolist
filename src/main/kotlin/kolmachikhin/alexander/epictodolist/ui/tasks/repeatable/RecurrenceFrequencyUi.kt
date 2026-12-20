package kolmachikhin.alexander.epictodolist.ui.tasks.repeatable

import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RecurrenceFrequency
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import java.time.DayOfWeek

object RecurrenceFrequencyUi {

    private val weekdays = setOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
    )
    private val weekends = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    private fun string(resId: Int): String = MainActivity.ui!!.getString(resId)

    private fun string(
        resId: Int,
        vararg args: Any,
    ): String = MainActivity.activity!!.getString(resId, *args)

    private fun quantity(
        resId: Int,
        quantity: Int,
    ): String = MainActivity.activity!!.resources.getQuantityString(resId, quantity, quantity)

    fun summary(frequency: RecurrenceFrequency?): String {
        if (frequency == null) return string(R.string.recurrence_none)
        return when (frequency) {
            is RecurrenceFrequency.Daily -> dailySummary(frequency)
            is RecurrenceFrequency.Weekly -> weeklySummary(frequency)
            is RecurrenceFrequency.Monthly -> monthlySummary(frequency)
            is RecurrenceFrequency.Yearly -> yearlySummary(frequency)
        }
    }

    private fun dailySummary(frequency: RecurrenceFrequency.Daily): String = if (frequency.interval == 1) {
        string(R.string.recurrence_every_day)
    } else {
        quantity(R.plurals.recurrence_every_n_days, frequency.interval)
    }

    private fun weeklySummary(frequency: RecurrenceFrequency.Weekly): String {
        val base = if (frequency.interval == 1) {
            string(R.string.recurrence_every_week)
        } else {
            quantity(R.plurals.recurrence_every_n_weeks, frequency.interval)
        }
        val details = when {
            frequency.dayOfWeekSet.isEmpty() -> string(R.string.recurrence_on_start_day)

            frequency.dayOfWeekSet == weekdays -> string(R.string.recurrence_weekdays)

            frequency.dayOfWeekSet == weekends -> string(R.string.recurrence_weekends)

            else ->
                frequency.dayOfWeekSet
                    .sortedBy { it.value }
                    .joinToString(", ") { dayShort(it) }
        }
        return string(R.string.recurrence_with_details, base, details)
    }

    private fun monthlySummary(frequency: RecurrenceFrequency.Monthly): String {
        val base = if (frequency.interval == 1) {
            string(R.string.recurrence_every_month)
        } else {
            quantity(R.plurals.recurrence_every_n_months, frequency.interval)
        }
        return when (val config = frequency.config) {
            null -> base

            is RecurrenceFrequency.Monthly.Config.OnDay -> string(
                R.string.recurrence_with_details,
                base,
                string(R.string.recurrence_day_of_month_detail, config.dayOfMonth),
            )

            is RecurrenceFrequency.Monthly.Config.OnDayOfWeek -> string(
                R.string.recurrence_with_details,
                base,
                string(
                    R.string.recurrence_day_of_week_detail,
                    weekIndexTitle(config.weekIndex),
                    dayShort(config.dayOfWeek),
                ),
            )
        }
    }

    private fun yearlySummary(frequency: RecurrenceFrequency.Yearly): String = if (frequency.interval == 1) {
        string(R.string.recurrence_every_year)
    } else {
        quantity(R.plurals.recurrence_every_n_years, frequency.interval)
    }

    fun dayShort(day: DayOfWeek): String = MainActivity.ui!!.getString(
        when (day) {
            DayOfWeek.MONDAY -> R.string.monday_short
            DayOfWeek.TUESDAY -> R.string.tuesday_short
            DayOfWeek.WEDNESDAY -> R.string.wednesday_short
            DayOfWeek.THURSDAY -> R.string.thursday_short
            DayOfWeek.FRIDAY -> R.string.friday_short
            DayOfWeek.SATURDAY -> R.string.saturday_short
            DayOfWeek.SUNDAY -> R.string.sunday_short
        },
    )

    fun weekIndexTitle(index: Int): String = MainActivity.ui!!.getString(
        when (index) {
            0 -> R.string.recurrence_week_first
            1 -> R.string.recurrence_week_second
            2 -> R.string.recurrence_week_third
            3 -> R.string.recurrence_week_fourth
            else -> R.string.recurrence_week_fifth
        },
    )
}
