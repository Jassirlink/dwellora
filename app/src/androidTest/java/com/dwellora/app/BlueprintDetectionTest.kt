package com.dwellora.app

import android.content.Context
import android.graphics.*
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.feature.build.data.OfflineWorkspaceRepository
import com.dwellora.app.feature.design.data.BlueprintAnalyzer
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.HouseProject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class BlueprintDetectionTest {
    @Test fun calibratedLocalImageProducesReviewedPersistableGeometry()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val source=File.createTempFile("detector-",".png",context.cacheDir)
        val bitmap=Bitmap.createBitmap(400,300,Bitmap.Config.ARGB_8888)
        val assets=UserAssets(context)
        val db=Room.inMemoryDatabaseBuilder(context,DwelloraDatabase::class.java).build()
        var imported:String?=null
        try {
            val canvas=Canvas(bitmap);canvas.drawColor(Color.WHITE)
            val paint=Paint().apply{color=Color.BLACK;strokeWidth=4f;style=Paint.Style.STROKE}
            canvas.drawRect(20f,20f,380f,280f,paint);canvas.drawLine(200f,20f,200f,280f,paint)
            source.outputStream().use{bitmap.compress(Bitmap.CompressFormat.PNG,100,it)}
            val image=assets.importImage(Uri.fromFile(source),10f);imported=image.fileName
            val detected=BlueprintAnalyzer(assets).analyze(image,125,0f)
            assertEquals(2,detected.rooms.size)
            assertTrue(detected.rooms.all{it.boundaryFit>.95f && it.room.area>20f})
            val project=HouseProject("detect","Blueprint home",12.0,18.0,80.0,1,2,1,1,emptyList(),1,1)
            OfflineProjectRepository(db.projectDao()).save(project)
            val repository=OfflineWorkspaceRepository(db,db.workspaceDao())
            val plan=repository.get("detect")!!.plan.withBlueprint(0,image)
            val accepted=plan.withDetectedRooms(0,detected.rooms.map{it.room},true)
            PlanRules.requireValid(accepted)
            repository.savePlan("detect",accepted,0)
            assertEquals(accepted.rooms,repository.get("detect")!!.plan.rooms)
            assertFalse(WallGeometry.boxes(accepted).isEmpty())
        } finally {db.close();bitmap.recycle();source.delete();imported?.let(assets::delete)}
    }
}
