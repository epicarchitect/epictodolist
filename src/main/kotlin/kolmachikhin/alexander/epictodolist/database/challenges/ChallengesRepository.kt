package kolmachikhin.alexander.epictodolist.database.challenges

import android.content.Context
import androidx.lifecycle.map
import kolmachikhin.alexander.epictodolist.database.AppDatabase

class ChallengesRepository internal constructor(context: Context) {

    private val dao = AppDatabase.getInstance(context).challengesDao()
    val liveList = dao.getLiveList().map { ArrayList(it) }

    companion object {
        var instance: ChallengesRepository? = null

        fun getInstance(context: Context): ChallengesRepository {
            if (instance == null) instance = ChallengesRepository(context.applicationContext)
            return instance!!
        }
    }
}
