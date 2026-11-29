package com.dwellora.app.feature.build.domain

import com.dwellora.app.feature.design.domain.PlanDocument
import com.dwellora.app.feature.design.domain.PlanRules
import com.dwellora.app.feature.projects.domain.HouseProject
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.util.UUID

@Serializable enum class BuildCategory(val label:String) {
    FOUNDATION("Foundation"), STRUCTURE("Structure"), ELECTRICAL("Electrical"), PLUMBING("Plumbing"), FINISHES("Finishes");
}
@Serializable data class ConstructionTask(val id:String,val roomId:String,val title:String,
    val category:BuildCategory,val done:Boolean=false,val notes:String="",val weight:Int=1,
    val startEpochDay:Long?=null,val dueEpochDay:Long?=null,val dependsOn:List<String> = emptyList())
@Serializable data class BudgetLine(val id:String,val roomId:String,val title:String,val estimatedPaise:Long,val spentPaise:Long)
@Serializable enum class PhotoKind { DREAM, REALITY }
@Serializable data class SitePhoto(val id:String,val roomId:String,val kind:PhotoKind,val fileName:String,val caption:String,val createdAt:Long,val alignment:PhotoAlignment?=null)
@Serializable data class MaintenanceItem(val id:String,val roomId:String,val title:String,val dueEpochDay:Long,
    val repeatMonths:Int=0,val completedEpochDay:Long?=null)
@Serializable data class SnapshotState(val plan:PlanDocument,val tasks:List<ConstructionTask>,val budget:List<BudgetLine>)
@Serializable data class SiteSnapshot(val id:String,val title:String,val recordedAt:Long,val state:SnapshotState)
@Serializable data class ARReferenceImage(val fileName:String,val widthMetres:Float,val modelScale:Float=.05f,val rotationDegrees:Float=0f) {
    fun requireValid() {
        require(PlanRules.safeAssetName(fileName) && widthMetres.isFinite() && widthMetres in .05f..3f){"Choose a reference image with a real width between 5 cm and 3 m."}
        require(modelScale.isFinite() && modelScale in .02f..1f && rotationDegrees.isFinite() && rotationDegrees in 0f..360f){"Use a model scale between 2% and 100% and a rotation from 0° to 360°."}
    }
}
@Serializable data class ProjectWorkspace(val project:HouseProject,val plan:PlanDocument,
    val tasks:List<ConstructionTask> = emptyList(),val budget:List<BudgetLine> = emptyList(),
    val snapshots:List<SiteSnapshot> = emptyList(),val photos:List<SitePhoto> = emptyList(),
    val maintenance:List<MaintenanceItem> = emptyList(),val arReference:ARReferenceImage?=null)
@Serializable data class ProjectArchive(val formatVersion:Int=4,val workspace:ProjectWorkspace)

object ConstructionRules {
    const val MAX_MONEY=100_000_000_000L // paise, deliberately bounded against sum overflow
    fun validateTask(task:ConstructionTask) {
        require(task.id.isNotBlank() && task.roomId.isNotBlank() && task.title.trim().length in 2..100 && task.notes.length<=1000)
        require(task.weight in 1..100){"Effort weight must be between 1 and 100."}
        require((task.startEpochDay==null || task.startEpochDay in 0..100_000) &&
            (task.dueEpochDay==null || task.dueEpochDay in 0..100_000)) { "Choose a supported task date." }
        require(task.startEpochDay==null || task.dueEpochDay==null || task.startEpochDay<=task.dueEpochDay){"The due date must be on or after the start date."}
    }
    fun validateBudget(line:BudgetLine) {
        require(line.id.isNotBlank() && line.roomId.isNotBlank() && line.title.trim().length in 2..100)
        require(line.estimatedPaise in 0..MAX_MONEY && line.spentPaise in 0..MAX_MONEY) { "Amounts must be positive and within the supported limit." }
    }
    fun moneyToPaise(value:String):Long? = runCatching {
        value.trim().toBigDecimal().setScale(2,java.math.RoundingMode.UNNECESSARY).movePointRight(2).longValueExact()
    }.getOrNull()?.takeIf { it in 0..MAX_MONEY }
    fun progress(tasks:List<ConstructionTask>,roomId:String?=null):Float {
        val included=tasks.filter { roomId==null || it.roomId==roomId }
        return if(included.isEmpty())0f else included.filter{it.done}.sumOf{it.weight}.toFloat()/included.sumOf{it.weight}
    }
    fun nextMaintenance(item:MaintenanceItem,today:LocalDate):MaintenanceItem? {
        require(item.repeatMonths in 0..60)
        return if(item.repeatMonths==0)null else item.copy(id=UUID.randomUUID().toString(),
            dueEpochDay=maxOf(item.dueEpochDay,today.toEpochDay()).let { LocalDate.ofEpochDay(it).plusMonths(item.repeatMonths.toLong()).toEpochDay() },
            completedEpochDay=null)
    }
    fun validateArchive(archive:ProjectArchive) {
        require(archive.formatVersion in 1..4) { "This backup format is not supported." }
        val w=archive.workspace
        require(com.dwellora.app.feature.projects.domain.ProjectValidator().validate(w.project).isEmpty()) { "The backup project brief is invalid." }
        PlanRules.requireValid(w.plan)
        w.arReference?.requireValid()
        require(w.tasks.size<=320 && w.budget.size<=200 && w.snapshots.size<=40 && w.photos.size<=40 && w.maintenance.size<=100)
        TaskDependencies.requireValid(w.tasks)
        w.tasks.forEach(::validateTask); w.budget.forEach(::validateBudget)
        w.snapshots.forEach { require(it.title.length in 1..100); PlanRules.requireValid(it.state.plan)
            require(it.state.tasks.size<=320 && it.state.budget.size<=200)
            TaskDependencies.requireValid(it.state.tasks)
            it.state.tasks.forEach(::validateTask); it.state.budget.forEach(::validateBudget) }
        requireValidPhotos(w.photos)
        w.maintenance.forEach { require(it.title.length in 2..100 && it.repeatMonths in 0..60 &&
            it.dueEpochDay in 0..100_000 && (it.completedEpochDay==null || it.completedEpochDay in 0..100_000)) }
    }
    fun requireValidPhotos(photos:List<SitePhoto>){
        require(photos.map{it.id}.distinct().size==photos.size){"Photo identifiers must be unique."}
        photos.forEach{photo->
            require(photo.id.isNotBlank() && PlanRules.safeAssetName(photo.fileName) && photo.caption.length<=200 && photo.roomId.isNotBlank())
            photo.alignment?.let{alignment->alignment.requireValid()
                require(photo.kind==PhotoKind.REALITY && photos.any{it.id==alignment.referencePhotoId && it.kind==PhotoKind.DREAM && it.roomId==photo.roomId}){"Alignment must reference a dream photograph of this room."}
            }
        }
    }
}
