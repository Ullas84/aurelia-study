package com.aurelia.study.data.cache

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "resources")
data class ResourceEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val relativePath: String,
    val subjectId: String?,
    val addedAt: Long,
)

@Dao
interface ResourceDao {
    @Query("SELECT * FROM resources ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<ResourceEntity>>

    @Upsert
    suspend fun upsert(resource: ResourceEntity)

    @Query("DELETE FROM resources")
    suspend fun clear()

    @Query("DELETE FROM resources WHERE id = :id")
    suspend fun delete(id: String)
}

@Entity(tableName = "exams")
data class ExamEntity(
    @PrimaryKey val id: String,
    val title: String,
    val date: Long,
    val subjectId: String?,
    val notes: String,
    val createdAt: Long,
)

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams ORDER BY date ASC, createdAt ASC")
    fun observeAll(): Flow<List<ExamEntity>>

    @Upsert
    suspend fun upsert(exam: ExamEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(exams: List<ExamEntity>)

    @Query("DELETE FROM exams WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM exams")
    suspend fun clear()
}

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val durationMinutes: Int,
    val subjectId: String?,
    val completed: Boolean,
)

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<FocusSessionEntity>>

    @Upsert
    suspend fun upsert(session: FocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sessions: List<FocusSessionEntity>)

    @Query("DELETE FROM focus_sessions")
    suspend fun clear()
}

@Entity(tableName = "check_ins")
data class CheckInEntity(
    @PrimaryKey val date: String,
    val choice: String,
    val note: String,
)

@Dao
interface CheckInDao {
    @Query("SELECT * FROM check_ins ORDER BY date DESC")
    fun observeAll(): Flow<List<CheckInEntity>>

    @Upsert
    suspend fun upsert(checkIn: CheckInEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(checkIns: List<CheckInEntity>)

    @Query("DELETE FROM check_ins WHERE date = :date")
    suspend fun delete(date: String)

    @Query("DELETE FROM check_ins")
    suspend fun clear()
}

/**
 * Derived cache only. The workspace sidecars are the source of truth; this
 * database can be deleted and rebuilt from data/index.json at any time.
 */
@Database(
    entities = [
        ResourceEntity::class,
        ExamEntity::class,
        FocusSessionEntity::class,
        CheckInEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun resourceDao(): ResourceDao
    abstract fun examDao(): ExamDao
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun checkInDao(): CheckInDao
}
