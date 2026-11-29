package com.dwellora.app.feature.projects.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ProjectDao {
    @Transaction
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC, id ASC")
    abstract fun observeAll(): Flow<List<ProjectWithRooms>>

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :id")
    abstract fun observeById(id: String): Flow<ProjectWithRooms?>

    @Transaction
    @Query("SELECT * FROM projects WHERE id = :id")
    abstract suspend fun getById(id: String): ProjectWithRooms?

    @Upsert protected abstract suspend fun upsertProject(project: ProjectEntity)
    @Insert protected abstract suspend fun insertRooms(rooms: List<RoomRequirementEntity>)
    @Query("DELETE FROM room_requirements WHERE projectId = :id")
    protected abstract suspend fun deleteRooms(id: String)

    @Transaction
    open suspend fun save(project: ProjectEntity, rooms: List<RoomRequirementEntity>) {
        val old=getById(project.id)?.project
        require(old==null || old.currencyCode==project.currencyCode){"Project currency cannot be changed after creation."}
        upsertProject(project)
        deleteRooms(project.id)
        insertRooms(rooms)
    }

    @Query("DELETE FROM projects WHERE id = :id")
    abstract suspend fun delete(id: String)
}
