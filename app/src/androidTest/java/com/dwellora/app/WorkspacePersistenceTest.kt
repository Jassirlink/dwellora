package com.dwellora.app

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.dwellora.app.core.database.*
import com.dwellora.app.feature.build.data.OfflineWorkspaceRepository
import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.design.domain.WallFinish
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class WorkspacePersistenceTest {
    @get:Rule val migrations=MigrationTestHelper(InstrumentationRegistry.getInstrumentation(),DwelloraDatabase::class.java)
    private fun brief()=HouseProject("workspace","Home",12.0,18.0,120.0,1,3,1,2,listOf(RoomRequirement(RoomType.LIVING,1)),1,2)
    @Test fun migrationPreservesVersionOneProjects() {
        val name="migration-${java.util.UUID.randomUUID()}"
        migrations.createDatabase(name,1).apply{
            execSQL("INSERT INTO projects VALUES('old','Old home',12,18,120,1,3,1,2,1,2)")
            execSQL("INSERT INTO room_requirements VALUES('old','LIVING',1)");close()
        }
        migrations.runMigrationsAndValidate(name,4,true,MIGRATION_1_2,MIGRATION_2_3,MIGRATION_3_4).apply {
            query("SELECT name FROM projects WHERE id='old'").use{assertTrue(it.moveToFirst());assertEquals("Old home",it.getString(0))}
            close()
        }
        ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(name)
    }
    @Test fun migrationPreservesVersionTwoDesignAndAddsDraftStorage() {
        val name="migration-two-${java.util.UUID.randomUUID()}"
        val payload=com.dwellora.app.feature.build.data.WorkspaceCodec.encode(com.dwellora.app.feature.design.domain.CreatePlanFromBrief()(brief()))
        migrations.createDatabase(name,2).apply{
            execSQL("INSERT INTO projects VALUES('workspace','Home',12,18,120,1,3,1,2,1,2)")
            execSQL("INSERT INTO plan_documents VALUES(?,?,?)",arrayOf<Any>("workspace",7,payload));close()
        }
        migrations.runMigrationsAndValidate(name,4,true,MIGRATION_2_3,MIGRATION_3_4).apply {
            setForeignKeyConstraintsEnabled(true)
            query("SELECT revision,payload FROM plan_documents WHERE projectId='workspace'").use{assertTrue(it.moveToFirst());assertEquals(7,it.getInt(0));assertEquals(payload,it.getString(1))}
            execSQL("INSERT INTO design_drafts VALUES('workspace',7,0,1)")
            execSQL("INSERT INTO design_draft_steps VALUES(?,?,?)",arrayOf<Any>("workspace",0,payload))
            execSQL("DELETE FROM projects WHERE id='workspace'")
            query("SELECT COUNT(*) FROM design_draft_steps").use{it.moveToFirst();assertEquals(0,it.getInt(0))};close()
        }
        ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(name)
    }
    @Test fun versionThreeDraftsSurviveCurrencyAndARUpgrade() {
        val name="migration-three-${java.util.UUID.randomUUID()}"
        val payload=com.dwellora.app.feature.build.data.WorkspaceCodec.encode(com.dwellora.app.feature.design.domain.CreatePlanFromBrief()(brief()))
        migrations.createDatabase(name,3).apply{
            execSQL("INSERT INTO projects VALUES('workspace','Home',12,18,120,1,3,1,2,1,2)")
            execSQL("INSERT INTO design_drafts VALUES('workspace',6,0,77)")
            execSQL("INSERT INTO design_draft_steps VALUES(?,?,?)",arrayOf<Any>("workspace",0,payload));close()
        }
        migrations.runMigrationsAndValidate(name,4,true,MIGRATION_3_4).apply{
            query("SELECT currencyCode FROM projects WHERE id='workspace'").use{it.moveToFirst();assertEquals("INR",it.getString(0))}
            query("SELECT payload FROM design_draft_steps WHERE projectId='workspace'").use{it.moveToFirst();assertEquals(payload,it.getString(0))}
            query("SELECT baseRevision,updatedAt FROM design_drafts WHERE projectId='workspace'").use{it.moveToFirst();assertEquals(6L,it.getLong(0));assertEquals(77L,it.getLong(1))}
            close()
        }
        ApplicationProvider.getApplicationContext<android.content.Context>().deleteDatabase(name)
    }
    @Test fun designRevisionsSnapshotsAndCascadesAreRealTransactions()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),DwelloraDatabase::class.java).build()
        try {
            val projects=OfflineProjectRepository(db.projectDao());projects.save(brief())
            val repository=OfflineWorkspaceRepository(db,db.workspaceDao())
            val initial=repository.get("workspace")!!
            val saved=repository.savePlan("workspace",initial.plan.copy(wallFinish=WallFinish.SAND),0)
            assertEquals(1L,saved.revision)
            try{repository.savePlan("workspace",initial.plan,0);fail("Expected conflicting revision")}catch(_:IllegalArgumentException){}
            val room=saved.rooms.first().id
            repository.saveTask("workspace",ConstructionTask("task",room,"Walls",BuildCategory.STRUCTURE,true))
            repository.saveBudget("workspace",BudgetLine("budget",room,"Materials",10000,12000))
            repository.capture("workspace","First site update")
            val state=repository.get("workspace")!!
            assertEquals(1,state.snapshots.size);assertTrue(state.snapshots.single().state.tasks.single().done)
            projects.delete("workspace")
            assertNull(repository.get("workspace"))
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM site_snapshots").use{it.moveToFirst();assertEquals(0,it.getInt(0))}
        } finally {db.close()}
    }
}
