package kolmachikhin.alexander.epictodolist.database.tasks.repeatable

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface RepeatableTasksDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun save(model: RepeatableTaskModel)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun saveList(list: List<RepeatableTaskModel>)

    @Delete
    fun delete(model: RepeatableTaskModel)

    @Query("DELETE FROM repeatable_tasks")
    fun clear()

    @Query("SELECT * FROM repeatable_tasks")
    fun getLiveList(): LiveData<List<RepeatableTaskModel>>
}
