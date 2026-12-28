package com.mangotini.plaintimer.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.mangotini.plaintimer.domain.FocusSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val endedAtMillis: Long,
    val durationMinutes: Int
)

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY endedAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: FocusSessionEntity): Long
}

@Database(entities = [FocusSessionEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun focusSessionDao(): FocusSessionDao

    companion object {
        const val NAME = "plain-timer.db"
    }
}

class HistoryRepository(private val dao: FocusSessionDao) {
    val sessions: Flow<List<FocusSession>> = dao.observeAll().map { rows ->
        rows.map { FocusSession(id = it.id, endedAtMillis = it.endedAtMillis, durationMinutes = it.durationMinutes) }
    }

    suspend fun add(session: FocusSession): Long = dao.insert(
        FocusSessionEntity(
            endedAtMillis = session.endedAtMillis,
            durationMinutes = session.durationMinutes
        )
    )
}
