package com.dwellora.app.feature.build.data

import androidx.room.withTransaction
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.design.data.*
import com.dwellora.app.feature.projects.data.toEntity
import com.dwellora.app.feature.projects.data.RoomRequirementEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

class OfflineWorkspaceRepository @Inject constructor(private val database:DwelloraDatabase,private val dao:WorkspaceDao):WorkspaceRepository {
    override fun observe(id:String)=dao.observe(id).map { record -> withContext(Dispatchers.Default) { record?.let(WorkspaceCodec::fromRecord) } }
    override suspend fun get(id:String)=withContext(Dispatchers.Default) { dao.get(id)?.let(WorkspaceCodec::fromRecord) }
    override suspend fun savePlan(id:String,plan:PlanDocument,expectedRevision:Long):PlanDocument=withContext(Dispatchers.IO) {
        PlanRules.requireValid(plan)
        database.withTransaction {
            require(dao.get(id)!=null) { "This project no longer exists." }
            val old=dao.plan(id)
            require((old?.revision?:0)==expectedRevision) { "This design changed in another window. Reload before saving." }
            val saved=plan.copy(schemaVersion=3,revision=expectedRevision+1)
            dao.savePlan(PlanDocumentEntity(id,saved.revision,WorkspaceCodec.encode(saved)))
            database.draftDao().delete(id)
            saved
        }
    }
    override suspend fun saveSolarStudy(id:String,value:SolarStudy?,expectedRevision:Long)=withContext(Dispatchers.IO) {
        value?.requireValid()
        database.withTransaction {
            require(database.draftDao().header(id)==null){"Save or reload your 2D draft before changing the sun-study site."}
            val plan=workspace(id).plan
            savePlan(id,plan.copy(solarStudy=value),expectedRevision)
            Unit
        }
    }
    override suspend fun draft(id:String):DesignDraft?=withContext(Dispatchers.IO) {
        database.withTransaction {
            val drafts=database.draftDao()
            val header=drafts.header(id)?:return@withTransaction null
            val steps=drafts.steps(id)
            require(steps.size in 1..51 && header.cursor in steps.indices && steps.indices.all{steps[it].position==it}) { "The recovered draft history is incomplete. Reload the saved design to discard it." }
            val plans=steps.map{WorkspaceCodec.decode<PlanDocument>(it.payload)}
            val state=PlanHistoryState(plans[header.cursor],plans.take(header.cursor),plans.drop(header.cursor+1).reversed())
            PlanHistory.restore(state)
            DesignDraft(header.baseRevision,state,header.updatedAt)
        }
    }
    override suspend fun saveDraft(id:String,draft:DesignDraft)=withContext(Dispatchers.IO) {
        PlanHistory.restore(draft.history)
        val timeline=draft.history.past+draft.history.current+draft.history.future.reversed()
        val steps=timeline.mapIndexed{i,plan->DesignDraftStepEntity(id,i,WorkspaceCodec.encode(plan))}
        require(steps.all{it.payload.length<=2_000_000}) { "This draft is too large." }
        database.withTransaction {
            require(database.projectDao().getById(id)!=null) { "This project no longer exists." }
            val drafts=database.draftDao()
            drafts.saveHeader(DesignDraftEntity(id,draft.baseRevision,draft.history.past.size,draft.updatedAt))
            drafts.clearSteps(id);drafts.insertSteps(steps)
        }
    }
    override suspend fun discardDraft(id:String)=database.draftDao().delete(id)
    override suspend fun setARReference(id:String,value:ARReferenceImage?)=withContext(Dispatchers.IO) {
        value?.requireValid()
        database.withTransaction {
            require(database.projectDao().getById(id)!=null){"This project no longer exists."}
            if(value==null)dao.deleteARReference(id)else dao.saveARReference(ARReferenceEntity(id,WorkspaceCodec.encode(value)))
        }
    }
    private suspend fun workspace(id:String)=dao.get(id)?.let(WorkspaceCodec::fromRecord) ?: error("This project no longer exists.")
    override suspend fun saveTask(id:String,task:ConstructionTask)=withContext(Dispatchers.IO) {
        ConstructionRules.validateTask(task)
        database.withTransaction {
            val w=workspace(id)
            TaskDependencies.requireValid(w.tasks.filterNot{it.id==task.id}+task)
            require(w.tasks.size<320 || w.tasks.any{it.id==task.id}) { "The task limit has been reached." }
            dao.saveTask(ConstructionTaskEntity(task.id,id,WorkspaceCodec.encode(task)))
        }
    }
    override suspend fun deleteTask(id:String,taskId:String)=database.withTransaction {
        require(workspace(id).tasks.none{taskId in it.dependsOn}){"Remove this task from dependent tasks before deleting it."}
        dao.deleteTask(id,taskId)
    }
    override suspend fun saveBudget(id:String,line:BudgetLine)=withContext(Dispatchers.IO) {
        ConstructionRules.validateBudget(line)
        database.withTransaction { val w=workspace(id); require(w.budget.size<200 || w.budget.any{it.id==line.id})
            dao.saveBudget(BudgetLineEntity(line.id,id,WorkspaceCodec.encode(line))) }
    }
    override suspend fun deleteBudget(id:String,lineId:String)=dao.deleteBudget(id,lineId)
    override suspend fun deleteSnapshot(id:String,snapshotId:String)=dao.deleteSnapshot(id,snapshotId)
    override suspend fun capture(id:String,title:String)=withContext(Dispatchers.IO) {
        require(title.trim().length in 1..100)
        database.withTransaction {
            val w=workspace(id);require(w.snapshots.size<40) { "This project already has 40 site snapshots." }
            dao.insertSnapshot(SiteSnapshotEntity(UUID.randomUUID().toString(),id,title.trim(),System.currentTimeMillis(),
                WorkspaceCodec.encode(SnapshotState(w.plan,w.tasks,w.budget))))
        }
    }
    override suspend fun savePhoto(id:String,photo:SitePhoto)=withContext(Dispatchers.IO) {
        require(PlanRules.safeAssetName(photo.fileName) && photo.caption.length<=200)
        database.withTransaction { val w=workspace(id);require(w.photos.size<40 || w.photos.any{it.id==photo.id}) { "The photo limit has been reached." }
            ConstructionRules.requireValidPhotos(w.photos.filterNot{it.id==photo.id}+photo)
            dao.savePhoto(SitePhotoEntity(photo.id,id,WorkspaceCodec.encode(photo))) }
    }
    override suspend fun deletePhoto(id:String,photoId:String)=database.withTransaction {
        workspace(id).photos.filter{it.alignment?.referencePhotoId==photoId}.forEach{photo->
            dao.savePhoto(SitePhotoEntity(photo.id,id,WorkspaceCodec.encode(photo.copy(alignment=null))))
        }
        dao.deletePhoto(id,photoId)
    }
    override suspend fun saveMaintenance(id:String,item:MaintenanceItem)=withContext(Dispatchers.IO) {
        require(item.title.trim().length in 2..100 && item.repeatMonths in 0..60 && item.dueEpochDay in 0..100_000)
        database.withTransaction { val w=workspace(id);require(w.maintenance.size<100 || w.maintenance.any{it.id==item.id})
            dao.saveMaintenance(MaintenanceEntity(item.id,id,WorkspaceCodec.encode(item))) }
    }
    override suspend fun completeMaintenance(id:String,itemId:String)=withContext(Dispatchers.IO) {
        database.withTransaction {
            val w=workspace(id); val item=w.maintenance.firstOrNull{it.id==itemId}?:error("This reminder no longer exists.")
            require(item.completedEpochDay==null) { "This reminder was already completed." }
            val today=LocalDate.now()
            dao.saveMaintenance(MaintenanceEntity(item.id,id,WorkspaceCodec.encode(item.copy(completedEpochDay=today.toEpochDay()))))
            ConstructionRules.nextMaintenance(item,today)?.let { next ->
                require(w.maintenance.size<100) { "Remove old reminders before scheduling another recurrence." }
                dao.saveMaintenance(MaintenanceEntity(next.id,id,WorkspaceCodec.encode(next)))
            }
            Unit
        }
    }
    override suspend fun deleteMaintenance(id:String,itemId:String)=dao.deleteMaintenance(id,itemId)
    override suspend fun importWorkspace(workspace:ProjectWorkspace):String=withContext(Dispatchers.IO) {
        ConstructionRules.validateArchive(ProjectArchive(workspace=workspace))
        database.withTransaction {
            val project=workspace.project
            require(database.projectDao().getById(project.id)==null) { "A project with this identifier already exists." }
            database.projectDao().save(project.toEntity(),project.additionalRooms.map{RoomRequirementEntity(project.id,it.type.name,it.count)})
            val plan=workspace.plan.copy(revision=1)
            dao.savePlan(PlanDocumentEntity(project.id,1,WorkspaceCodec.encode(plan)))
            workspace.tasks.forEach{dao.saveTask(ConstructionTaskEntity(it.id,project.id,WorkspaceCodec.encode(it)))}
            workspace.budget.forEach{dao.saveBudget(BudgetLineEntity(it.id,project.id,WorkspaceCodec.encode(it)))}
            workspace.snapshots.forEach{dao.insertSnapshot(SiteSnapshotEntity(it.id,project.id,it.title,it.recordedAt,WorkspaceCodec.encode(it.state)))}
            workspace.photos.forEach{dao.savePhoto(SitePhotoEntity(it.id,project.id,WorkspaceCodec.encode(it)))}
            workspace.maintenance.forEach{dao.saveMaintenance(MaintenanceEntity(it.id,project.id,WorkspaceCodec.encode(it)))}
            workspace.arReference?.let{dao.saveARReference(ARReferenceEntity(project.id,WorkspaceCodec.encode(it)))}
            project.id
        }
    }
}
