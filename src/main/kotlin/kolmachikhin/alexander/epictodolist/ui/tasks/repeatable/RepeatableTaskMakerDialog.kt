package kolmachikhin.alexander.epictodolist.ui.tasks.repeatable

import android.annotation.SuppressLint
import android.view.View
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RecurrenceFrequency
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel
import kolmachikhin.alexander.epictodolist.storage.creator.learning.LearnMessageStorage
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import kolmachikhin.alexander.epictodolist.ui.creator.CreatorLearnDialog
import kolmachikhin.alexander.epictodolist.ui.datetime.TimePickerDialog
import kolmachikhin.alexander.epictodolist.ui.messages.MessageFragment
import kolmachikhin.alexander.epictodolist.ui.tasks.TaskMakerDialog
import kolmachikhin.alexander.epictodolist.util.time.TimeMaster
import kolmachikhin.alexander.epictodolist.util.ui.Clicks.set

class RepeatableTaskMakerDialog :
    TaskMakerDialog<RepeatableTaskModel>(R.layout.repeatable_task_maker_dialog) {

    private lateinit var recurrenceChip: LinearLayout
    private lateinit var ivRecurrenceIcon: ImageView
    private lateinit var tvRecurrenceLabel: TextView
    private lateinit var ivRecurrenceClear: ImageView
    private lateinit var checkNotCreateIfExists: CheckBox
    private lateinit var timeCreationLayout: LinearLayout
    private lateinit var tvTime: TextView
    private var hour = 0
    private var minute = 0

    override fun findViews() {
        super.findViews()
        recurrenceChip = find(R.id.recurrence_chip)
        ivRecurrenceIcon = find(R.id.iv_recurrence_icon)
        tvRecurrenceLabel = find(R.id.tv_recurrence_label)
        ivRecurrenceClear = find(R.id.iv_recurrence_clear)
        checkNotCreateIfExists = find(R.id.check_notCreateIfExists)
        timeCreationLayout = find(R.id.time_creation_layout)
        tvTime = find(R.id.tv_time)
    }

    override fun start() {
        super.start()
        set(recurrenceChip) {
            RecurrenceFrequencyPickerDialog.open(
                model!!.frequency ?: RecurrenceFrequency.Daily(1),
            ) { frequency ->
                model!!.frequency = frequency
                renderRecurrence()
            }
        }
        set(ivRecurrenceClear) {
            model!!.frequency = null
            renderRecurrence()
        }
        set(timeCreationLayout) {
            TimePickerDialog.open { h: Int, m: Int ->
                setTvTime(h, m)
            }
        }
        setTvTime(model!!.copyHour(), model!!.copyMinute())
        checkNotCreateIfExists.isChecked = model!!.notCreateIfExists
        renderRecurrence()
    }

    override fun validate(): Boolean {
        if (model!!.frequency == null) {
            MessageFragment.show(MainActivity.ui!!.getString(R.string.recurrence_required))
            return false
        }
        return true
    }

    override fun done(): RepeatableTaskModel {
        super.done()
        model!!.copyTime = (hour * 60 * 60 * 1000 + minute * 60 * 1000).toLong()
        model!!.notCreateIfExists = checkNotCreateIfExists.isChecked
        return if (modeEdit) {
            MainActivity.core!!.repeatableTasksLogic.update(model!!)
        } else {
            MainActivity.core!!.repeatableTasksLogic.create(model!!)
        }
    }

    private fun renderRecurrence() {
        val frequency = model!!.frequency
        tvRecurrenceLabel.text = RecurrenceFrequencyUi.summary(frequency)
        ivRecurrenceIcon.setImageResource(
            if (frequency == null) R.drawable.ic_add else R.drawable.ic_repeat,
        )
        ivRecurrenceClear.visibility = if (frequency == null) View.GONE else View.VISIBLE
    }

    @SuppressLint("SetTextI18n")
    private fun setTvTime(
        h: Int,
        m: Int,
    ) {
        val timeMaster = TimeMaster()
        timeMaster.hour = h
        timeMaster.minute = m
        tvTime.text =
            MainActivity.ui!!.getString(R.string.autocopy_time) + ": " + timeMaster.timeText
        hour = h
        minute = m
    }

    companion object {
        fun open(onDoneListener: OnDoneListener<RepeatableTaskModel>) {
            val maker = RepeatableTaskMakerDialog()
            maker.setModeCreate()
            maker.onDoneListener = onDoneListener
            maker.model = RepeatableTaskModel()
            maker.openDialog()
            CreatorLearnDialog.openIfNotLearned(LearnMessageStorage.REPEATABLE_TASK_MAKER)
        }

        fun open(
            task: RepeatableTaskModel?,
            onDoneListener: OnDoneListener<RepeatableTaskModel>,
        ) {
            val maker = RepeatableTaskMakerDialog()
            maker.setModeEdit()
            maker.onDoneListener = onDoneListener
            maker.model = task
            maker.openDialog()
        }
    }
}
