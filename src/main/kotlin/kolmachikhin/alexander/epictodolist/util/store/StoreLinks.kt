package kolmachikhin.alexander.epictodolist.util.store

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.net.toUri

object StoreLinks {

    private const val RU_STORE_PACKAGE = "ru.vk.store"
    private const val RU_STORE_SCHEME = "rustore://apps.rustore.ru/app/"
    private const val RU_STORE_WEB = "https://www.rustore.ru/catalog/app/"
    private const val PLAY_SCHEME = "market://details?id="
    private const val PLAY_WEB = "https://play.google.com/store/apps/details?id="

    fun isRuStoreInstalled(context: Context): Boolean = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(RU_STORE_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun openAppInStore(
        activity: Activity,
        packageName: String,
    ) {
        if (isRuStoreInstalled(activity)) {
            openRuStore(activity, packageName)
        } else {
            open(activity, PLAY_SCHEME + packageName, PLAY_WEB + packageName)
        }
    }

    fun openRuStore(
        activity: Activity,
        packageName: String,
    ) {
        open(activity, RU_STORE_SCHEME + packageName, RU_STORE_WEB + packageName)
    }

    private fun open(
        activity: Activity,
        storeUri: String,
        webUri: String,
    ) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, storeUri.toUri()))
        } catch (notFound: ActivityNotFoundException) {
            Log.w("EpicTodoList", notFound.message, notFound)
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, webUri.toUri()))
            } catch (expected: Exception) {
                Log.e("EpicTodoList", expected.message, expected)
            }
        } catch (expected: Exception) {
            Log.e("EpicTodoList", expected.message, expected)
        }
    }
}
