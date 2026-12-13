package kolmachikhin.alexander.epictodolist.logic.store

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.review.ReviewManagerFactory
import kolmachikhin.alexander.epictodolist.util.store.StoreLinks

class StorePlatformImpl(context: Context) : StorePlatform {

    private val context = context.applicationContext
    private val appUpdateManager = AppUpdateManagerFactory.create(this.context)
    private var storeUpdateListener: (() -> Unit)? = null
    private var updateStarted = false
    private var completionStarted = false

    override var isStoreUpdateAvailable = false
        private set

    private val installStateListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADED -> completeUpdate()

            InstallStatus.FAILED, InstallStatus.CANCELED -> {
                unregisterListener()
                setStoreUpdateAvailable(true)
            }

            else -> Unit
        }
    }

    override fun setStoreUpdateListener(listener: (() -> Unit)?) {
        storeUpdateListener = listener
    }

    override fun checkForUpdate() {
        // Продуктовое решение: при установленном RuStore
        // направляем пользователя в RuStore-версию без проверки Play.
        if (StoreLinks.isRuStoreInstalled(context)) {
            setStoreUpdateAvailable(false)
            return
        }

        appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
            when {
                info.installStatus() == InstallStatus.DOWNLOADED -> completeUpdate()

                info.installStatus() == InstallStatus.DOWNLOADING ||
                    info.installStatus() == InstallStatus.PENDING ||
                    info.installStatus() == InstallStatus.INSTALLING ||
                    info.updateAvailability() ==
                    UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                    setStoreUpdateAvailable(false)
                    registerListener()
                }

                info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) &&
                    !updateStarted -> setStoreUpdateAvailable(true)

                else -> setStoreUpdateAvailable(false)
            }
        }.addOnFailureListener { throwable ->
            Log.w("EpicTodoList", "Play update check failed", throwable)
            setStoreUpdateAvailable(false)
        }
    }

    override fun requestStoreUpdate(activity: Activity) {
        if (updateStarted || !isStoreUpdateAvailable) return

        setStoreUpdateAvailable(false)
        appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
            ) {
                startUpdate(info, activity)
            } else {
                setStoreUpdateAvailable(false)
            }
        }.addOnFailureListener { throwable ->
            Log.w("EpicTodoList", "Play update request failed", throwable)
            setStoreUpdateAvailable(true)
        }
    }

    override fun requestReview(activity: Activity) {
        try {
            val reviewManager = ReviewManagerFactory.create(activity)
            reviewManager.requestReviewFlow()
                .addOnSuccessListener { reviewInfo ->
                    reviewManager.launchReviewFlow(activity, reviewInfo)
                        .addOnFailureListener { throwable ->
                            Log.w("EpicTodoList", "Play review launch failed", throwable)
                        }
                }
                .addOnFailureListener { throwable ->
                    Log.w("EpicTodoList", "Play review request failed", throwable)
                }
        } catch (expected: Exception) {
            Log.w("EpicTodoList", "Play review failed", expected)
        }
    }

    private fun startUpdate(
        info: AppUpdateInfo,
        activity: Activity,
    ) {
        setStoreUpdateAvailable(false)
        registerListener()
        val options = AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
        appUpdateManager.startUpdateFlow(info, activity, options)
            .addOnSuccessListener { resultCode ->
                if (resultCode != Activity.RESULT_OK) {
                    unregisterListener()
                    setStoreUpdateAvailable(true)
                }
            }
            .addOnFailureListener { throwable ->
                Log.w("EpicTodoList", "Play update start failed", throwable)
                unregisterListener()
                setStoreUpdateAvailable(true)
            }
    }

    private fun registerListener() {
        if (updateStarted) return
        appUpdateManager.registerListener(installStateListener)
        updateStarted = true
    }

    private fun unregisterListener() {
        if (!updateStarted) return
        appUpdateManager.unregisterListener(installStateListener)
        updateStarted = false
    }

    private fun completeUpdate() {
        if (completionStarted) return
        completionStarted = true
        setStoreUpdateAvailable(false)
        unregisterListener()
        appUpdateManager.completeUpdate()
    }

    private fun setStoreUpdateAvailable(available: Boolean) {
        if (isStoreUpdateAvailable == available) return
        isStoreUpdateAvailable = available
        storeUpdateListener?.invoke()
    }
}
