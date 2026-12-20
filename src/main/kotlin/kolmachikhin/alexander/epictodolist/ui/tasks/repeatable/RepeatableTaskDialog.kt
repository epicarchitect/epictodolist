package kolmachikhin.alexander.epictodolist.ui.tasks.repeatable

import android.annotation.SuppressLint
import android.widget.TextView
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import kolmachikhin.alexander.epictodolist.ui.tasks.TaskDialog
import kolmachikhin.alexander.epictodolist.util.time.TimeMaster

class RepeatableTaskDialog : TaskDialog<RepeatableTaskModel>(R.layout.repeatable_task_dialog) {

    private lateinit var tvRepeatDays: TextView
    private lateinit var tvTimeCreation: TextView
    private lateinit var tvNextDateCreate: TextView

    override fun findViews() {
        super.findViews()
        tvRepeatDays = find(R.id.copy_days)
        tvTimeCreation = find(R.id.copy_time)
        tvNextDateCreate = find(R.id.next_date_create)
    }

    override fun start() {
        super.start()
        setRepeatDays()
        setTvTimeCreation()
        setTvNextDateCreate()
    }

    @SuppressLint("SetTextI18n")
    private fun setRepeatDays() {
        tvRepeatDays.text = MainActivity.ui!!.getString(R.string.recurrence) + ": " +
            RecurrenceFrequencyUi.summary(model!!.frequency)
    }

    @SuppressLint("SetTextI18n")
    fun setTvTimeCreation() {
        val master = TimeMaster()
        master.hour = model!!.copyHour()
        master.minute = model!!.copyMinute()
        tvTimeCreation.text =
            MainActivity.ui!!.getString(R.string.autocopy_time) + ": " + master.timeText
    }

    @SuppressLint("SetTextI18n")
    fun setTvNextDateCreate() {
        val nextDate = MainActivity.core!!.repeatableTasksLogic.getNextDateCreate(model!!)
        if (nextDate < 0) {
            tvNextDateCreate.text = MainActivity.ui!!.getString(R.string.next_never)
        } else {
            val timeMaster = TimeMaster()
            timeMaster.timeInMillis = nextDate
            tvNextDateCreate.text =
                MainActivity.ui!!.getString(R.string.next_in) + ": " + timeMaster.timeDateText
        }
    }

    companion object {
        fun open(task: RepeatableTaskModel?) {
            val dialog = RepeatableTaskDialog()
            dialog.model = task
            dialog.openDialog()
            // CreatorLearnDialog.openIfNotLearned(LearnMessageStorage.REPEATABLE_TASK_DIALOG);
        }
    }
}
