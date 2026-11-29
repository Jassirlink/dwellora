package com.dwellora.app.feature.projects.domain

import kotlinx.coroutines.flow.Flow

interface ProjectRepository {
    fun observeProjects(): Flow<List<HouseProject>>
    fun observeProject(id: String): Flow<HouseProject?>
    suspend fun getProject(id: String): HouseProject?
    suspend fun save(project: HouseProject)
    suspend fun delete(id: String)
}
