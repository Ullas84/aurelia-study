package com.aurelia.study.data.cache

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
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
    @androidx.room.Query("SELECT * FROM resources ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<ResourceEntity>>

    @Upsert
    suspend fun upsert(resource: ResourceEntity)

    @androidx.room.Query("DELETE FROM resources")
    suspend fun clear()

    @androidx.room.Query("DELETE FROM resources WHERE id = :id")
    suspend fun delete(id: String)
}

/**
 * Derived cache only. The workspace sidecars are the source of truth; this
 * database can be deleted and rebuilt from data/index.json at any time.
 */
@Database(
    entities = [ResourceEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class StudyDatabase : RoomDatabase() {
    abstract fun resourceDao(): ResourceDao
}
