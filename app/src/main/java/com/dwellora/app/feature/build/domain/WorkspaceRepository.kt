package com.dwellora.app.feature.build.domain

import com.dwellora.app.feature.design.domain.PlanDocument
import com.dwellora.app.feature.design.domain.DesignDraft
import kotlinx.coroutines.flow.Flow

interface WorkspaceRepository {
    fun observe(id:String):Flow<ProjectWorkspace?>
    suspend fun get(id:String):ProjectWorkspace?
    suspend fun savePlan(id:String,plan:PlanDocument,expectedRevision:Long):PlanDocument
    suspend fun saveSolarStudy(id:String,value:com.dwellora.app.feature.design.domain.SolarStudy?,expectedRevision:Long)
    suspend fun draft(id:String):DesignDraft?
    suspend fun saveDraft(id:String,draft:DesignDraft)
    suspend fun discardDraft(id:String)
    suspend fun setARReference(id:String,value:ARReferenceImage?)
    suspend fun saveTask(id:String,task:ConstructionTask)
    suspend fun deleteTask(id:String,taskId:String)
    suspend fun saveBudget(id:String,line:BudgetLine)
    suspend fun deleteBudget(id:String,lineId:String)
    suspend fun deleteSnapshot(id:String,snapshotId:String)
    suspend fun capture(id:String,title:String)
    suspend fun savePhoto(id:String,photo:SitePhoto)
    suspend fun deletePhoto(id:String,photoId:String)
    suspend fun saveMaintenance(id:String,item:MaintenanceItem)
    suspend fun completeMaintenance(id:String,itemId:String)
    suspend fun deleteMaintenance(id:String,itemId:String)
    suspend fun importWorkspace(workspace:ProjectWorkspace):String
}
