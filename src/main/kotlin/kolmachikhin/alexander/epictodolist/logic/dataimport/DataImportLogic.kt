package kolmachikhin.alexander.epictodolist.logic.dataimport

import android.net.Uri
import android.util.Log
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import kolmachikhin.alexander.epictodolist.App.Companion.runOnBackgroundThread
import kolmachikhin.alexander.epictodolist.App.Companion.runOnMainThread
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import java.io.File

class DataImportLogic(core: Core) : Logic(core) {

    fun importData(
        uri: Uri,
        callback: ImportDataCallback,
    ) {
        runOnBackgroundThread {
            try {
                val json = readJson(uri)
                backupCurrentState()
                core.notificationsLogic.cancelAll()
                core.repeatableTasksLogic.cancelAll()
                core.challengesLogic.cancelAll()
                core.appStateLogic.applyAppStateFromJson(json)
                runOnMainThread { callback.onCompleted() }
            } catch (expected: Throwable) {
                core.restartLogic.checkAll()
                runOnMainThread { callback.onError(expected) }
            }
        }
    }

    private fun readJson(uri: Uri): JsonObject {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException(getString(R.string.import_error_invalid_file))
        val json = stream.bufferedReader(Charsets.UTF_8).use { reader ->
            Gson().fromJson(reader, JsonObject::class.java)
        }
        return json ?: throw IllegalArgumentException(getString(R.string.import_error_invalid_file))
    }

    private fun backupCurrentState() {
        val backupDir = File(context.filesDir, BACKUP_DIR)
        if (!backupDir.exists() && !backupDir.mkdirs()) {
            throw IllegalStateException(getString(R.string.import_error_backup_failed))
        }
        val backupFile = File(backupDir, "epic_backup_${System.currentTimeMillis()}.json")
        val json = GsonBuilder()
            .setPrettyPrinting()
            .create()
            .toJson(core.appStateLogic.appStateJson())
        backupFile.writeText(json)
        Log.i(TAG, "Import backup: ${backupFile.absolutePath}")
    }

    override fun postInit() {}

    override fun attachRef() {
        ready()
    }

    interface ImportDataCallback {
        fun onCompleted()
        fun onError(throwable: Throwable)
    }

    companion object {
        private const val TAG = "EpicTodoList"
        private const val BACKUP_DIR = "import_backups"
    }
}
