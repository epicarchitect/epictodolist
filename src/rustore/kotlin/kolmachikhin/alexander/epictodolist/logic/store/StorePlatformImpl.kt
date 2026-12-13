package kolmachikhin.alexander.epictodolist.logic.store

import android.app.Activity
import android.content.Context
import android.util.Log
import ru.rustore.sdk.appupdate.listener.InstallStateUpdateListener
import ru.rustore.sdk.appupdate.manager.factory.RuStoreAppUpdateManagerFactory
import ru.rustore.sdk.appupdate.model.AppUpdateInfo
import ru.rustore.sdk.appupdate.model.AppUpdateOptions
import ru.rustore.sdk.appupdate.model.AppUpdateType
import ru.rustore.sdk.appupdate.model.InstallState
import ru.rustore.sdk.appupdate.model.InstallStatus
import ru.rustore.sdk.appupdate.model.UpdateAvailability
import ru.rustore.sdk.core.tasks.OnFailureListener
import ru.rustore.sdk.core.tasks.OnSuccessListener
import ru.rustore.sdk.review.RuStoreReviewManagerFactory
import ru.rustore.sdk.review.model.ReviewInfo

class StorePlatformImpl(context: Context) : StorePlatform {

    private val appUpdateManager = RuStoreAppUpdateManagerFactory.create(context.applicationContext)
    private val flexibleUpdateOptions = AppUpdateOptions.Builder()
        .appUpdateType(AppUpdateType.FLEXIBLE)
        .build()
    private var storeUpdateListener: (() -> Unit)? = null
    private var updateStarted = false
    private var completionStarted = false

    override var isStoreUpdateAvailable = false
        private set

    private val installStateListener = object : InstallStateUpdateListener {
        override fun onStateUpdated(state: InstallState) {
            when (state.installStatus) {
                InstallStatus.DOWNLOADED -> completeUpdate()

                InstallStatus.FAILED, InstallStatus.DOWNLOAD_INTERRUPTED -> {
                    unregisterListener()
                    setStoreUpdateAvailable(true)
                }

                else -> Unit
            }
        }
    }

    override fun setStoreUpdateListener(listener: (() -> Unit)?) {
        storeUpdateListener = listener
    }

    override fun checkForUpdate() {
        appUpdateManager.getAppUpdateInfo()
            .addOnSuccessListener(object : OnSuccessListener<AppUpdateInfo> {
                override fun onSuccess(result: AppUpdateInfo) {
                    handleAppUpdateInfo(result)
                }
            })
            .addOnFailureListener(object : OnFailureListener {
                override fun onFailure(throwable: Throwable) {
                    Log.w("EpicTodoList", "RuStore update check failed", throwable)
                    setStoreUpdateAvailable(false)
                }
            })
    }

    override fun requestStoreUpdate(activity: Activity) {
        if (updateStarted || !isStoreUpdateAvailable) return

        setStoreUpdateAvailable(false)
        appUpdateManager.getAppUpdateInfo()
            .addOnSuccessListener(object : OnSuccessListener<AppUpdateInfo> {
                override fun onSuccess(result: AppUpdateInfo) {
                    if (result.updateAvailability == UpdateAvailability.UPDATE_AVAILABLE &&
                        result.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
                    ) {
                        startUpdate(result)
                    } else {
                        setStoreUpdateAvailable(false)
                    }
                }
            })
            .addOnFailureListener(object : OnFailureListener {
                override fun onFailure(throwable: Throwable) {
                    Log.w("EpicTodoList", "RuStore update request failed", throwable)
                    setStoreUpdateAvailable(true)
                }
            })
    }

    override fun requestReview(activity: Activity) {
        try {
            val reviewManager = RuStoreReviewManagerFactory.create(activity)
            reviewManager.requestReviewFlow()
                .addOnSuccessListener(object : OnSuccessListener<ReviewInfo> {
                    override fun onSuccess(result: ReviewInfo) {
                        reviewManager.launchReviewFlow(result)
                            .addOnFailureListener(object : OnFailureListener {
                                override fun onFailure(throwable: Throwable) {
                                    Log.w("EpicTodoList", "RuStore review launch failed", throwable)
                                }
                            })
                    }
                })
                .addOnFailureListener(object : OnFailureListener {
                    override fun onFailure(throwable: Throwable) {
                        Log.w("EpicTodoList", "RuStore review request failed", throwable)
                    }
                })
        } catch (expected: Exception) {
            Log.w("EpicTodoList", "RuStore review failed", expected)
        }
    }

    private fun handleAppUpdateInfo(info: AppUpdateInfo) {
        when {
            info.installStatus == InstallStatus.DOWNLOADED -> completeUpdate()

            info.installStatus == InstallStatus.DOWNLOADING ||
                info.installStatus == InstallStatus.PENDING ||
                info.installStatus == InstallStatus.INSTALLING ||
                info.updateAvailability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                setStoreUpdateAvailable(false)
                registerListener()
            }

            info.updateAvailability == UpdateAvailability.UPDATE_AVAILABLE &&
                info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) &&
                !updateStarted -> setStoreUpdateAvailable(true)

            else -> setStoreUpdateAvailable(false)
        }
    }

    private fun startUpdate(info: AppUpdateInfo) {
        setStoreUpdateAvailable(false)
        registerListener()
        appUpdateManager.startUpdateFlow(info, flexibleUpdateOptions)
            .addOnSuccessListener(object : OnSuccessListener<Int> {
                override fun onSuccess(result: Int) {
                    if (result != Activity.RESULT_OK) {
                        unregisterListener()
                        setStoreUpdateAvailable(true)
                    }
                }
            })
            .addOnFailureListener(object : OnFailureListener {
                override fun onFailure(throwable: Throwable) {
                    Log.w("EpicTodoList", "RuStore update start failed", throwable)
                    unregisterListener()
                    setStoreUpdateAvailable(true)
                }
            })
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
        appUpdateManager.completeUpdate(flexibleUpdateOptions)
            .addOnFailureListener(object : OnFailureListener {
                override fun onFailure(throwable: Throwable) {
                    Log.w("EpicTodoList", "RuStore update completion failed", throwable)
                }
            })
    }

    private fun setStoreUpdateAvailable(available: Boolean) {
        if (isStoreUpdateAvailable == available) return
        isStoreUpdateAvailable = available
        storeUpdateListener?.invoke()
    }
}
