package com.dwellora.app.feature.projects.domain

import com.dwellora.app.feature.build.domain.WorkspaceRepository
import javax.inject.Inject

interface ProjectAssetStore {
    suspend fun deleteAll(names:Set<String>)
}

/** Remove database state first; file cleanup can never resurrect a deleted workspace. */
class DeleteWorkspace @Inject constructor(private val repository:WorkspaceRepository,
    private val delete:DeleteProject,private val assets:ProjectAssetStore){
    suspend operator fun invoke(id:String){
        val workspace=repository.get(id)
        val draft=repository.draft(id)
        val names=buildSet{
            workspace?.plan?.allBlueprints()?.forEach{add(it.fileName)}
            workspace?.photos?.forEach{add(it.fileName)}
            workspace?.arReference?.let{add(it.fileName)}
            workspace?.snapshots?.forEach{it.state.plan.allBlueprints().forEach{image->add(image.fileName)}}
            draft?.history?.let{history->(history.past+history.current+history.future).forEach{plan->plan.allBlueprints().forEach{add(it.fileName)}}}
        }
        delete(id)
        assets.deleteAll(names)
    }
}
