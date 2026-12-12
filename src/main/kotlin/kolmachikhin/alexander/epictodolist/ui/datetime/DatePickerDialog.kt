package kolmachikhin.alexander.epictodolist.ui.datetime

import android.content.res.Configuration
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.DatePicker
import android.widget.FrameLayout
import android.widget.LinearLayout
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.ui.Dialog
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import kolmachikhin.alexander.epictodolist.util.ui.Clicks.set

class DatePickerDialog : Dialog<Any?>(R.layout.date_picker_dialog) {

    private lateinit var datePicker: DatePicker
    private lateinit var buttonDone: Button
    private lateinit var dialogFrame: FrameLayout
    private lateinit var pickerContent: LinearLayout
    private var listener: DatePickerListener? = null
    private var day = -1
    private var month = -1
    private var year = -1
    private var lastOrientation = Configuration.ORIENTATION_UNDEFINED

    override fun findViews() {
        super.findViews()
        datePicker = find(R.id.date_picker)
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
        if (day != -1 && month != -1 && year != -1) {
            datePicker.updateDate(year, month, day)
        }

        set(buttonDone) {
            listener?.onDateSet(datePicker.dayOfMonth, datePicker.month, datePicker.year)
            closeDialog()
        }
    }

    private fun rebuildPickerIfNeeded() {
        val orientation = view.resources.configuration.orientation
        if (orientation == lastOrientation) return
        lastOrientation = orientation

        val parent = datePicker.parent as? ViewGroup ?: return
        val params = datePicker.layoutParams
        val day = datePicker.dayOfMonth
        val month = datePicker.month
        val year = datePicker.year
        val index = parent.indexOfChild(datePicker)
        parent.removeView(datePicker)
        val picker = LayoutInflater.from(parent.context)
            .inflate(R.layout.date_picker_view, parent, false) as DatePicker
        picker.updateDate(year, month, day)
        parent.addView(picker, index, params)
        datePicker = picker
    }

    private fun updateDialogHeight() {
        val dialogMargins = dialogFrame.layoutParams as ViewGroup.MarginLayoutParams
        val contentMargins = pickerContent.layoutParams as ViewGroup.MarginLayoutParams
        val availableHeight = (
            MainActivity.ui!!.displayMaster.screenHeight -
                dialogMargins.topMargin - dialogMargins.bottomMargin
            ).coerceAtLeast(0)
        val pickerHeight = datePicker.height
        val rowHeight = (buttonDone.parent as? View)?.height ?: 0
        val contentHeight = pickerHeight + rowHeight +
            contentMargins.topMargin + contentMargins.bottomMargin
        val height = if (pickerHeight > 0) minOf(availableHeight, contentHeight) else availableHeight
        if (dialogFrame.layoutParams.height != height) {
            dialogFrame.layoutParams = dialogFrame.layoutParams.apply { this.height = height }
            dialogFrame.post { updateDialogHeight() }
        }
    }

    fun setDateSetListener(listener: DatePickerListener) {
        this.listener = listener
    }

    fun interface DatePickerListener {
        fun onDateSet(
            day: Int,
            month: Int,
            year: Int,
        )
    }

    companion object {

        fun open(listener: DatePickerListener) {
            open(-1, -1, -1, listener)
        }

        fun open(
            day: Int,
            month: Int,
            year: Int,
            listener: DatePickerListener,
        ) {
            val d = DatePickerDialog()
            d.day = day
            d.month = month
            d.year = year
            d.setDateSetListener(listener)
            d.openDialog()
        }
    }
}
