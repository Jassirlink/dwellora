package com.dwellora.app.feature.transfer.data

import android.content.Context
import android.net.Uri
import com.dwellora.app.feature.build.domain.WorkspaceRepository
import com.dwellora.app.feature.transfer.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject

class ProjectReportExporter @Inject constructor(@ApplicationContext private val context:Context,private val repository:WorkspaceRepository) {
    suspend fun export(id:String,destination:Uri,kind:ProjectExportKind)=withContext(Dispatchers.IO) {
        val workspace=repository.get(id)?:error("This project no longer exists.")
        val staging=File.createTempFile("dwellora-export-",".${kind.extension}",context.cacheDir)
        try {
            staging.outputStream().use{output->when(kind){
                ProjectExportKind.PLAN_PDF->PlanPdf.write(workspace,output)
                ProjectExportKind.BUDGET_CSV->output.write(("\uFEFF"+ConstructionCsv.budget(workspace)).toByteArray(Charsets.UTF_8))
                ProjectExportKind.TASKS_CSV->output.write(("\uFEFF"+ConstructionCsv.tasks(workspace)).toByteArray(Charsets.UTF_8))
                ProjectExportKind.STRUCTURE_OBJ->{
                    val model=StructureModelExport.generate(workspace.plan)
                    ZipOutputStream(output).use{zip->
                        listOf("dwellora.obj" to model.obj,"dwellora.mtl" to model.mtl,"README.txt" to
                            "Dwellora structure export. Units: metres. Y up. Three metres between floors.\nSchematic slabs with stair apertures, connecting stairs, walls with opening voids, and roofs. Decorative furniture, glass, annotations, site data and photos are excluded.\nOpen dwellora.obj alongside dwellora.mtl in a compatible 3D application. This export cannot be re-imported as an editable Dwellora project; use project backup for that.\n").forEach{(name,value)->
                            zip.putNextEntry(ZipEntry(name));zip.write(value.toByteArray(Charsets.UTF_8));zip.closeEntry()
                        }
                    }
                }
            }}
            context.contentResolver.openOutputStream(destination,"wt")?.use{output->staging.inputStream().use{it.copyTo(output)}}?:error("This export destination is unavailable.")
        }finally{staging.delete()}
    }
}
