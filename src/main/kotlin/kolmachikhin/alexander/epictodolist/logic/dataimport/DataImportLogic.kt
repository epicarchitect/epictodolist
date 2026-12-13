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
import java.io.BufferedReader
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
                applyJson(json)
                runOnMainThread { callback.onCompleted() }
            } catch (expected: Throwable) {
                core.restartLogic.checkAll()
                runOnMainThread { callback.onError(expected) }
            }
        }
    }

    fun restoreLastBackup(callback: ImportDataCallback) {
        runOnBackgroundThread {
            try {
                val file = latestBackup()
                    ?: throw IllegalStateException(getString(R.string.import_error_backup_not_found))
                val json = readJson(file)
                backupCurrentState()
                applyJson(json)
                runOnMainThread { callback.onCompleted() }
            } catch (expected: Throwable) {
                core.restartLogic.checkAll()
                runOnMainThread { callback.onError(expected) }
            }
        }
    }

    private fun applyJson(json: JsonObject) {
        core.notificationsLogic.cancelAll()
        core.repeatableTasksLogic.cancelAll()
        core.challengesLogic.cancelAll()
        core.appStateLogic.applyAppStateFromJson(json)
        Core.destroy()
    }

    private fun readJson(uri: Uri): JsonObject {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException(getString(R.string.import_error_invalid_file))
        return readJson(stream.bufferedReader(Charsets.UTF_8))
    }

    private fun readJson(file: File): JsonObject = readJson(file.bufferedReader(Charsets.UTF_8))

    private fun readJson(reader: BufferedReader): JsonObject {
        val json = reader.use { Gson().fromJson(it, JsonObject::class.java) }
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
        pruneBackups(backupDir)
        Log.i(TAG, "Import backup: ${backupFile.absolutePath}")
    }

    private fun latestBackup(): File? = File(context.filesDir, BACKUP_DIR)
        .listFiles()
        ?.filter { it.isFile && it.extension == "json" }
        ?.maxByOrNull { it.lastModified() }

    private fun pruneBackups(backupDir: File) {
        val backups = backupDir
            .listFiles()
            ?.filter { it.isFile && it.extension == "json" }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        for (file in backups.drop(MAX_BACKUPS)) {
            file.delete()
        }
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
        private const val MAX_BACKUPS = 3
    }
}
