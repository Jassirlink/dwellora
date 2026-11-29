package com.dwellora.app.feature.build.data

import androidx.room.*
import com.dwellora.app.feature.projects.data.ProjectEntity
import com.dwellora.app.feature.projects.data.RoomRequirementEntity

@Entity(tableName="plan_documents",foreignKeys=[ForeignKey(entity=ProjectEntity::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class PlanDocumentEntity(@PrimaryKey val projectId:String,val revision:Long,val payload:String)

@Entity(tableName="construction_tasks",foreignKeys=[ForeignKey(entity=ProjectEntity::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)],indices=[Index("projectId")])
data class ConstructionTaskEntity(@PrimaryKey val id:String,val projectId:String,val payload:String)

@Entity(tableName="budget_lines",foreignKeys=[ForeignKey(entity=ProjectEntity::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)],indices=[Index("projectId")])
data class BudgetLineEntity(@PrimaryKey val id:String,val projectId:String,val payload:String)

@Entity(tableName="site_snapshots",foreignKeys=[ForeignKey(entity=ProjectEntity::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)],indices=[Index("projectId")])
data class SiteSnapshotEntity(@PrimaryKey val id:String,val projectId:String,val title:String,val recordedAt:Long,val payload:String)

@Entity(tableName="site_photos",foreignKeys=[ForeignKey(entity=ProjectEntity::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)],indices=[Index("projectId")])
data class SitePhotoEntity(@PrimaryKey val id:String,val projectId:String,val payload:String)

@Entity(tableName="maintenance_items",foreignKeys=[ForeignKey(entity=ProjectEntity::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)],indices=[Index("projectId")])
data class MaintenanceEntity(@PrimaryKey val id:String,val projectId:String,val payload:String)

@Entity(tableName="ar_reference_images",foreignKeys=[ForeignKey(entity=ProjectEntity::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class ARReferenceEntity(@PrimaryKey val projectId:String,val payload:String)

data class WorkspaceAggregate(
    @Embedded val project:ProjectEntity,
    @Relation(parentColumn="id",entityColumn="projectId")val requirements:List<RoomRequirementEntity>,
    @Relation(parentColumn="id",entityColumn="projectId")val designs:List<PlanDocumentEntity>,
    @Relation(parentColumn="id",entityColumn="projectId")val tasks:List<ConstructionTaskEntity>,
    @Relation(parentColumn="id",entityColumn="projectId")val budget:List<BudgetLineEntity>,
    @Relation(parentColumn="id",entityColumn="projectId")val snapshots:List<SiteSnapshotEntity>,
    @Relation(parentColumn="id",entityColumn="projectId")val photos:List<SitePhotoEntity>,
    @Relation(parentColumn="id",entityColumn="projectId")val maintenance:List<MaintenanceEntity>,
    @Relation(parentColumn="id",entityColumn="projectId")val arReferences:List<ARReferenceEntity>,
)

@Dao
interface WorkspaceDao {
    @Upsert suspend fun saveARReference(value:ARReferenceEntity)
    @Query("DELETE FROM ar_reference_images WHERE projectId=:id") suspend fun deleteARReference(id:String)
    @Query("SELECT * FROM maintenance_items") suspend fun maintenanceItems():List<MaintenanceEntity>
    @Transaction @Query("SELECT * FROM projects WHERE id=:id")
    fun observe(id:String):kotlinx.coroutines.flow.Flow<WorkspaceAggregate?>
    @Transaction @Query("SELECT * FROM projects WHERE id=:id")
    suspend fun get(id:String):WorkspaceAggregate?
    @Query("SELECT * FROM plan_documents WHERE projectId=:id") suspend fun plan(id:String):PlanDocumentEntity?
    @Upsert suspend fun savePlan(value:PlanDocumentEntity)
    @Upsert suspend fun saveTask(value:ConstructionTaskEntity)
    @Query("DELETE FROM construction_tasks WHERE projectId=:projectId AND id=:id") suspend fun deleteTask(projectId:String,id:String)
    @Upsert suspend fun saveBudget(value:BudgetLineEntity)
    @Query("DELETE FROM budget_lines WHERE projectId=:projectId AND id=:id") suspend fun deleteBudget(projectId:String,id:String)
    @Query("DELETE FROM site_snapshots WHERE projectId=:projectId AND id=:id") suspend fun deleteSnapshot(projectId:String,id:String)
    @Insert suspend fun insertSnapshot(value:SiteSnapshotEntity)
    @Upsert suspend fun savePhoto(value:SitePhotoEntity)
    @Query("DELETE FROM site_photos WHERE projectId=:projectId AND id=:id") suspend fun deletePhoto(projectId:String,id:String)
    @Upsert suspend fun saveMaintenance(value:MaintenanceEntity)
    @Query("DELETE FROM maintenance_items WHERE projectId=:projectId AND id=:id") suspend fun deleteMaintenance(projectId:String,id:String)
}
