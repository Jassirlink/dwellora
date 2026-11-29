package com.dwellora.app.feature.design.data

import androidx.room.*
import com.dwellora.app.feature.projects.data.ProjectEntity

@Entity(tableName="design_drafts",foreignKeys=[ForeignKey(entity=ProjectEntity::class,parentColumns=["id"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class DesignDraftEntity(@PrimaryKey val projectId:String,val baseRevision:Long,val cursor:Int,val updatedAt:Long)

@Entity(tableName="design_draft_steps",primaryKeys=["projectId","position"],foreignKeys=[ForeignKey(entity=DesignDraftEntity::class,parentColumns=["projectId"],childColumns=["projectId"],onDelete=ForeignKey.CASCADE)])
data class DesignDraftStepEntity(val projectId:String,val position:Int,val payload:String)

@Dao interface DesignDraftDao {
    @Query("SELECT * FROM design_drafts WHERE projectId=:id") suspend fun header(id:String):DesignDraftEntity?
    @Query("SELECT * FROM design_draft_steps WHERE projectId=:id ORDER BY position") suspend fun steps(id:String):List<DesignDraftStepEntity>
    @Upsert suspend fun saveHeader(value:DesignDraftEntity)
    @Insert suspend fun insertSteps(values:List<DesignDraftStepEntity>)
    @Query("DELETE FROM design_draft_steps WHERE projectId=:id") suspend fun clearSteps(id:String)
    @Query("DELETE FROM design_drafts WHERE projectId=:id") suspend fun delete(id:String)
}
