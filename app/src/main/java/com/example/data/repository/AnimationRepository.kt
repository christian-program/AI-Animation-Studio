package com.example.data.repository

import com.example.data.local.AnimationDao
import com.example.data.model.AnimationProject
import kotlinx.coroutines.flow.Flow

class AnimationRepository(private val animationDao: AnimationDao) {
    val allProjects: Flow<List<AnimationProject>> = animationDao.getAllProjects()

    suspend fun saveProject(project: AnimationProject): Long {
        return animationDao.insertProject(project)
    }

    suspend fun getProjectById(id: Long): AnimationProject? {
        return animationDao.getProjectById(id)
    }

    suspend fun updateProject(project: AnimationProject) {
        animationDao.updateProject(project)
    }

    suspend fun deleteProject(project: AnimationProject) {
        animationDao.deleteProject(project)
    }

    suspend fun deleteProjectById(id: Long) {
        animationDao.deleteProjectById(id)
    }
}
