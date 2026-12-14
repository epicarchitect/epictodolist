package kolmachikhin.alexander.epictodolist.database.tasks.repeatable

import android.content.Context
import androidx.lifecycle.map
import kolmachikhin.alexander.epictodolist.App
import kolmachikhin.alexander.epictodolist.database.AppDatabase

class RepeatableTasksRepository internal constructor(context: Context) {

    private val dao = AppDatabase.getInstance(context).repeatableTasksDao()
    val liveList = dao.getLiveList().map { ArrayList(it) }

    fun insert(model: RepeatableTaskModel) {
        App.runOnBackgroundThread { dao.insert(model) }
    }

    fun update(model: RepeatableTaskModel) {
        App.runOnBackgroundThread { dao.update(model) }
    }

    fun delete(model: RepeatableTaskModel) {
        App.runOnBackgroundThread { dao.deleteById(model.id) }
    }

    companion object {
        var instance: RepeatableTasksRepository? = null

        fun getInstance(context: Context): RepeatableTasksRepository {
            if (instance == null) instance = RepeatableTasksRepository(context.applicationContext)
            return instance!!
        }
    }
}
