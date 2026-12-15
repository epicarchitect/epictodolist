package kolmachikhin.alexander.epictodolist.ui.hero

import android.widget.Button
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.ui.Dialog
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import kolmachikhin.alexander.epictodolist.util.ui.Clicks.set
import java.lang.ref.WeakReference

class PermissionHintDialog : Dialog<Any?>(R.layout.permission_hint_dialog) {

    private lateinit var buttonExact: Button
    private lateinit var buttonBackground: Button
    private lateinit var tvExactStatus: TextView
    private lateinit var tvBackgroundStatus: TextView
    private var lifecycleObserver: LifecycleEventObserver? = null

    override fun findViews() {
        super.findViews()
        buttonExact = find(R.id.button_permission_exact)
        buttonBackground = find(R.id.button_permission_background)
        tvExactStatus = find(R.id.tv_permission_exact_status)
        tvBackgroundStatus = find(R.id.tv_permission_background_status)
    }

    override fun start() {
        super.start()
        tvTitle?.text = MainActivity.ui!!.getString(R.string.permission_hint_title)
        set(buttonExact) {
            closeDialog()
            ReminderPermissions.openExactAlarmSettings(MainActivity.activity!!)
        }
        set(buttonBackground) {
            closeDialog()
            ReminderPermissions.openBackgroundSettings(MainActivity.activity!!)
        }
        val reference = WeakReference(this)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) reference.get()?.refreshStatuses()
        }
        lifecycleObserver = observer
        MainActivity.activity!!.lifecycle.addObserver(observer)
        refreshStatuses()
    }

    private fun refreshStatuses() {
        setStatus(tvExactStatus, ReminderPermissions.isExactAlarmEnabled(context))
        setStatus(tvBackgroundStatus, ReminderPermissions.isBackgroundActivityEnabled(context))
    }

    private fun setStatus(
        view: TextView,
        enabled: Boolean,
    ) {
        val status = context.getString(
            if (enabled) R.string.permission_status_enabled else R.string.permission_status_disabled,
        )
        view.text = context.getString(R.string.permission_status, status)
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (enabled) R.drawable.ic_permission_enabled else R.drawable.ic_permission_disabled,
            0,
            0,
            0,
        )
    }

    override fun closeDialog() {
        removeLifecycleObserver()
        super.closeDialog()
    }

    override fun remove() {
        removeLifecycleObserver()
        super.remove()
    }

    private fun removeLifecycleObserver() {
        lifecycleObserver?.let { MainActivity.activity?.lifecycle?.removeObserver(it) }
        lifecycleObserver = null
    }

    companion object {
        fun open() {
            PermissionHintDialog().openDialog()
        }
    }
}
