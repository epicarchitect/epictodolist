package kolmachikhin.alexander.epictodolist.logic.store

import android.app.Activity
import kolmachikhin.alexander.epictodolist.BuildConfig
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import kolmachikhin.alexander.epictodolist.util.store.StoreLinks
import java.lang.ref.WeakReference

class StoreLogic(core: Core) : Logic(core) {

    private val platform = StorePlatformImpl(context)
    private val updateListeners = ArrayList<WeakReference<(Boolean) -> Unit>>()

    init {
        platform.setStoreUpdateListener { notifyUpdateListeners() }
        RemoteConfigStore.load { notifyUpdateListeners() }
    }

    val isUpdateAvailable: Boolean
        get() = platform.isStoreUpdateAvailable || isRuStoreUpdateAvailable

    private val isRuStoreUpdateAvailable: Boolean
        get() = StoreLinks.isRuStoreInstalled(context) &&
            (RemoteConfigStore.ruStoreVersionCode ?: 0) > BuildConfig.VERSION_CODE

    override fun postInit() = ready()

    override fun attachRef() = Unit

    fun addUpdateListener(listener: (Boolean) -> Unit) {
        updateListeners.removeAll { it.get() == null }
        updateListeners.add(WeakReference(listener))
        listener(isUpdateAvailable)
    }

    fun removeUpdateListener(listener: (Boolean) -> Unit) {
        updateListeners.removeAll { it.get() == null || it.get() == listener }
    }

    fun onResume() {
        platform.checkForUpdate()
        notifyUpdateListeners()
    }

    fun requestUpdate(activity: Activity) {
        when {
            platform.isStoreUpdateAvailable -> platform.requestStoreUpdate(activity)
            isRuStoreUpdateAvailable -> StoreLinks.openRuStore(activity, activity.packageName)
        }
    }

    fun requestReview(activity: Activity) {
        platform.requestReview(activity)
    }

    private fun notifyUpdateListeners() {
        updateListeners.removeAll { it.get() == null }
        for (reference in updateListeners) {
            reference.get()?.invoke(isUpdateAvailable)
        }
    }
}
