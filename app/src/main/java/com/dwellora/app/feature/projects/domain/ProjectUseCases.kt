package com.dwellora.app.feature.projects.domain

import javax.inject.Inject

class ObserveProjects @Inject constructor(private val repository: ProjectRepository) {
    operator fun invoke() = repository.observeProjects()
}
class ObserveProject @Inject constructor(private val repository: ProjectRepository) {
    operator fun invoke(id: String) = repository.observeProject(id)
}
class GetProject @Inject constructor(private val repository: ProjectRepository) {
    suspend operator fun invoke(id: String) = repository.getProject(id)
}
class SaveProject @Inject constructor(private val repository: ProjectRepository) {
    suspend operator fun invoke(project: HouseProject) {
        val normalized = project.copy(name = project.name.trim())
        val errors = ProjectValidator().validate(normalized)
        if (errors.isNotEmpty()) throw InvalidProjectException(errors)
        val old=repository.getProject(project.id)
        if(old!=null && old.currencyCode!=project.currencyCode)throw InvalidProjectException(mapOf("currency" to "A project's currency is fixed when it is created. Create a separate project for another currency."))
        repository.save(normalized)
    }
}
class DeleteProject @Inject constructor(private val repository: ProjectRepository) {
    suspend operator fun invoke(id: String) = repository.delete(id)
}
