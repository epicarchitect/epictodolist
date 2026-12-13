package kolmachikhin.alexander.epictodolist.logic.store

import android.app.Activity

interface StorePlatform {
    val isStoreUpdateAvailable: Boolean

    fun setStoreUpdateListener(listener: (() -> Unit)?)

    fun checkForUpdate()

    fun requestStoreUpdate(activity: Activity)

    fun requestReview(activity: Activity)
}
