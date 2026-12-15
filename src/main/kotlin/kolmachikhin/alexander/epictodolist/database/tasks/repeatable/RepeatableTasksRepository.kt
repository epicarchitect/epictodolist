package kolmachikhin.alexander.epictodolist.database.tasks.repeatable

import android.content.Context
import androidx.lifecycle.map
import kolmachikhin.alexander.epictodolist.database.AppDatabase

class RepeatableTasksRepository internal constructor(context: Context) {

    private val dao = AppDatabase.getInstance(context).repeatableTasksDao()
    val liveList = dao.getLiveList().map { ArrayList(it) }

    companion object {
        var instance: RepeatableTasksRepository? = null

        fun getInstance(context: Context): RepeatableTasksRepository {
            if (instance == null) instance = RepeatableTasksRepository(context.applicationContext)
            return instance!!
        }
    }
}
