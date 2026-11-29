package com.dwellora.app

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.feature.build.data.OfflineWorkspaceRepository
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.*
import com.dwellora.app.feature.transfer.data.ProjectReportExporter
import com.dwellora.app.feature.transfer.domain.ProjectExportKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.zip.ZipInputStream

class ProjectReportTest {
    @Test fun actualPdfPaginatesEveryRoomAndStructureZipContainsModelAndMaterials()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val db=Room.inMemoryDatabaseBuilder(context,DwelloraDatabase::class.java).build()
        val pdf=File.createTempFile("dwellora-report-",".pdf",context.cacheDir)
        val zip=File.createTempFile("dwellora-model-",".zip",context.cacheDir)
        try {
            val project=HouseProject("report","Many spaces",32.0,32.0,256.0,1,3,1,2,emptyList(),1,1)
            OfflineProjectRepository(db.projectDao()).save(project)
            val rooms=List(64){i->PlanRoom("room$i","Space $i",RoomType.LIVING,0,-14f+(i%8)*4,-14f+(i/8)*4,2f,2f)}
            val repository=OfflineWorkspaceRepository(db,db.workspaceDao())
            repository.savePlan("report",PlanDocument(plotWidth=32f,plotDepth=32f,floorCount=1,rooms=rooms),0)
            val exporter=ProjectReportExporter(context,repository)
            exporter.export("report",Uri.fromFile(pdf),ProjectExportKind.PLAN_PDF)
            ParcelFileDescriptor.open(pdf,ParcelFileDescriptor.MODE_READ_ONLY).use{descriptor->PdfRenderer(descriptor).use{renderer->
                assertEquals(4,renderer.pageCount)
                renderer.openPage(3).use{page->assertEquals(842,page.width);assertEquals(595,page.height)}
            }}
            exporter.export("report",Uri.fromFile(zip),ProjectExportKind.STRUCTURE_OBJ)
            val entries=mutableMapOf<String,String>()
            ZipInputStream(zip.inputStream()).use{input->while(true){val entry=input.nextEntry?:break;entries[entry.name]=input.readBytes().toString(Charsets.UTF_8)}}
            assertEquals(setOf("dwellora.obj","dwellora.mtl","README.txt"),entries.keys)
            assertTrue(entries.getValue("dwellora.obj").contains("o floor_room63"))
            assertTrue(entries.getValue("dwellora.mtl").contains("newmtl wall"))
        } finally {db.close();pdf.delete();zip.delete()}
    }
}
