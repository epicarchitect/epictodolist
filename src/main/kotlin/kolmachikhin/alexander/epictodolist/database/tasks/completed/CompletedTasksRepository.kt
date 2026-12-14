package kolmachikhin.alexander.epictodolist.database.tasks.completed

import android.content.Context
import androidx.lifecycle.map
import kolmachikhin.alexander.epictodolist.App
import kolmachikhin.alexander.epictodolist.database.AppDatabase

class CompletedTasksRepository internal constructor(context: Context) {

    private val dao = AppDatabase.getInstance(context).completedTasksDao()
    val liveList = dao.getLiveList().map { ArrayList(it) }

    fun getList(): List<CompletedTaskModel> = dao.getList()

    fun insert(model: CompletedTaskModel) {
        App.runOnBackgroundThread { dao.insert(model) }
    }

    fun update(model: CompletedTaskModel) {
        App.runOnBackgroundThread { dao.update(model) }
    }

    companion object {
        var instance: CompletedTasksRepository? = null

        fun getInstance(context: Context): CompletedTasksRepository {
            if (instance == null) instance = CompletedTasksRepository(context.applicationContext)
            return instance!!
        }
    }
}
