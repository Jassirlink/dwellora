package com.dwellora.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.core.media.*
import com.dwellora.app.feature.build.data.*
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.HouseProject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class DraftRecoveryTest {
    private val context=ApplicationProvider.getApplicationContext<Context>()
    private fun project(id:String)=HouseProject(id,"Recovery home",12.0,18.0,100.0,1,2,1,1,emptyList(),1,1)
    @Test fun unsavedDesignAndBothHistoryDirectionsSurviveDatabaseReopen()=runBlocking {
        val name="draft-${UUID.randomUUID()}"
        var db=Room.databaseBuilder(context,DwelloraDatabase::class.java,name).build()
        try {
            OfflineProjectRepository(db.projectDao()).save(project("draft-home"))
            var repository=OfflineWorkspaceRepository(db,db.workspaceDao())
            val original=repository.get("draft-home")!!.plan
            val history=PlanHistory(original)
            history.apply(original.copy(wallFinish=WallFinish.SAND))
            history.apply(history.current.copy(wallFinish=WallFinish.FOREST));history.undo()
            val expected=history.snapshot()
            repository.saveDraft("draft-home",DesignDraft(0,expected))
            db.close();db=Room.databaseBuilder(context,DwelloraDatabase::class.java,name).build()
            repository=OfflineWorkspaceRepository(db,db.workspaceDao())
            val draft=repository.draft("draft-home")!!
            assertEquals(expected,draft.history);assertEquals(0L,draft.baseRevision)
            assertEquals(original,repository.get("draft-home")!!.plan)
            val restored=PlanHistory.restore(draft.history)
            restored.redo();assertEquals(WallFinish.FOREST,restored.current.wallFinish)
            restored.undo();restored.undo();assertEquals(original,restored.current)
            repository.savePlan("draft-home",draft.history.current,0)
            assertNull(repository.draft("draft-home"))
            assertEquals(WallFinish.SAND,repository.get("draft-home")!!.plan.wallFinish)
        }finally{db.close();context.deleteDatabase(name)}
    }

    @Test fun collectionKeepsCurrentHistoricalAndFreshAssetsAndFailsClosedOnCorruption()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(context,DwelloraDatabase::class.java).build()
        val directory=java.io.File(context.cacheDir,"gc-isolated-${UUID.randomUUID()}").also{it.mkdirs()}
        val isolated=object:android.content.ContextWrapper(context){override fun getFilesDir()=directory}
        val assets=UserAssets(isolated)
        val names=List(4){"gc_${UUID.randomUUID()}.jpg"}
        val now=System.currentTimeMillis()
        try {
            names.forEach{assets.file(it).writeBytes(byteArrayOf(1,2,3))}
            names.take(3).forEach{assertTrue(assets.file(it).setLastModified(now-AssetGarbageCollector.GRACE_MS*2))}
            OfflineProjectRepository(db.projectDao()).save(project("gc-home"))
            val repository=OfflineWorkspaceRepository(db,db.workspaceDao())
            val initial=repository.get("gc-home")!!.plan
            val current=initial.withBlueprint(0,BlueprintReference(names[0],100,100,.05f))
            repository.savePlan("gc-home",current,0)
            val old=initial.withBlueprint(0,BlueprintReference(names[1],100,100,.05f))
            repository.saveDraft("gc-home",DesignDraft(1,PlanHistoryState(current,listOf(old))))
            val collector=AssetGarbageCollector(db,assets)
            assertEquals(1,collector.collect(now))
            assertTrue(assets.file(names[0]).exists());assertTrue(assets.file(names[1]).exists())
            assertFalse(assets.file(names[2]).exists());assertTrue(assets.file(names[3]).exists())
            repository.discardDraft("gc-home");assertEquals(1,collector.collect(now))
            assets.file(names[2]).writeBytes(byteArrayOf(1));assets.file(names[2]).setLastModified(now-AssetGarbageCollector.GRACE_MS*2)
            db.workspaceDao().savePhoto(SitePhotoEntity("broken","gc-home","{"))
            try {collector.collect(now);fail("Unreadable references must stop collection")}catch(_:IllegalArgumentException){}
            assertTrue(assets.file(names[2]).exists())
        }finally{names.forEach(assets::delete);directory.deleteRecursively();db.close()}
    }
}
