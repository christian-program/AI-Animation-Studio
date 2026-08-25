package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AnimationProject
import kotlinx.coroutines.flow.Flow

@Dao
interface AnimationDao {
    @Query("SELECT * FROM animation_projects ORDER BY timestamp DESC")
    fun getAllProjects(): Flow<List<AnimationProject>>

    @Query("SELECT * FROM animation_projects WHERE id = :id")
    suspend fun getProjectById(id: Long): AnimationProject?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: AnimationProject): Long

    @Update
    suspend fun updateProject(project: AnimationProject)

    @Delete
    suspend fun deleteProject(project: AnimationProject)

    @Query("DELETE FROM animation_projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long)
}
