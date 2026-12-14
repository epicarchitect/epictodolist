package kolmachikhin.alexander.epictodolist.database.status

import android.content.Context
import kolmachikhin.alexander.epictodolist.database.AppDatabase
import java.util.concurrent.Callable

class StatusRepository internal constructor(context: Context) {

    private val database = AppDatabase.getInstance(context)
    private val dao = database.statusDao()

    fun save(statusModel: StatusModel) {
        dao.save(statusModel)
    }

    fun updateValues(statusModel: StatusModel): Int = dao.updateValues(
        statusModel.wastedCoins,
        statusModel.earnedCoins,
        statusModel.wastedCrystals,
        statusModel.earnedCrystals,
        statusModel.timeInApp,
    )

    fun allocateNextId(): Int = database.runInTransaction(Callable { nextIdInTransaction() })

    fun nextIdInTransaction(): Int {
        if (dao.get() == null) dao.save(StatusModel())
        dao.incrementIdCounter()
        return dao.get()!!.idCounter
    }

    val status: StatusModel
        get() = dao.get() ?: StatusModel()

    fun clearData() {
        dao.clear()
    }

    companion object {
        var instance: StatusRepository? = null

        fun getInstance(context: Context): StatusRepository {
            if (instance == null) instance = StatusRepository(context.applicationContext)
            return instance!!
        }
    }
}
