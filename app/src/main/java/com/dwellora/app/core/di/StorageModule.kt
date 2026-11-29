package com.dwellora.app.core.di

import com.dwellora.app.core.database.MIGRATION_1_2
import com.dwellora.app.core.database.MIGRATION_2_3
import com.dwellora.app.core.database.MIGRATION_3_4
import com.dwellora.app.feature.build.data.*
import com.dwellora.app.feature.build.domain.WorkspaceRepository
import android.content.Context
import androidx.room.Room
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.ProjectRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): DwelloraDatabase =
        Room.databaseBuilder(context, DwelloraDatabase::class.java, "dwellora.db").addMigrations(MIGRATION_1_2,MIGRATION_2_3,MIGRATION_3_4).build()
    @Provides fun workspaceDao(database: DwelloraDatabase) = database.workspaceDao()
    @Provides fun projectDao(database: DwelloraDatabase) = database.projectDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun photoAlignment(analyzer:PhotoRegistrationAnalyzer):com.dwellora.app.feature.build.domain.PhotoAlignmentAnalyzer
    @Binds abstract fun assets(store:com.dwellora.app.core.media.UserAssets):com.dwellora.app.feature.projects.domain.ProjectAssetStore
    @Binds @Singleton abstract fun workspace(repository: OfflineWorkspaceRepository): WorkspaceRepository
    @Binds @Singleton abstract fun projects(repository: OfflineProjectRepository): ProjectRepository
}
