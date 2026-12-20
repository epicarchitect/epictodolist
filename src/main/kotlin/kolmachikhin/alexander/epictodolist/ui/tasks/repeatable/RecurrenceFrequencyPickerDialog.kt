package kolmachikhin.alexander.epictodolist.ui.tasks.repeatable

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RecurrenceFrequency
import kolmachikhin.alexander.epictodolist.ui.Dialog
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import kolmachikhin.alexander.epictodolist.ui.spinner.CommonSpinnerAdapter
import kolmachikhin.alexander.epictodolist.ui.spinner.CommonSpinnerItem
import kolmachikhin.alexander.epictodolist.util.ui.Clicks.set
import java.time.DayOfWeek
import java.util.Locale

class RecurrenceFrequencyPickerDialog : Dialog<Any?>(R.layout.recurrence_picker_dialog) {

    private lateinit var buttonDone: ImageView
    private lateinit var etInterval: EditText
    private lateinit var spinnerFrequency: Spinner
    private lateinit var weeklyDaysContainer: LinearLayout
    private lateinit var monthlyContainer: LinearLayout
    private lateinit var spinnerMonthlyRule: Spinner
    private lateinit var monthlyOnDayContainer: LinearLayout
    private lateinit var etDayOfMonth: EditText
    private lateinit var monthlyOnDayOfWeekContainer: LinearLayout
    private lateinit var spinnerWeekIndex: Spinner
    private lateinit var spinnerDayOfWeek: Spinner
    private lateinit var dayViews: List<TextView>

    private var frequency: RecurrenceFrequency = RecurrenceFrequency.Daily(1)
    private var listener: Listener? = null
    private var binding = false

    override fun findViews() {
        super.findViews()
        buttonDone = find(R.id.button_done)
        etInterval = find(R.id.et_interval)
        spinnerFrequency = find(R.id.spinner_frequency)
        weeklyDaysContainer = find(R.id.weekly_days_container)
        monthlyContainer = find(R.id.monthly_container)
        spinnerMonthlyRule = find(R.id.spinner_monthly_rule)
        monthlyOnDayContainer = find(R.id.monthly_on_day_container)
        etDayOfMonth = find(R.id.et_day_of_month)
        monthlyOnDayOfWeekContainer = find(R.id.monthly_on_day_of_week_container)
        spinnerWeekIndex = find(R.id.spinner_week_index)
        spinnerDayOfWeek = find(R.id.spinner_day_of_week)
        dayViews = listOf(
            find(R.id.day_monday),
            find(R.id.day_tuesday),
            find(R.id.day_wednesday),
            find(R.id.day_thursday),
            find(R.id.day_friday),
            find(R.id.day_saturday),
            find(R.id.day_sunday),
        )
    }

    override fun start() {
        super.start()
        tvTitle?.text = MainActivity.ui!!.getString(R.string.recurrence_settings)
        initSpinners()
        initIntervalListener()
        initFrequencyListener()
        initMonthlyListeners()
        initDayListeners()
        bind(frequency)
        set(buttonDone) { confirm() }
    }

    private fun initSpinners() {
        spinnerFrequency.adapter = spinnerAdapter(
            listOf(
                R.string.recurrence_type_day,
                R.string.recurrence_type_week,
                R.string.recurrence_type_month,
                R.string.recurrence_type_year,
            ),
        )
        spinnerMonthlyRule.adapter = spinnerAdapter(
            listOf(
                R.string.recurrence_from_start_date,
                R.string.recurrence_on_day,
                R.string.recurrence_on_day_of_week,
            ),
        )
        spinnerWeekIndex.adapter = spinnerAdapterFromStrings(
            (0..4).map { RecurrenceFrequencyUi.weekIndexTitle(it) },
        )
        spinnerDayOfWeek.adapter = spinnerAdapterFromStrings(
            DayOfWeek.values().map { RecurrenceFrequencyUi.dayShort(it) },
        )
    }

    private fun spinnerAdapter(stringResIds: List<Int>): CommonSpinnerAdapter =
        spinnerAdapterFromStrings(stringResIds.map { MainActivity.ui!!.getString(it) })

    private fun spinnerAdapterFromStrings(items: List<String>): CommonSpinnerAdapter {
        val spinnerItems = ArrayList<CommonSpinnerItem>()
        for (item in items) spinnerItems.add(CommonSpinnerItem(item))
        return CommonSpinnerAdapter(context, spinnerItems)
    }

    private fun initIntervalListener() {
        etInterval.addTextChangedListener(object : SimpleTextWatcher() {
            override fun afterTextChanged(s: Editable?) {
                if (binding) return
                val interval = s?.toString()?.toIntOrNull()
                if (interval != null && interval > 0) frequency = frequency.withInterval(interval)
            }
        })
    }

    private fun initFrequencyListener() {
        spinnerFrequency.onSelected { position ->
            frequency = frequency.withType(position)
            render()
        }
    }

    private fun initMonthlyListeners() {
        spinnerMonthlyRule.onSelected { position ->
            val monthly = frequency as? RecurrenceFrequency.Monthly
            if (monthly != null) {
                frequency = monthly.copy(config = monthlyConfigFor(position, monthly.config))
                render()
            }
        }
        etDayOfMonth.addTextChangedListener(object : SimpleTextWatcher() {
            override fun afterTextChanged(s: Editable?) {
                if (binding) return
                val day = s?.toString()?.toIntOrNull()?.coerceIn(1, 31)
                val monthly = frequency as? RecurrenceFrequency.Monthly
                val config = monthly?.config as? RecurrenceFrequency.Monthly.Config.OnDay
                if (day != null && monthly != null && config != null) {
                    frequency = monthly.copy(config = config.copy(dayOfMonth = day))
                }
            }
        })
        spinnerWeekIndex.onSelected { position ->
            val monthly = frequency as? RecurrenceFrequency.Monthly
            val config = monthly?.config as? RecurrenceFrequency.Monthly.Config.OnDayOfWeek
            if (monthly != null && config != null) {
                frequency = monthly.copy(config = config.copy(weekIndex = position))
            }
        }
        spinnerDayOfWeek.onSelected { position ->
            val monthly = frequency as? RecurrenceFrequency.Monthly
            val config = monthly?.config as? RecurrenceFrequency.Monthly.Config.OnDayOfWeek
            if (monthly != null && config != null) {
                frequency = monthly.copy(config = config.copy(dayOfWeek = DayOfWeek.values()[position]))
            }
        }
    }

    private fun initDayListeners() {
        for (i in dayViews.indices) {
            set(dayViews[i]) { toggleDay(DayOfWeek.values()[i]) }
        }
    }

    private fun monthlyConfigFor(
        position: Int,
        current: RecurrenceFrequency.Monthly.Config?,
    ): RecurrenceFrequency.Monthly.Config? = when (position) {
        1 ->
            current as? RecurrenceFrequency.Monthly.Config.OnDay
                ?: RecurrenceFrequency.Monthly.Config.OnDay(1)

        2 ->
            current as? RecurrenceFrequency.Monthly.Config.OnDayOfWeek
                ?: RecurrenceFrequency.Monthly.Config.OnDayOfWeek(0, DayOfWeek.MONDAY)

        else -> null
    }

    private fun toggleDay(day: DayOfWeek) {
        val weekly = frequency as? RecurrenceFrequency.Weekly
        if (weekly != null) {
            val days = if (day in weekly.dayOfWeekSet) {
                weekly.dayOfWeekSet - day
            } else {
                weekly.dayOfWeekSet + day
            }
            frequency = weekly.copy(dayOfWeekSet = days)
            renderWeeklyDays()
        }
    }

    private fun bind(value: RecurrenceFrequency) {
        binding = true
        frequency = value
        etInterval.setText(String.format(Locale.getDefault(), "%d", value.interval))
        spinnerFrequency.setSelection(typeIndex(value))
        bindMonthly(value)
        binding = false
        render()
    }

    private fun bindMonthly(value: RecurrenceFrequency) {
        val monthly = value as? RecurrenceFrequency.Monthly ?: return
        when (val config = monthly.config) {
            null -> spinnerMonthlyRule.setSelection(0)

            is RecurrenceFrequency.Monthly.Config.OnDay -> {
                spinnerMonthlyRule.setSelection(1)
                etDayOfMonth.setText(String.format(Locale.getDefault(), "%d", config.dayOfMonth))
            }

            is RecurrenceFrequency.Monthly.Config.OnDayOfWeek -> {
                spinnerMonthlyRule.setSelection(2)
                spinnerWeekIndex.setSelection(config.weekIndex)
                spinnerDayOfWeek.setSelection(config.dayOfWeek.ordinal)
            }
        }
    }

    private fun render() {
        val weekly = frequency is RecurrenceFrequency.Weekly
        weeklyDaysContainer.visibility = if (weekly) View.VISIBLE else View.GONE
        if (weekly) renderWeeklyDays()
        val monthly = frequency as? RecurrenceFrequency.Monthly
        monthlyContainer.visibility = if (monthly == null) View.GONE else View.VISIBLE
        renderMonthly(monthly)
    }

    private fun renderMonthly(monthly: RecurrenceFrequency.Monthly?) {
        val config = monthly?.config
        monthlyOnDayContainer.visibility =
            if (config is RecurrenceFrequency.Monthly.Config.OnDay) View.VISIBLE else View.GONE
        monthlyOnDayOfWeekContainer.visibility =
            if (config is RecurrenceFrequency.Monthly.Config.OnDayOfWeek) View.VISIBLE else View.GONE
        if (monthly == null) return
        binding = true
        spinnerMonthlyRule.setSelection(
            when (config) {
                null -> 0
                is RecurrenceFrequency.Monthly.Config.OnDay -> 1
                is RecurrenceFrequency.Monthly.Config.OnDayOfWeek -> 2
            },
        )
        when (config) {
            is RecurrenceFrequency.Monthly.Config.OnDay -> {
                etDayOfMonth.setText(String.format(Locale.getDefault(), "%d", config.dayOfMonth))
            }

            is RecurrenceFrequency.Monthly.Config.OnDayOfWeek -> {
                spinnerWeekIndex.setSelection(config.weekIndex)
                spinnerDayOfWeek.setSelection(config.dayOfWeek.ordinal)
            }

            null -> Unit
        }
        binding = false
    }

    private fun renderWeeklyDays() {
        val weekly = frequency as? RecurrenceFrequency.Weekly
        val selectedDays = weekly?.dayOfWeekSet.orEmpty()
        val ui = MainActivity.ui!!
        for (i in dayViews.indices) {
            val selected = DayOfWeek.values()[i] in selectedDays
            val textView = dayViews[i]
            textView.setBackgroundResource(
                if (selected) R.drawable.bg_day_chip_selected else R.drawable.bg_day_chip_unselected,
            )
            textView.setTextColor(if (selected) ui.colorPrimary else ui.colorPrimaryDark)
        }
    }

    private fun confirm() {
        val interval = etInterval.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 1
        frequency = frequency.withInterval(interval)
        listener?.onValueSet(frequency)
        closeDialog()
    }

    private fun Spinner.onSelected(action: (Int) -> Unit) {
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long,
            ) {
                if (!binding) action(position)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun typeIndex(value: RecurrenceFrequency): Int = when (value) {
        is RecurrenceFrequency.Daily -> 0
        is RecurrenceFrequency.Weekly -> 1
        is RecurrenceFrequency.Monthly -> 2
        is RecurrenceFrequency.Yearly -> 3
    }

    private fun RecurrenceFrequency.withInterval(interval: Int): RecurrenceFrequency = when (this) {
        is RecurrenceFrequency.Daily -> copy(interval = interval)
        is RecurrenceFrequency.Weekly -> copy(interval = interval)
        is RecurrenceFrequency.Monthly -> copy(interval = interval)
        is RecurrenceFrequency.Yearly -> copy(interval = interval)
    }

    private fun RecurrenceFrequency.withType(position: Int): RecurrenceFrequency = when (position) {
        0 -> RecurrenceFrequency.Daily(interval)

        1 -> RecurrenceFrequency.Weekly(
            interval,
            (this as? RecurrenceFrequency.Weekly)?.dayOfWeekSet.orEmpty(),
        )

        2 -> RecurrenceFrequency.Monthly(
            interval,
            (this as? RecurrenceFrequency.Monthly)?.config,
        )

        else -> RecurrenceFrequency.Yearly(interval)
    }

    private abstract class SimpleTextWatcher : TextWatcher {
        override fun beforeTextChanged(
            s: CharSequence?,
            start: Int,
            count: Int,
            after: Int,
        ) = Unit

        override fun onTextChanged(
            s: CharSequence?,
            start: Int,
            before: Int,
            count: Int,
        ) = Unit
    }

    fun interface Listener {
        fun onValueSet(value: RecurrenceFrequency)
    }

    companion object {
        fun open(
            initialValue: RecurrenceFrequency,
            listener: Listener,
        ) {
            val dialog = RecurrenceFrequencyPickerDialog()
            dialog.frequency = initialValue
            dialog.listener = listener
            dialog.openDialog()
        }
    }
}
