package com.dwellora.app.feature.design.domain

import com.dwellora.app.feature.projects.domain.HouseProject
import com.dwellora.app.feature.projects.domain.RoomType
import com.dwellora.app.feature.planner.domain.GenerateConceptLayout
import kotlinx.serialization.Serializable
import kotlin.math.*

@Serializable data class PlanPoint(val x: Float, val z: Float) {
    fun distance(other: PlanPoint) = hypot(x - other.x, z - other.z)
    fun snapped(step: Float = 0.1f) = PlanPoint(round(x / step) * step, round(z / step) * step)
}
@Serializable enum class FloorFinish(val label: String, val argb: Long) {
    SAGE("Sage", 0xFFB8CBB0), OAK("Oak", 0xFFD3B78E), STONE("Stone", 0xFFCCD0C9),
    CLAY("Terracotta", 0xFFD4A58A), IVORY("Ivory", 0xFFECE3CF);
}
@Serializable enum class WallFinish(val label: String, val argb: Long) {
    IVORY("Ivory", 0xFFF1EBDD), SAND("Sand", 0xFFD7C1A1), SAGE("Sage", 0xFFB2C1AA), FOREST("Forest", 0xFF375545);
}
@Serializable enum class RoofStyle(val label:String){FLAT("Flat"),GABLE("Gable"),HIP("Hip")}
@Serializable data class PlanRoom(
    val id: String, val name: String, val type: RoomType, val floor: Int,
    val x: Float, val z: Float, val width: Float, val depth: Float,
    val finish: FloorFinish = FloorFinish.OAK,
    val outline:List<PlanPoint> = emptyList(),
    val roofStyle:RoofStyle = RoofStyle.FLAT,
) {
    val area:Float get()=if(outline.isEmpty())width*depth else PolygonGeometry.area(vertices())
    fun vertices():List<PlanPoint> = (outline.ifEmpty{listOf(PlanPoint(-0.5f,-0.5f),PlanPoint(0.5f,-0.5f),PlanPoint(0.5f,0.5f),PlanPoint(-0.5f,0.5f))})
        .map{PlanPoint(x+it.x*width,z+it.z*depth)}
    fun contains(point:PlanPoint)=if(outline.isEmpty())abs(point.x-x)<=width/2 && abs(point.z-z)<=depth/2 else PolygonGeometry.contains(vertices(),point)
    fun interiorPoint():PlanPoint=if(outline.isEmpty())PlanPoint(x,z)else PolygonGeometry.interiorPoint(vertices())
}
@Serializable data class PlanWall(
    val id: String, val floor: Int, val a: PlanPoint, val b: PlanPoint,
    val height: Float = 2.8f, val thickness: Float = 0.12f, val roomId: String? = null,
) {
    val length: Float get() = a.distance(b)
    val horizontal: Boolean get() = abs(a.z - b.z) < 0.001f
}
@Serializable enum class OpeningKind { DOOR, WINDOW }
@Serializable data class PlanOpening(
    val id: String, val wallId: String, val fraction: Float = 0.5f,
    val width: Float = 0.9f, val height: Float = 2.1f, val sill: Float = 0f,
    val kind: OpeningKind = OpeningKind.DOOR,
)
@Serializable enum class FurnitureKind(val label: String, val width: Float, val depth: Float) {
    BED("Bed", 1.6f, 2f), SOFA("Sofa", 2f, 0.9f), TABLE("Dining table", 1.4f, 0.85f),
    COUNTER("Kitchen counter", 1.8f, 0.6f), WARDROBE("Wardrobe", 1.5f, 0.6f),
    PLANT("Planter", 0.4f, 0.4f), STAIRS("Decorative stair model", 1f, 3f);
}
@Serializable data class PlanFurniture(
    val id: String, val roomId: String, val kind: FurnitureKind, val x: Float, val z: Float,
    val rotation: Int = 0,
)
@Serializable enum class ServiceKind { ELECTRICAL, PLUMBING }
@Serializable data class ServiceRun(val id: String, val floor: Int, val kind: ServiceKind, val a: PlanPoint, val b: PlanPoint)
@Serializable data class BlueprintReference(
    val fileName: String, val pixelWidth: Int, val pixelHeight: Int, val metresPerPixel: Float,
    val center: PlanPoint = PlanPoint(0f, 0f), val opacity: Float = 0.45f, val floor:Int=0,val rotationDegrees:Float=0f,
) {
    val width: Float get() = pixelWidth * metresPerPixel
    val depth: Float get() = pixelHeight * metresPerPixel
}
@Serializable data class PlanDocument(
    val schemaVersion: Int = 3, val revision: Long = 0, val plotWidth: Float, val plotDepth: Float,
    val floorCount: Int, val rooms: List<PlanRoom>, val extraWalls: List<PlanWall> = emptyList(),
    val openings: List<PlanOpening> = emptyList(), val furniture: List<PlanFurniture> = emptyList(),
    val services: List<ServiceRun> = emptyList(), val wallFinish: WallFinish = WallFinish.IVORY,
    val blueprint: BlueprintReference? = null,
    val blueprints:List<BlueprintReference> = emptyList(),
    val staircases:List<PlanStair> = emptyList(),
    val solarStudy:SolarStudy?=null,
) {
    fun allBlueprints():List<BlueprintReference> =(listOfNotNull(blueprint)+blueprints).distinctBy{it.floor}
    fun blueprintFor(floor:Int)=allBlueprints().firstOrNull{it.floor==floor}
    fun withBlueprint(floor:Int,value:BlueprintReference?)=copy(blueprint=null,
        blueprints=allBlueprints().filterNot{it.floor==floor}+listOfNotNull(value?.copy(floor=floor)))
    fun walls(): List<PlanWall> = rooms.flatMap { room ->
        if(room.outline.isNotEmpty()){
            val points=room.vertices()
            points.indices.map{i->PlanWall("${room.id}:P$i",room.floor,points[i],points[(i+1)%points.size],roomId=room.id)}
        }else{
        val left = room.x-room.width/2; val right = room.x+room.width/2
        val top = room.z-room.depth/2; val bottom = room.z+room.depth/2
        listOf(
            PlanWall("${room.id}:N",room.floor,PlanPoint(left,top),PlanPoint(right,top),roomId=room.id),
            PlanWall("${room.id}:E",room.floor,PlanPoint(right,top),PlanPoint(right,bottom),roomId=room.id),
            PlanWall("${room.id}:S",room.floor,PlanPoint(left,bottom),PlanPoint(right,bottom),roomId=room.id),
            PlanWall("${room.id}:W",room.floor,PlanPoint(left,top),PlanPoint(left,bottom),roomId=room.id),
        )
        }
    } + extraWalls
    val totalArea: Float get() = rooms.sumOf { it.area.toDouble() }.toFloat()
}

class CreatePlanFromBrief {
    operator fun invoke(project: HouseProject): PlanDocument {
        val concept = GenerateConceptLayout()(project)
        val raw = concept.rooms.map { PlanRoom(it.id, it.label, it.type, it.floor, it.x, it.z, it.width, it.depth,
            when(it.type) { RoomType.BATHROOM -> FloorFinish.STONE; RoomType.LIVING -> FloorFinish.IVORY; else -> FloorFinish.OAK }) }
        val rooms=if(raw.all{it.width>=0.8f && it.depth>=0.8f})raw else buildList {
            repeat(project.floorCount){f ->
                val floorRooms=raw.filter{it.floor==f}
                if(floorRooms.isEmpty())return@repeat
                val columns=ceil(sqrt(floorRooms.size*project.plotWidthMeters/project.plotLengthMeters)).toInt()
                    .coerceIn(1,min(floorRooms.size,(project.plotWidthMeters/0.8).toInt().coerceAtLeast(1)))
                val rows=ceil(floorRooms.size.toDouble()/columns).toInt()
                val footprint=project.footprintSqm.toFloat()
                val lower=max(0.8f*columns,footprint/project.plotLengthMeters.toFloat())
                val upper=min(project.plotWidthMeters.toFloat(),footprint/(0.8f*rows))
                val width=sqrt(footprint*columns/rows).coerceIn(lower,upper)
                val depth=footprint/width
                floorRooms.forEachIndexed{i,room -> add(room.copy(x=-width/2+(i%columns+0.5f)*width/columns,
                    z=-depth/2+(i/columns+0.5f)*depth/rows,width=width/columns,depth=depth/rows))}
            }
        }
        return PlanDocument(plotWidth=project.plotWidthMeters.toFloat(),plotDepth=project.plotLengthMeters.toFloat(),
            floorCount=project.floorCount,rooms=rooms)
    }
}

object PlanRules {
    fun errors(plan: PlanDocument): List<String> = buildList {
        // Reject oversized imported arrays before polygon expansion or pairwise checks.
        if(plan.rooms.size>64 || plan.rooms.any{it.outline.size>32} || plan.extraWalls.size>128 ||
            plan.openings.size>128 || plan.furniture.size>128 || plan.services.size>128 ||
            plan.staircases.size>16 || plan.blueprints.size>6){
            add("This design exceeds the supported room, corner or object limit.");return@buildList
        }
        plan.solarStudy?.let{try{it.requireValid()}catch(e:IllegalArgumentException){add(e.message?:"Invalid solar study.")}}
        if (plan.schemaVersion !in 1..3) add("This plan format is not supported.")
        if (!plan.plotWidth.isFinite() || !plan.plotDepth.isFinite() || plan.plotWidth !in 3f..200f || plan.plotDepth !in 3f..200f)
            add("Plot dimensions must be between 3 and 200 m.")
        if (plan.floorCount !in 1..6) add("Choose 1–6 floors.")
        if (plan.rooms.size !in 0..64) add("A design supports up to 64 rooms.")
        if (plan.rooms.map { it.id }.distinct().size != plan.rooms.size) add("Room identifiers must be unique.")
        plan.rooms.forEach { room ->
            if (room.id.isBlank() || room.id.length > 80 || room.name.trim().length !in 1..60) add("Give every room a name and a valid identifier.")
            if (room.floor !in 0 until plan.floorCount || listOf(room.x,room.z,room.width,room.depth).any { !it.isFinite() } ||
                room.width !in 0.8f..200f || room.depth !in 0.8f..200f) add("Room dimensions must be at least 0.8 m and use an existing floor.")
            if(room.outline.isNotEmpty() && (room.outline.size !in 3..32 || room.outline.any{!it.x.isFinite() || !it.z.isFinite() || it.x !in -0.5001f..0.5001f || it.z !in -0.5001f..0.5001f} ||
                !PolygonGeometry.isSimple(room.vertices())))add("Room outlines need 3–32 distinct corners without crossing edges.")
            if(room.outline.isNotEmpty() && (abs(room.outline.minOf{it.x}+.5f)>.001f || abs(room.outline.maxOf{it.x}-.5f)>.001f ||
                abs(room.outline.minOf{it.z}+.5f)>.001f || abs(room.outline.maxOf{it.z}-.5f)>.001f))add("The polygon outline must span its stated room dimensions.")
            if(room.roofStyle==RoofStyle.GABLE && room.outline.isNotEmpty())add("Gable roofs currently need rectangular rooms. Choose Flat or Hip for polygon rooms.")
            if(room.roofStyle==RoofStyle.HIP && room.outline.isNotEmpty() && !PolygonGeometry.isConvex(room.vertices()))add("Hip roofs need a convex outline. Use a flat roof for a concave room.")
            if (abs(room.x)+room.width/2 > plan.plotWidth/2+0.01f || abs(room.z)+room.depth/2 > plan.plotDepth/2+0.01f)
                add("Rooms must stay inside the plot.")
        }
        plan.rooms.forEachIndexed { index, a -> plan.rooms.drop(index+1).filter { it.floor==a.floor }.forEach { b ->
            if ((a.width+b.width)/2-abs(a.x-b.x)>0.0001f && (a.depth+b.depth)/2-abs(a.z-b.z)>0.0001f &&
                PolygonGeometry.isSimple(a.vertices()) && PolygonGeometry.isSimple(b.vertices()) && PolygonGeometry.overlaps(a.vertices(),b.vertices()))
                add("Rooms cannot overlap on the same floor.")
        } }
        if (plan.extraWalls.size > 128 || plan.openings.size > 128 || plan.furniture.size > 128 || plan.services.size > 128)
            add("This design exceeds the supported object limit.")
        plan.extraWalls.forEach { wall ->
            if (wall.floor !in 0 until plan.floorCount || !inside(plan,wall.a) || !inside(plan,wall.b) ||
                wall.id.isBlank() || wall.id.length>80 || wall.length < 0.2f ||
                wall.height !in 0.4f..4f || wall.thickness !in 0.08f..0.4f) add("Walls need distinct endpoints inside the plot and valid dimensions.")
        }
        val walls = plan.walls().associateBy { it.id }
        if (walls.size != plan.walls().size) add("Wall identifiers must be unique.")
        plan.openings.forEach { opening ->
            val wall = walls[opening.wallId]
            if (wall==null || listOf(opening.fraction,opening.width,opening.height,opening.sill).any { !it.isFinite() } ||
                opening.fraction !in 0f..1f || opening.width !in 0.3f..5f || opening.height !in 0.4f..3f ||
                opening.sill < 0 || (opening.height+opening.sill > wall.height ||
                opening.fraction*wall.length-opening.width/2 < 0.04f ||
                opening.fraction*wall.length+opening.width/2 > wall.length-0.04f)) add("An opening must fit completely inside its wall.")
        }
        plan.openings.forEachIndexed { i,a ->
            val wa=walls[a.wallId]
            if(wa!=null)plan.openings.drop(i+1).forEach { b ->
                val wb=walls[b.wallId]
                if(wb!=null && wa.floor==wb.floor && abs(PolygonGeometry.cross(wa.a,wa.b,wb.a))<0.001f && abs(PolygonGeometry.cross(wa.a,wa.b,wb.b))<0.001f){
                    fun center(o:PlanOpening,w:PlanWall)=PlanPoint(w.a.x+(w.b.x-w.a.x)*o.fraction,w.a.z+(w.b.z-w.a.z)*o.fraction)
                    if(center(a,wa).distance(center(b,wb))<(a.width+b.width)/2-0.001f &&
                        min(a.sill+a.height,b.sill+b.height)>max(a.sill,b.sill)+0.001f)add("Openings cannot overlap on the same wall.")
                }
            }
        }
        plan.furniture.forEach { item ->
            val room=plan.rooms.firstOrNull { it.id==item.roomId }
            val w=if(item.rotation%180==0)item.kind.width else item.kind.depth
            val d=if(item.rotation%180==0)item.kind.depth else item.kind.width
            if (room==null || !item.x.isFinite() || !item.z.isFinite() || item.rotation !in listOf(0,90,180,270) ||
                !PolygonGeometry.footprintFits(room,item.x,item.z,w,d)) add("Furniture must fit inside its assigned room.")
        }
        plan.services.forEach { run ->
            if (run.floor !in 0 until plan.floorCount || !inside(plan,run.a) || !inside(plan,run.b) || run.a.distance(run.b)<0.1f)
                add("Service runs must have two distinct points inside the plot.")
        }
        listOf(plan.openings.map{it.id},plan.furniture.map{it.id},plan.services.map{it.id}).forEach {
            if (it.any { id->id.isBlank() || id.length>80 } || it.distinct().size!=it.size) add("Object identifiers must be valid and unique.")
        }
        // Cross-object stair rules require valid room and furniture geometry first.
        if(isEmpty())addAll(StairGeometry.errors(plan))
        val references=listOfNotNull(plan.blueprint)+plan.blueprints
        if(references.size>6 || references.map{it.floor}.distinct().size!=references.size)add("Use at most one blueprint per floor.")
        plan.allBlueprints().forEach {
            if (it.floor !in 0 until plan.floorCount || !it.rotationDegrees.isFinite() || it.rotationDegrees !in -360f..360f || !safeAssetName(it.fileName) || it.pixelWidth !in 1..4096 || it.pixelHeight !in 1..4096 ||
                !it.metresPerPixel.isFinite() || it.metresPerPixel !in 0.0001f..1f ||
                !it.center.x.isFinite() || !it.center.z.isFinite() || it.opacity !in 0f..1f) add("Blueprint scale or image reference is invalid.")
        }
    }.distinct()
    fun inside(plan:PlanDocument,p:PlanPoint) = p.x.isFinite() && p.z.isFinite() && abs(p.x)<=plan.plotWidth/2+0.001f && abs(p.z)<=plan.plotDepth/2+0.001f
    fun safeAssetName(name:String) = Regex("[a-zA-Z0-9_-]{1,100}\\.(jpg|png)").matches(name)
    fun requireValid(plan:PlanDocument) { require(errors(plan).isEmpty()) { errors(plan).first() } }
}

/** Every edit is validated before entering a bounded immutable undo history. */
class PlanHistory(initial: PlanDocument) {
    var current: PlanDocument = initial; private set
    private val past=ArrayDeque<PlanDocument>()
    private val future=ArrayDeque<PlanDocument>()
    val canUndo get()=past.isNotEmpty()
    val canRedo get()=future.isNotEmpty()
    fun apply(value:PlanDocument) {
        PlanRules.requireValid(value)
        if(value==current) return
        past.addLast(current); if(past.size>50)past.removeFirst()
        current=value; future.clear()
    }
    fun undo() { if(canUndo) {future.addLast(current);current=past.removeLast()} }
    fun redo() { if(canRedo) {past.addLast(current);current=future.removeLast()} }
    fun saved(value:PlanDocument) { current=value }
    fun snapshot()=PlanHistoryState(current,past.toList(),future.toList())
    companion object {
        fun restore(state:PlanHistoryState):PlanHistory {
            require(state.past.size+state.future.size<=50) { "This edit history is too large." }
            (state.past+state.current+state.future).forEach(PlanRules::requireValid)
            return PlanHistory(state.current).also { it.past.addAll(state.past);it.future.addAll(state.future) }
        }
    }
}

/** Each state is stored in its own database row, avoiding a large history cursor cell. */
data class PlanHistoryState(val current:PlanDocument,val past:List<PlanDocument> = emptyList(),val future:List<PlanDocument> = emptyList())
data class DesignDraft(val baseRevision:Long,val history:PlanHistoryState,val updatedAt:Long=System.currentTimeMillis())
