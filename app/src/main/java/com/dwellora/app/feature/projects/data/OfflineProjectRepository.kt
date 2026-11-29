package com.dwellora.app.feature.projects.data

import com.dwellora.app.feature.projects.domain.HouseProject
import com.dwellora.app.feature.projects.domain.ProjectRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.map

class OfflineProjectRepository @Inject constructor(private val dao: ProjectDao) : ProjectRepository {
    override fun observeProjects() = dao.observeAll().map { list -> list.map { it.toDomain() } }
    override fun observeProject(id: String) = dao.observeById(id).map { it?.toDomain() }
    override suspend fun getProject(id: String) = dao.getById(id)?.toDomain()
    override suspend fun save(project: HouseProject) = dao.save(
        project.toEntity(),
        project.additionalRooms.map { RoomRequirementEntity(project.id, it.type.name, it.count) },
    )
    override suspend fun delete(id: String) = dao.delete(id)
}
