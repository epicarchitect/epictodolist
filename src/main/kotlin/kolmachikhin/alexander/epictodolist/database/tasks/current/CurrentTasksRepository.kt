package kolmachikhin.alexander.epictodolist.database.tasks.current

import android.content.Context
import androidx.lifecycle.map
import kolmachikhin.alexander.epictodolist.App
import kolmachikhin.alexander.epictodolist.database.AppDatabase

class CurrentTasksRepository internal constructor(context: Context) {

    private val dao = AppDatabase.getInstance(context).currentTasksDao()
    val liveList = dao.getLiveList().map { ArrayList(it) }

    fun insert(model: CurrentTaskModel) {
        App.runOnBackgroundThread { dao.insert(model) }
    }

    fun update(model: CurrentTaskModel) {
        App.runOnBackgroundThread { dao.update(model) }
    }

    fun delete(model: CurrentTaskModel) {
        App.runOnBackgroundThread { dao.deleteActiveById(model.id) }
    }

    companion object {
        var instance: CurrentTasksRepository? = null

        fun getInstance(context: Context): CurrentTasksRepository {
            if (instance == null) instance = CurrentTasksRepository(context.applicationContext)
            return instance!!
        }
    }
}
