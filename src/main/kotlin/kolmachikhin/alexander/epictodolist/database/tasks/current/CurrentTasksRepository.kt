package kolmachikhin.alexander.epictodolist.database.tasks.current

import android.content.Context
import androidx.lifecycle.map
import kolmachikhin.alexander.epictodolist.database.AppDatabase

class CurrentTasksRepository internal constructor(context: Context) {

    private val dao = AppDatabase.getInstance(context).currentTasksDao()
    val liveList = dao.getLiveList().map { ArrayList(it) }

    companion object {
        var instance: CurrentTasksRepository? = null

        fun getInstance(context: Context): CurrentTasksRepository {
            if (instance == null) instance = CurrentTasksRepository(context.applicationContext)
            return instance!!
        }
    }
}
