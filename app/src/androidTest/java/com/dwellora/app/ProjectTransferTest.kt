package com.dwellora.app

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.feature.build.data.OfflineWorkspaceRepository
import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.design.domain.BlueprintReference
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.HouseProject
import com.dwellora.app.feature.transfer.data.ProjectTransfer
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ProjectTransferTest{
    @Test fun cancellationAfterDatabaseCommitCannotDeleteImportedImages()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val db=Room.inMemoryDatabaseBuilder(context,DwelloraDatabase::class.java).build()
        val assets=UserAssets(context)
        val originalName=UUID.randomUUID().toString()+".jpg"
        val archive=File.createTempFile("cancel-import-",".zip",context.cacheDir)
        var copiedName:String?=null
        try {
            OfflineProjectRepository(db.projectDao()).save(HouseProject("cancel-source","Source home",12.0,18.0,100.0,1,2,1,1,emptyList(),1,1))
            val repository=OfflineWorkspaceRepository(db,db.workspaceDao())
            val bitmap=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888).apply{eraseColor(android.graphics.Color.YELLOW)}
            assets.file(originalName).outputStream().use{bitmap.compress(Bitmap.CompressFormat.JPEG,90,it)};bitmap.recycle()
            val plan=repository.get("cancel-source")!!.plan.withBlueprint(0,BlueprintReference(originalName,64,64,.1f))
            repository.savePlan("cancel-source",plan,0)
            ProjectTransfer(context,repository,assets).export("cancel-source",Uri.fromFile(archive))
            val caller=Job();var committedId:String?=null
            val cancelAfterCommit=object:WorkspaceRepository by repository {
                override suspend fun importWorkspace(workspace:ProjectWorkspace):String {
                    val id=repository.importWorkspace(workspace);committedId=id
                    caller.cancel();yield()
                    return id
                }
            }
            try{withContext(caller){ProjectTransfer(context,cancelAfterCommit,assets).import(Uri.fromFile(archive))};fail("The caller should observe its cancellation")}
            catch(_:CancellationException){}
            val imported=repository.get(checkNotNull(committedId))!!
            copiedName=imported.plan.blueprintFor(0)!!.fileName
            assertNotEquals(originalName,copiedName)
            assertTrue("A committed workspace must keep the image it references",assets.file(copiedName!!).exists())
        }finally{db.close();assets.delete(originalName);copiedName?.let(assets::delete);archive.delete()}
    }
    @Test fun archiveRoundTripIncludesDesignRecordsHistoryAndPrivateImages()=runBlocking{
        val context=ApplicationProvider.getApplicationContext<Context>()
        val db=Room.inMemoryDatabaseBuilder(context,DwelloraDatabase::class.java).build()
        val assets=UserAssets(context);val assetName=UUID.randomUUID().toString()+".jpg"
        val destination=File.createTempFile("roundtrip-",".zip",context.cacheDir)
        val importedFiles=mutableListOf<String>()
        try{
            val projects=OfflineProjectRepository(db.projectDao())
            projects.save(HouseProject("backup","Backup home",12.0,18.0,108.0,1,2,1,1,emptyList(),1,1,currencyCode="AED"))
            val repository=OfflineWorkspaceRepository(db,db.workspaceDao())
            val initial=repository.get("backup")!!
            val bitmap=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888).apply{eraseColor(android.graphics.Color.GREEN)}
            assets.file(assetName).outputStream().use{bitmap.compress(Bitmap.CompressFormat.JPEG,90,it)};bitmap.recycle()
            val plan=repository.savePlan("backup",initial.plan.copy(blueprint=BlueprintReference(assetName,64,64,0.1f)),0)
            val room=plan.rooms.first().id
            repository.saveTask("backup",ConstructionTask("t",room,"Build walls",BuildCategory.STRUCTURE,true))
            repository.saveTask("backup",ConstructionTask("after",room,"Paint walls",BuildCategory.FINISHES,dependsOn=listOf("t")))
            repository.saveBudget("backup",BudgetLine("b",room,"Masonry",300_000,250_000))
            repository.savePhoto("backup",SitePhoto("dream",room,PhotoKind.DREAM,assetName,"Design",1))
            repository.savePhoto("backup",SitePhoto("p",room,PhotoKind.REALITY,assetName,"Site",2,PhotoAlignment("dream",.1f,-.1f,1.1f,3f)))
            repository.saveMaintenance("backup",MaintenanceItem("m",room,"Check paint",22000,12))
            repository.setARReference("backup",ARReferenceImage(assetName,.3f,1f,45f))
            repository.capture("backup","Walls complete")
            val transfer=ProjectTransfer(context,repository,assets)
            transfer.export("backup",Uri.fromFile(destination))
            val id=transfer.import(Uri.fromFile(destination))
            val imported=repository.get(id)!!
            assertNotEquals("backup",id);assertEquals(2,imported.tasks.size)
            val foundation=imported.tasks.first{it.title=="Build walls"};assertTrue(foundation.done)
            assertEquals(listOf(foundation.id),imported.tasks.first{it.title=="Paint walls"}.dependsOn)
            assertEquals(250_000L,imported.budget.single().spentPaise);assertEquals(1,imported.snapshots.size)
            assertEquals(1,imported.maintenance.size);assertEquals(plan.rooms,imported.plan.rooms)
            assertNotEquals(assetName,imported.plan.blueprint!!.fileName)
            importedFiles+=imported.plan.blueprint!!.fileName
            assertTrue(assets.file(imported.plan.blueprint!!.fileName).exists())
            assertTrue(imported.photos.all{it.fileName==imported.plan.blueprint!!.fileName})
            val importedDream=imported.photos.first{it.kind==PhotoKind.DREAM}
            assertEquals(importedDream.id,imported.photos.first{it.kind==PhotoKind.REALITY}.alignment!!.referencePhotoId)
            assertNotEquals("dream",importedDream.id)
            assertEquals(imported.plan.blueprint!!.fileName,imported.snapshots.single().state.plan.blueprint!!.fileName)
            assertEquals("AED",imported.project.currencyCode)
            assertEquals(ARReferenceImage(imported.plan.blueprint!!.fileName,.3f,1f,45f),imported.arReference)
        }finally{db.close();assets.delete(assetName);importedFiles.forEach(assets::delete);destination.delete()}
    }
    @Test fun archiveRejectsPathTraversalWithoutWritingOutsideStaging()=runBlocking{
        val context=ApplicationProvider.getApplicationContext<Context>()
        val db=Room.inMemoryDatabaseBuilder(context,DwelloraDatabase::class.java).build()
        val destination=File.createTempFile("unsafe-",".zip",context.cacheDir)
        try{
            ZipOutputStream(destination.outputStream()).use{zip->
                zip.putNextEntry(ZipEntry("../escaped.jpg"));zip.write(byteArrayOf(1,2,3));zip.closeEntry()
            }
            val transfer=ProjectTransfer(context,OfflineWorkspaceRepository(db,db.workspaceDao()),UserAssets(context))
            try{transfer.import(Uri.fromFile(destination));fail("Expected unsafe archive rejection")}catch(_:IllegalArgumentException){}
            assertFalse(File(context.cacheDir,"escaped.jpg").exists())
        }finally{db.close();destination.delete()}
    }
}
