package com.dwellora.app.core.database

import com.dwellora.app.feature.build.data.*
import com.dwellora.app.feature.design.data.*
import androidx.room.Database
import androidx.room.RoomDatabase
import com.dwellora.app.feature.projects.data.ProjectDao
import com.dwellora.app.feature.projects.data.ProjectEntity
import com.dwellora.app.feature.projects.data.RoomRequirementEntity

@Database(entities = [ProjectEntity::class, RoomRequirementEntity::class, PlanDocumentEntity::class, ConstructionTaskEntity::class, BudgetLineEntity::class, SiteSnapshotEntity::class, SitePhotoEntity::class, MaintenanceEntity::class, DesignDraftEntity::class, DesignDraftStepEntity::class, ARReferenceEntity::class], version = 4, exportSchema = true)
abstract class DwelloraDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun workspaceDao(): WorkspaceDao
    abstract fun draftDao(): DesignDraftDao
}
