package com.dwellora.app.feature.transfer.data

import android.content.Context
import android.net.Uri
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.design.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.zip.ZipException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject

/** Versioned portable backup. Accept only the manifest and validated flat asset names. */
class ProjectTransfer @Inject constructor(@ApplicationContext private val context:Context,
    private val repository:WorkspaceRepository,private val assets:UserAssets) {
    private fun assetNames(w:ProjectWorkspace)=buildSet{
        w.plan.allBlueprints().forEach{add(it.fileName)};w.photos.forEach{add(it.fileName)}
        w.snapshots.forEach{it.state.plan.allBlueprints().forEach{b->add(b.fileName)}}
        w.arReference?.let{add(it.fileName)}
    }
    suspend fun export(projectId:String,destination:Uri)=withContext(Dispatchers.IO) {
        val w=repository.get(projectId)?:error("This project no longer exists.")
        val manifest=ProjectJson.encode(ProjectArchive(workspace=w)).toByteArray()
        require(assetNames(w).size<100){"This project's historical images exceed the backup entry limit. Remove older milestones before exporting."}
        require(manifest.size<=4*1024*1024){"This project's history is too large to export."}
        val temp=File.createTempFile("dwellora-",".zip",context.cacheDir)
        try {
            var total=manifest.size.toLong()
            ZipOutputStream(temp.outputStream()).use{zip ->
                zip.putNextEntry(ZipEntry("manifest.json"));zip.write(manifest);zip.closeEntry()
                assetNames(w).forEach { name ->
                    val file=assets.file(name);require(file.exists()){"A referenced image is missing."}
                    total+=file.length();require(total<=80L*1024*1024){"This backup exceeds 80 MB."}
                    zip.putNextEntry(ZipEntry("assets/$name"));file.inputStream().use{it.copyTo(zip)};zip.closeEntry()
                }
            }
            context.contentResolver.openOutputStream(destination,"wt")?.use { output -> temp.inputStream().use{it.copyTo(output)} }
                ?:error("This backup destination is unavailable.")
        } finally {temp.delete()}
    }
    suspend fun import(source:Uri):String=withContext(Dispatchers.IO) {
        val staged=File(context.cacheDir,"import-${UUID.randomUUID()}").also{it.mkdirs()}
        val copied=mutableListOf<String>()
        try {
            var count=0;var total=0L;val seen=mutableSetOf<String>();var manifest:String?=null
            context.contentResolver.openInputStream(source)?.use{input ->
                ZipInputStream(input).use{zip ->
                    while(true){
                        val entry=zip.nextEntry?:break
                        require(++count<=100 && seen.add(entry.name)){"This archive contains duplicate or too many entries."}
                        require(!entry.isDirectory){"Unexpected archive directory."}
                        val name=entry.name
                        require(name=="manifest.json" || (name.startsWith("assets/") && PlanRules.safeAssetName(name.removePrefix("assets/")))){"Unsafe or unexpected archive path."}
                        val bytes=assets.readLimited(zip,if(name=="manifest.json")4*1024*1024 else 10*1024*1024)
                        total+=bytes.size;require(total<=80L*1024*1024){"This archive exceeds 80 MB."}
                        if(name=="manifest.json")manifest=bytes.toString(Charsets.UTF_8)
                        else File(staged,name.removePrefix("assets/")).writeBytes(bytes)
                        zip.closeEntry()
                    }
                }
            }?:error("This backup cannot be opened.")
            val archive=ProjectJson.decode<ProjectArchive>(manifest?:error("This backup has no manifest."))
            ConstructionRules.validateArchive(archive)
            val original=archive.workspace
            val names=assetNames(original)
            require(names.all{File(staged,it).exists()}){"This backup is missing an image."}
            val rename=names.associateWith { UUID.randomUUID().toString()+".jpg" }
            names.forEach { old ->
                val bounds=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
                android.graphics.BitmapFactory.decodeFile(File(staged,old).path,bounds)
                require(bounds.outWidth in 1..2048 && bounds.outHeight in 1..2048){"A backup image is invalid or too large."}
                val references=original.plan.allBlueprints()+original.snapshots.flatMap{it.state.plan.allBlueprints()}
                require(references.filter{it.fileName==old}.all{it.pixelWidth==bounds.outWidth && it.pixelHeight==bounds.outHeight}){"A blueprint's dimensions do not match its image."}
                val new=rename.getValue(old);File(staged,old).copyTo(assets.file(new));copied+=new
            }
            fun remap(plan:PlanDocument)=plan.copy(revision=0,blueprint=plan.blueprint?.let{it.copy(fileName=rename.getValue(it.fileName))},
                blueprints=plan.blueprints.map{it.copy(fileName=rename.getValue(it.fileName))})
            val id=UUID.randomUUID().toString();val now=System.currentTimeMillis()
            val taskIds=original.tasks.associate{it.id to UUID.randomUUID().toString()}
            val photoIds=original.photos.associate{it.id to UUID.randomUUID().toString()}
            val imported=original.copy(
                project=original.project.copy(id=id,name=(original.project.name.take(48)+" (imported)").take(60),createdAt=now,updatedAt=now),
                plan=remap(original.plan),
                tasks=original.tasks.map{it.copy(id=taskIds.getValue(it.id),dependsOn=it.dependsOn.map(taskIds::getValue))},
                budget=original.budget.map{it.copy(id=UUID.randomUUID().toString())},
                snapshots=original.snapshots.map{it.copy(id=UUID.randomUUID().toString(),state=it.state.copy(plan=remap(it.state.plan)))},
                photos=original.photos.map{it.copy(id=photoIds.getValue(it.id),fileName=rename.getValue(it.fileName),alignment=it.alignment?.let{a->a.copy(referencePhotoId=photoIds.getValue(a.referencePhotoId))})},
                maintenance=original.maintenance.map{it.copy(id=UUID.randomUUID().toString())},
                arReference=original.arReference?.let{it.copy(fileName=rename.getValue(it.fileName))})
            // Commit and asset ownership must finish together. A cancelled UI must never
            // delete files after Room has committed the rows that reference those files.
            withContext(NonCancellable){repository.importWorkspace(imported).also{copied.clear()}}
        } catch(error:ZipException) {
            // Newer Android versions reject unsafe ZIP paths before an entry reaches our checks.
            throw IllegalArgumentException("This backup is invalid or contains unsafe archive paths.",error)
        } finally {copied.forEach(assets::delete);staged.deleteRecursively()}
    }
}
