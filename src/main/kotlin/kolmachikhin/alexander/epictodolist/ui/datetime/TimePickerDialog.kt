package kolmachikhin.alexander.epictodolist.ui.datetime

import android.content.res.Configuration
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TimePicker
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.ui.Dialog
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import kolmachikhin.alexander.epictodolist.util.ui.Clicks.set

class TimePickerDialog : Dialog<Any?>(R.layout.time_picker_dialog) {

    private lateinit var timePicker: TimePicker
    private lateinit var buttonDone: Button
    private lateinit var dialogFrame: FrameLayout
    private lateinit var pickerContent: LinearLayout
    private var listener: TimePickerListener? = null
    private var hour = -1
    private var minute = -1
    private var lastOrientation = Configuration.ORIENTATION_UNDEFINED

    override fun findViews() {
        super.findViews()
        timePicker = find(R.id.time_picker)
        buttonDone = find(R.id.button_done)
        dialogFrame = find(R.id.dialog_frame)
        pickerContent = find(R.id.picker_content)
    }

    override fun start() {
        super.start()
        lastOrientation = view.resources.configuration.orientation
        updateDialogHeight()
        mainLayout.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
            if (bottom != oldBottom) {
                rebuildPickerIfNeeded()
                updateDialogHeight()
            }
        }
        val is24 = DateFormat.is24HourFormat(view.context)
        timePicker.setIs24HourView(is24)

        if (hour != -1) {
            timePicker.hour = hour
        }

        if (minute != -1) {
            timePicker.minute = minute
        }

        set(buttonDone) {
            listener?.onTimeSet(timePicker.hour, timePicker.minute)
            closeDialog()
        }
    }

    private fun rebuildPickerIfNeeded() {
        val orientation = view.resources.configuration.orientation
        if (orientation == lastOrientation) return
        lastOrientation = orientation

        val parent = timePicker.parent as? ViewGroup ?: return
        val params = timePicker.layoutParams
        val hour = timePicker.hour
        val minute = timePicker.minute
        val index = parent.indexOfChild(timePicker)
        parent.removeView(timePicker)
        val picker = LayoutInflater.from(parent.context)
            .inflate(R.layout.time_picker_view, parent, false) as TimePicker
        picker.setIs24HourView(DateFormat.is24HourFormat(view.context))
        picker.hour = hour
        picker.minute = minute
        parent.addView(picker, index, params)
        timePicker = picker
    }

    private fun updateDialogHeight() {
        val dialogMargins = dialogFrame.layoutParams as ViewGroup.MarginLayoutParams
        val contentMargins = pickerContent.layoutParams as ViewGroup.MarginLayoutParams
        val availableHeight = (
            MainActivity.ui!!.displayMaster.screenHeight -
                dialogMargins.topMargin - dialogMargins.bottomMargin
            ).coerceAtLeast(0)
        val pickerHeight = timePicker.height
        val rowHeight = (buttonDone.parent as? View)?.height ?: 0
        val contentHeight = pickerHeight + rowHeight +
            contentMargins.topMargin + contentMargins.bottomMargin
        val height = if (pickerHeight > 0) minOf(availableHeight, contentHeight) else availableHeight
        if (dialogFrame.layoutParams.height != height) {
            dialogFrame.layoutParams = dialogFrame.layoutParams.apply { this.height = height }
            dialogFrame.post { updateDialogHeight() }
        }
    }

    fun setTimeSetListener(listener: TimePickerListener) {
        this.listener = listener
    }

    fun interface TimePickerListener {
        fun onTimeSet(
            hour: Int,
            minute: Int,
        )
    }

    companion object {

        fun open(
            hour: Int,
            minute: Int,
            listener: TimePickerListener,
        ) {
            val d = TimePickerDialog()
            d.hour = hour
            d.minute = minute
            d.setTimeSetListener(listener)
            d.openDialog()
        }

        fun open(listener: TimePickerListener) {
            open(-1, -1, listener)
        }
    }
}
