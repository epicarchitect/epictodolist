package kolmachikhin.alexander.epictodolist.logic.store

import android.util.Log
import com.google.gson.Gson
import kolmachikhin.alexander.epictodolist.App
import java.net.HttpURLConnection
import java.net.URL

object RemoteConfigStore {

    private const val REMOTE_CONFIG_URL = "https://epicarchitect.github.io/epictodolist/config.json"
    private const val CONNECT_TIMEOUT_MILLIS = 10_000
    private const val READ_TIMEOUT_MILLIS = 10_000

    @Volatile
    var ruStoreVersionCode: Int? = null
        private set

    private var isLoading = false
    private var isLoaded = false
    private val onLoadedListeners = ArrayList<() -> Unit>()

    fun load(onLoaded: () -> Unit) {
        if (isLoaded) {
            onLoaded()
            return
        }
        onLoadedListeners.add(onLoaded)
        if (isLoading) return
        isLoading = true
        App.runOnBackgroundThread {
            val versionCode = try {
                fetchRuStoreVersionCode()
            } catch (expected: Exception) {
                Log.e("EpicTodoList", "Failed to load remote config", expected)
                null
            }
            App.runOnMainThread {
                ruStoreVersionCode = versionCode
                isLoaded = versionCode != null
                isLoading = false
                for (listener in onLoadedListeners) listener()
                onLoadedListeners.clear()
            }
        }
    }

    private fun fetchRuStoreVersionCode(): Int? {
        val connection = URL(REMOTE_CONFIG_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
        connection.readTimeout = READ_TIMEOUT_MILLIS
        try {
            connection.inputStream.bufferedReader().use { reader ->
                val config = Gson().fromJson(reader, RemoteConfig::class.java)
                return config?.ruStoreAppInfo?.versionCode
            }
        } finally {
            connection.disconnect()
        }
    }
}
