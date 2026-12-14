package kolmachikhin.alexander.epictodolist.ui.tasks.repeatable

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel
import kolmachikhin.alexander.epictodolist.logic.Observer
import kolmachikhin.alexander.epictodolist.logic.tasks.repeatable.RepeatableTasksLogic
import kolmachikhin.alexander.epictodolist.storage.creator.learning.LearnMessageStorage
import kolmachikhin.alexander.epictodolist.storage.products.FeaturesStorage
import kolmachikhin.alexander.epictodolist.ui.MainActivity
import kolmachikhin.alexander.epictodolist.ui.UIFragment
import kolmachikhin.alexander.epictodolist.ui.animations.Animations
import kolmachikhin.alexander.epictodolist.ui.creator.CreatorLearnDialog
import kolmachikhin.alexander.epictodolist.ui.drag.DragHelper
import kolmachikhin.alexander.epictodolist.ui.drag.ModelOrderManager
import kolmachikhin.alexander.epictodolist.ui.products.LockedProductFragment
import kolmachikhin.alexander.epictodolist.util.ui.Clicks.set
import java.lang.ref.WeakReference

class RepeatableTasksFragment(container: ViewGroup) :
    UIFragment(R.layout.repeatable_tasks_fragment, container) {

    private val orderManager =
        ModelOrderManager<RepeatableTaskModel>(context, "RepeatableTasksFragment")
    private lateinit var buttonCreate: ImageView
    private lateinit var unlockContainer: FrameLayout
    private lateinit var rvContainer: FrameLayout
    private lateinit var repeatableTasksRVFragment: RepeatableTasksRVFragment
    private var refreshListener: Observer.Listener<RepeatableTaskModel>? = null

    override fun findViews() {
        buttonCreate = find(R.id.button_create)
        rvContainer = find(R.id.rv_container)
        unlockContainer = find(R.id.unlock_container)
    }

    override fun start() {
        set(buttonCreate) {
            RepeatableTaskMakerDialog.open {}
        }

        if (MainActivity.core!!.productsLogic.isRepeatableTasksUnlocked) {
            setTasks()
        } else {
            buttonCreate.visibility = View.GONE
            LockedProductFragment.open(
                MainActivity.core!!.productsLogic.getFeature(FeaturesStorage.REPEATABLE_TASKS_ID),
                unlockContainer,
            ) {
                if (MainActivity.core!!.productsLogic.isRepeatableTasksUnlocked) {
                    setTasks()
                    unlockContainer.visibility = View.GONE
                    buttonCreate.visibility = View.VISIBLE
                }
            }
        }

        CreatorLearnDialog.openIfNotLearned(LearnMessageStorage.REPEATABLE_TASKS_NAV)
    }

    fun setTasks() {
        repeatableTasksRVFragment = RepeatableTasksRVFragment(rvContainer)
        repeatableTasksRVFragment.list =
            orderManager.sorted(MainActivity.core!!.repeatableTasksLogic.repeatableTasks)
        repeatableTasksRVFragment.replace()
        DragHelper.addDrag(repeatableTasksRVFragment, orderManager)
        registerObserver()
    }

    private fun registerObserver() {
        refreshListener?.let { removeObserver(it) }
        val reference = WeakReference(this)
        val listener = Observer.Listener<RepeatableTaskModel> { reference.get()?.refreshTasks() }
        refreshListener = listener
        MainActivity.core!!.repeatableTasksLogic.observer
            .addListener(RepeatableTasksLogic.CREATE, listener)
            .addListener(RepeatableTasksLogic.UPDATE, listener)
            .addListener(RepeatableTasksLogic.DELETE, listener)
    }

    private fun removeObserver(listener: Observer.Listener<RepeatableTaskModel>) {
        MainActivity.core?.repeatableTasksLogic?.observer
            ?.removeListener(RepeatableTasksLogic.CREATE, listener)
        MainActivity.core?.repeatableTasksLogic?.observer
            ?.removeListener(RepeatableTasksLogic.UPDATE, listener)
        MainActivity.core?.repeatableTasksLogic?.observer
            ?.removeListener(RepeatableTasksLogic.DELETE, listener)
    }

    private fun refreshTasks() {
        if (!::repeatableTasksRVFragment.isInitialized) return
        repeatableTasksRVFragment.replaceList(
            orderManager.sorted(MainActivity.core!!.repeatableTasksLogic.repeatableTasks),
        )
    }

    override fun remove() {
        refreshListener?.let { removeObserver(it) }
        refreshListener = null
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
