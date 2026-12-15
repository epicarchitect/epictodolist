package kolmachikhin.alexander.epictodolist.ui.tasks.current

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.appwidget.tasks.TaskListWidget.Companion.update
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTaskModel
import kolmachikhin.alexander.epictodolist.logic.Observer
import kolmachikhin.alexander.epictodolist.logic.tasks.current.CurrentTasksLogic
import kolmachikhin.alexander.epictodolist.storage.creator.learning.LearnMessageStorage
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import kolmachikhin.alexander.epictodolist.ui.UIFragment
import kolmachikhin.alexander.epictodolist.ui.animations.Animations
import kolmachikhin.alexander.epictodolist.ui.creator.CreatorLearnDialog
import kolmachikhin.alexander.epictodolist.ui.drag.DragHelper
import kolmachikhin.alexander.epictodolist.ui.drag.ModelOrderManager
import kolmachikhin.alexander.epictodolist.ui.hero.PermissionHintDialog
import kolmachikhin.alexander.epictodolist.ui.hero.ReminderPermissions
import kolmachikhin.alexander.epictodolist.util.ui.Clicks.set
import java.lang.ref.WeakReference

class CurrentTasksFragment(container: ViewGroup) :
    UIFragment(R.layout.current_tasks_fragment, container) {

    private val orderManager = ModelOrderManager<CurrentTaskModel>(context, "CurrentTasksFragment")
    private lateinit var buttonCreate: ImageView
    private lateinit var rvContainer: FrameLayout
    private lateinit var updateOffer: LinearLayout
    private lateinit var permissionBanner: LinearLayout
    private lateinit var buttonPermissionBannerDismiss: ImageView
    private lateinit var currentTasksRVFragment: CurrentTasksRVFragment
    private var refreshListener: Observer.Listener<CurrentTaskModel>? = null
    private var lifecycleObserver: LifecycleEventObserver? = null
    private val updateOfferListener: (Boolean) -> Unit = { available ->
        updateOffer.visibility = if (available) View.VISIBLE else View.GONE
    }

    override fun findViews() {
        buttonCreate = find(R.id.button_create)
        rvContainer = find(R.id.rv_container)
        updateOffer = find(R.id.update_offer)
        permissionBanner = find(R.id.reminder_permission_banner)
        buttonPermissionBannerDismiss = find(R.id.button_permission_banner_dismiss)
    }

    override fun start() {
        set(buttonCreate) {
            CurrentTaskMakerDialog.open { task: CurrentTaskModel ->
                MainActivity.core!!.currentTasksLogic.create(task)
            }
        }
        set(updateOffer) {
            MainActivity.core!!.storeLogic.requestUpdate(MainActivity.activity!!)
        }
        MainActivity.core!!.storeLogic.addUpdateListener(updateOfferListener)
        setupPermissionBanner()
        setTasks()
        registerObserver()
        CreatorLearnDialog.openIfNotLearned(LearnMessageStorage.CURRENT_TASKS_NAV)
    }

    private fun setTasks() {
        currentTasksRVFragment = CurrentTasksRVFragment(rvContainer)
        refreshTasks()
        currentTasksRVFragment.replace()
        DragHelper.addDrag(currentTasksRVFragment, orderManager) { update(context) }
    }

    private fun registerObserver() {
        val reference = WeakReference(this)
        val listener = Observer.Listener<CurrentTaskModel> { reference.get()?.refreshTasks() }
        refreshListener = listener
        MainActivity.core!!.currentTasksLogic.observer
            .addListener(CurrentTasksLogic.CREATE, listener)
            .addListener(CurrentTasksLogic.UPDATE, listener)
            .addListener(CurrentTasksLogic.DELETE, listener)
    }

    private fun setupPermissionBanner() {
        set(permissionBanner) {
            PermissionHintDialog.open()
        }
        set(buttonPermissionBannerDismiss) {
            ReminderPermissions.dismissBanner(context)
            refreshPermissionBanner()
        }
        val reference = WeakReference(this)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) reference.get()?.refreshPermissionBanner()
        }
        lifecycleObserver = observer
        MainActivity.activity!!.lifecycle.addObserver(observer)
        refreshPermissionBanner()
    }

    private fun refreshPermissionBanner() {
        permissionBanner.visibility =
            if (ReminderPermissions.shouldShowBanner(context, MainActivity.core!!)) {
                View.VISIBLE
            } else {
                View.GONE
            }
    }

    private fun refreshTasks() {
        if (!::currentTasksRVFragment.isInitialized) return
        val sorted = orderManager.sorted(MainActivity.core!!.currentTasksLogic.currentTasks)
        if (currentTasksRVFragment.view.parent != null) {
            currentTasksRVFragment.replaceList(sorted)
        } else {
            currentTasksRVFragment.list = sorted
        }
        refreshPermissionBanner()
    }

    override fun remove() {
        refreshListener?.let { listener ->
            MainActivity.core?.currentTasksLogic?.observer
                ?.removeListener(CurrentTasksLogic.CREATE, listener)
            MainActivity.core?.currentTasksLogic?.observer
                ?.removeListener(CurrentTasksLogic.UPDATE, listener)
            MainActivity.core?.currentTasksLogic?.observer
                ?.removeListener(CurrentTasksLogic.DELETE, listener)
        }
        refreshListener = null
        MainActivity.core?.storeLogic?.removeUpdateListener(updateOfferListener)
        lifecycleObserver?.let { MainActivity.activity?.lifecycle?.removeObserver(it) }
        lifecycleObserver = null
        Animations.hideView(container) { super.remove() }
    }

    override fun replace() {
        Animations.hideView(container) { super.replace() }
    }

    override fun add() {
        super.add()
        Animations.showView(container, null)
    }
}
