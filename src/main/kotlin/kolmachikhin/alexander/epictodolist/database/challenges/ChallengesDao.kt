package kolmachikhin.alexander.epictodolist.database.challenges

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface ChallengesDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insert(model: ChallengeModel): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    fun insertList(list: List<ChallengeModel>)

    @Update
    fun update(model: ChallengeModel): Int

    @Query("DELETE FROM challenges WHERE id = :id")
    fun deleteById(id: Int): Int

    @Query("DELETE FROM challenges")
    fun clear()

    @Query("SELECT * FROM challenges")
    fun getLiveList(): LiveData<List<ChallengeModel>>

    @Query("SELECT * FROM challenges")
    fun getList(): List<ChallengeModel>

    @Query("SELECT * FROM challenges WHERE id = :id")
    fun getById(id: Int): ChallengeModel?
}
