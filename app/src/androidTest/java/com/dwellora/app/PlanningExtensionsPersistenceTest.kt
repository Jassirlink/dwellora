package com.dwellora.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.feature.build.data.OfflineWorkspaceRepository
import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PlanningExtensionsPersistenceTest {
    private fun database()=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),DwelloraDatabase::class.java).build()
    private suspend fun seed(db:DwelloraDatabase):OfflineWorkspaceRepository {
        OfflineProjectRepository(db.projectDao()).save(HouseProject("extension","New home",12.0,18.0,120.0,2,2,1,1,emptyList(),0,0))
        return OfflineWorkspaceRepository(db,db.workspaceDao())
    }
    @Test fun stairAndSitePersistenceNeverDiscardAnUnsavedDraft()=runBlocking {
        val db=database()
        try {
            val repository=seed(db)
            val low=PlanRoom("low","Ground",RoomType.LIVING,0,0f,0f,8f,8f)
            val plan=repository.savePlan("extension",PlanDocument(plotWidth=12f,plotDepth=18f,floorCount=2,rooms=listOf(low,low.copy(id="high",floor=1)),staircases=listOf(PlanStair("s","low","high",0f,0f))),0)
            val site=SolarStudy(8.9,76.6,20000,330)
            repository.saveSolarStudy("extension",site,plan.revision)
            val saved=repository.get("extension")!!.plan
            assertEquals(site,saved.solarStudy);assertEquals(plan.staircases,saved.staircases)
            repository.saveDraft("extension",DesignDraft(saved.revision,PlanHistoryState(saved)))
            try{repository.saveSolarStudy("extension",null,saved.revision);fail("Draft must be preserved")}catch(_:IllegalArgumentException){}
            assertNotNull(repository.draft("extension"));assertEquals(site,repository.get("extension")!!.plan.solarStudy)
        } finally {db.close()}
    }
    @Test fun prerequisiteRulesAreEnforcedInsideRepositoryTransactions()=runBlocking {
        val db=database()
        try{
            val repository=seed(db);val room=repository.get("extension")!!.plan.rooms.first().id
            val a=ConstructionTask("a",room,"Foundation",BuildCategory.FOUNDATION)
            val b=ConstructionTask("b",room,"Build walls",BuildCategory.STRUCTURE,dependsOn=listOf("a"))
            repository.saveTask("extension",a);repository.saveTask("extension",b)
            try{repository.saveTask("extension",b.copy(done=true));fail()}catch(_:IllegalArgumentException){}
            try{repository.deleteTask("extension","a");fail()}catch(_:IllegalArgumentException){}
            repository.saveTask("extension",a.copy(done=true));repository.saveTask("extension",b.copy(done=true))
            try{repository.saveTask("extension",a);fail()}catch(_:IllegalArgumentException){}
            assertTrue(repository.get("extension")!!.tasks.all{it.done})
        }finally{db.close()}
    }
    @Test fun alignmentCanBeUpdatedAtThePhotoLimitAndClearsWhenReferenceIsRemoved()=runBlocking {
        val db=database()
        try{
            val repository=seed(db);val room=repository.get("extension")!!.plan.rooms.first().id
            val dream=SitePhoto("dream",room,PhotoKind.DREAM,"dream.jpg","",0)
            repository.savePhoto("extension",dream)
            repeat(39){repository.savePhoto("extension",dream.copy(id="reality$it",kind=PhotoKind.REALITY))}
            val reality=repository.get("extension")!!.photos.first{it.id=="reality0"}
            repository.savePhoto("extension",reality.copy(alignment=PhotoAlignment("dream",.1f,-.1f)))
            assertNotNull(repository.get("extension")!!.photos.first{it.id=="reality0"}.alignment)
            repository.deletePhoto("extension","dream")
            assertNull(repository.get("extension")!!.photos.first{it.id=="reality0"}.alignment)
        }finally{db.close()}
    }
}
