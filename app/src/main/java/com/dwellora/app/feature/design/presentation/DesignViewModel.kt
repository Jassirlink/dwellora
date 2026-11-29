package com.dwellora.app.feature.design.presentation

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.feature.design.data.BlueprintAnalyzer
import com.dwellora.app.feature.build.domain.WorkspaceRepository
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.domain.RoomType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import kotlin.math.*

enum class DesignTool(val label:String) { SELECT("Select / move"), ROOM("Room"), POLYGON("Polygon"), WALL("Wall"), DOOR("Door"),
    WINDOW("Window"), ELECTRICAL("Wire"), PLUMBING("Pipe"), CALIBRATE("Scale image") }
data class DesignUiState(
    val plan:PlanDocument?=null,val name:String="",val floor:Int=0,val tool:DesignTool=DesignTool.SELECT,
    val selectedRoom:String?=null,val selectedWall:String?=null,val selectedFurniture:String?=null,
    val loading:Boolean=true,val busy:Boolean=false,val dirty:Boolean=false,val error:String?=null,
    val canUndo:Boolean=false,val canRedo:Boolean=false,val saved:Boolean=false,
    val polygonDraft:List<PlanPoint> = emptyList(),val selectedOpening:String?=null,
    val draftSaving:Boolean=false,val recovered:Boolean=false,
    val detection:BlueprintDetection?=null,
)

@HiltViewModel
class DesignViewModel @Inject constructor(private val savedState:SavedStateHandle,
    private val repository:WorkspaceRepository,private val assets:UserAssets,
    private val analyzer:BlueprintAnalyzer=BlueprintAnalyzer(assets)):ViewModel() {
    val projectId:String=checkNotNull(savedState["projectId"])
    private val mutable=MutableStateFlow(DesignUiState())
    val state=mutable.asStateFlow()
    private var history:PlanHistory?=null
    private var baseline:PlanDocument?=null
    private var revision=0L
    private var calibrationDistance=1f
    private var draftJob:Job?=null
    private val draftLock=Mutex()
    init {load()}
    fun load(discardDraft:Boolean=false) {
        if(mutable.value.busy)return
        viewModelScope.launch {
            mutable.value=mutable.value.copy(loading=true,error=null)
            try {
                draftJob?.cancelAndJoin()
                if(discardDraft)repository.discardDraft(projectId)
                val workspace=repository.get(projectId)?:error("This project no longer exists.")
                baseline=workspace.plan
                val draft=if(discardDraft)null else repository.draft(projectId)
                val legacy=if(!discardDraft && draft==null)savedState.get<String>("designDraft")else null
                val plan=draft?.history?.current?:legacy?.let{ProjectJson.decode<PlanDocument>(it)}?:workspace.plan
                revision=draft?.baseRevision?:if(legacy!=null)savedState["designBaseRevision"]?:workspace.plan.revision else workspace.plan.revision
                history=draft?.let{PlanHistory.restore(it.history)}?:PlanHistory(plan)
                mutable.value=DesignUiState(plan,workspace.project.name,loading=false,
                    dirty=plan.copy(revision=0)!=workspace.plan.copy(revision=0),canUndo=history!!.canUndo,canRedo=history!!.canRedo,recovered=draft!=null || legacy!=null)
                if(legacy!=null)repository.saveDraft(projectId,DesignDraft(revision,history!!.snapshot()))
                savedState.remove<String>("designDraft");savedState.remove<Long>("designBaseRevision")
            }catch(cancelled:CancellationException){throw cancelled}catch(error:Exception){
                mutable.value=mutable.value.copy(loading=false,error=error.message?:"Unable to open the design.")
            }
        }
    }
    fun tool(value:DesignTool){mutable.value=mutable.value.copy(tool=value,error=null,polygonDraft=emptyList())}
    fun floor(value:Int){mutable.value=mutable.value.copy(floor=value,selectedRoom=null,selectedWall=null,selectedFurniture=null,selectedOpening=null,polygonDraft=emptyList())}
    fun clearSelection(){mutable.value=mutable.value.copy(selectedRoom=null,selectedWall=null,selectedFurniture=null,selectedOpening=null)}
    fun clearError(){mutable.value=mutable.value.copy(error=null)}
    private fun publish() {
        val h=history?:return
        mutable.value=mutable.value.copy(plan=h.current,canUndo=h.canUndo,canRedo=h.canRedo,
            dirty=h.current.copy(revision=0)!=baseline?.copy(revision=0),error=null,saved=false,draftSaving=true)
        val draft=DesignDraft(revision,h.snapshot())
        draftJob?.cancel()
        draftJob=viewModelScope.launch {
            try {
                draftLock.withLock { repository.saveDraft(projectId,draft) }
                if(history?.snapshot()==draft.history)mutable.value=mutable.value.copy(draftSaving=false)
            }catch(cancelled:CancellationException){throw cancelled}catch(error:Exception){
                mutable.value=mutable.value.copy(draftSaving=false,error="Draft recovery could not be updated. Save before leaving. ${error.message.orEmpty()}")
            }
        }
    }
    fun change(transform:(PlanDocument)->PlanDocument) {
        if(mutable.value.busy || mutable.value.loading)return
        try {val old=history!!.current
            val next=transform(old)
            val removed=old.rooms.map{it.id}.toSet()-next.rooms.map{it.id}.toSet()
            history?.apply(next.copy(staircases=next.staircases.filterNot{it.lowerRoomId in removed || it.upperRoomId in removed}));publish()}catch(error:IllegalArgumentException){
            mutable.value=mutable.value.copy(error=error.message?:"This edit is not valid.")
        }
    }
    fun undo(){if(state.value.polygonDraft.isNotEmpty()){mutable.value=state.value.copy(polygonDraft=state.value.polygonDraft.dropLast(1));return};history?.undo();publish()}
    fun redo(){history?.redo();publish()}
    fun save(onSaved:(()->Unit)?=null) {
        val plan=history?.current?:return
        if(mutable.value.busy)return
        viewModelScope.launch {
            mutable.value=mutable.value.copy(busy=true,error=null)
            try {
                draftJob?.cancelAndJoin()
                val saved=repository.savePlan(projectId,plan,revision)
                revision=saved.revision;baseline=saved;history?.saved(saved)
                savedState.remove<String>("designDraft");savedState.remove<Long>("designBaseRevision")
                mutable.value=mutable.value.copy(plan=saved,busy=false,dirty=false,saved=true,draftSaving=false,recovered=false)
                onSaved?.invoke()
            }catch(cancelled:CancellationException){throw cancelled}catch(error:Exception){
                mutable.value=mutable.value.copy(busy=false,error=error.message?:"The design could not be saved.")
            }
        }
    }
    fun leave(onLeave:()->Unit) {
        if(mutable.value.busy)return
        viewModelScope.launch {
            mutable.value=mutable.value.copy(busy=true)
            draftJob?.join()
            try {
                history?.let{h->draftLock.withLock{repository.saveDraft(projectId,DesignDraft(revision,h.snapshot()))}}
                mutable.value=mutable.value.copy(busy=false,draftSaving=false)
                onLeave()
            }catch(cancelled:CancellationException){throw cancelled}catch(error:Exception){
                mutable.value=mutable.value.copy(busy=false,error="Your draft could not be kept. Save or retry before leaving. ${error.message.orEmpty()}")
            }
        }
    }
    fun select(point:PlanPoint) {
        val p=state.value.plan?:return;val floor=state.value.floor
        val furniture=p.furniture.lastOrNull { item ->
            val room=p.rooms.firstOrNull{it.id==item.roomId}
            val w=if(item.rotation%180==0)item.kind.width else item.kind.depth
            val d=if(item.rotation%180==0)item.kind.depth else item.kind.width
            room?.floor==floor && abs(point.x-item.x)<=w/2 && abs(point.z-item.z)<=d/2
        }
        val wall=if(furniture==null)WallGeometry.nearestWall(p,floor,point,0.15f) else null
        val opening=if(furniture==null)p.openings.firstOrNull{o->p.walls().firstOrNull{it.id==o.wallId && it.floor==floor}?.let{w->
            WallGeometry.distanceTo(w,point)<0.25f && WallGeometry.point(w,o.fraction).distance(point)<o.width/2+0.1f}==true}else null
        val selectedWall=opening?.let{o->p.walls().firstOrNull{it.id==o.wallId}}?:wall
        val room=p.rooms.lastOrNull{it.floor==floor && it.contains(point)}
        mutable.value=mutable.value.copy(selectedFurniture=furniture?.id,selectedWall=selectedWall?.id,selectedOpening=opening?.id,
            selectedRoom=furniture?.roomId?:selectedWall?.roomId?:room?.id,error=null)
    }
    fun selectRoom(id:String) {mutable.value=mutable.value.copy(selectedRoom=id,selectedWall=null,selectedFurniture=null,selectedOpening=null)}
    fun tap(point:PlanPoint) {
        when(state.value.tool) {
            DesignTool.POLYGON->{
                val snapped=point.snapped();val points=state.value.polygonDraft
                if(points.size>=3 && snapped.distance(points.first())<0.35f)finishPolygon()
                else if(points.size>=32)mutable.value=state.value.copy(error="A polygon supports up to 32 corners.")
                else mutable.value=state.value.copy(polygonDraft=points+snapped,error=null)
            }
            DesignTool.SELECT -> select(point)
            DesignTool.DOOR,DesignTool.WINDOW -> {
                val p=state.value.plan?:return
                val wall=WallGeometry.nearestWall(p,state.value.floor,point,0.5f)
                if(wall==null){mutable.value=mutable.value.copy(error="Tap close to a wall to add an opening.");return}
                val width=min(if(state.value.tool==DesignTool.DOOR)0.9f else 1.2f,wall.length-0.12f)
                if(width<0.3f){mutable.value=mutable.value.copy(error="Choose a longer wall.");return}
                val dx=wall.b.x-wall.a.x;val dz=wall.b.z-wall.a.z
                val fraction=(((point.x-wall.a.x)*dx+(point.z-wall.a.z)*dz)/(wall.length*wall.length))
                    .coerceIn((width/2+0.05f)/wall.length,1-(width/2+0.05f)/wall.length)
                val window=state.value.tool==DesignTool.WINDOW
                change{it.copy(openings=it.openings+PlanOpening(UUID.randomUUID().toString(),wall.id,fraction,width,
                    if(window)1.2f else 2.1f,if(window)0.9f else 0f,if(window)OpeningKind.WINDOW else OpeningKind.DOOR))}
            }
            else -> Unit
        }
    }
    fun drag(start:PlanPoint,end:PlanPoint) {
        val a=start.snapped();val b=end.snapped();val floor=state.value.floor
        when(state.value.tool) {
            DesignTool.POLYGON,DesignTool.DOOR,DesignTool.WINDOW -> Unit
            DesignTool.ROOM -> {
                val w=abs(b.x-a.x);val d=abs(b.z-a.z)
                val room=PlanRoom(UUID.randomUUID().toString(),"New room",RoomType.LIVING,floor,(a.x+b.x)/2,(a.z+b.z)/2,w,d)
                change{it.copy(rooms=it.rooms+room)};if(state.value.error==null)selectRoom(room.id)
            }
            DesignTool.WALL -> change { p ->
                p.copy(extraWalls=p.extraWalls+PlanWall(UUID.randomUUID().toString(),floor,a,b))
            }
            DesignTool.ELECTRICAL,DesignTool.PLUMBING -> change{p -> p.copy(services=p.services+ServiceRun(UUID.randomUUID().toString(),floor,
                if(state.value.tool==DesignTool.ELECTRICAL)ServiceKind.ELECTRICAL else ServiceKind.PLUMBING,a,b))}
            DesignTool.CALIBRATE -> {
                val distance=a.distance(b)
                if(distance<0.1f){mutable.value=mutable.value.copy(error="Drag between two distinct reference points.");return}
                change{p ->
                    val image=requireNotNull(p.blueprintFor(floor)){"Import a blueprint for this floor first."}
                    val ratio=calibrationDistance/distance
                    p.withBlueprint(floor,image.copy(metresPerPixel=image.metresPerPixel*ratio,
                        center=PlanPoint(a.x+(image.center.x-a.x)*ratio,a.z+(image.center.z-a.z)*ratio)))
                }
                if(state.value.error==null)tool(DesignTool.SELECT)
            }
            DesignTool.SELECT -> {
                select(start)
                val furniture=state.value.selectedFurniture;val wall=state.value.selectedWall;val room=state.value.selectedRoom
                val dx=b.x-a.x;val dz=b.z-a.z
                change{p -> when {
                    furniture!=null -> p.copy(furniture=p.furniture.map { item -> if(item.id==furniture) {
                        val target=p.rooms.firstOrNull{it.floor==floor && it.contains(PlanPoint(item.x+dx,item.z+dz))}
                        item.copy(x=item.x+dx,z=item.z+dz,roomId=target?.id?:item.roomId)
                    }else item })
                    wall!=null && p.extraWalls.any{it.id==wall} -> p.copy(extraWalls=p.extraWalls.map {
                        if(it.id==wall)it.copy(a=PlanPoint(it.a.x+dx,it.a.z+dz),b=PlanPoint(it.b.x+dx,it.b.z+dz))else it })
                    wall!=null && room!=null && p.rooms.first{it.id==room}.outline.isNotEmpty() -> resizePolygonEdge(p,room,wall,dx,dz)
                    wall!=null && room!=null && p.rooms.first{it.id==room}.outline.isEmpty() -> resizeWall(p,room,wall.takeLast(1),dx,dz)
                    room!=null -> p.copy(rooms=p.rooms.map{if(it.id==room)it.copy(x=it.x+dx,z=it.z+dz)else it},
                        furniture=p.furniture.map{if(it.roomId==room)it.copy(x=it.x+dx,z=it.z+dz)else it})
                    else -> p
                }}
            }
        }
    }
    private fun resizePolygonEdge(p:PlanDocument,id:String,wallId:String,dx:Float,dz:Float):PlanDocument{
        val room=p.rooms.first{it.id==id};val points=room.vertices().toMutableList()
        val edge=wallId.substringAfterLast(":P").toInt()
        listOf(edge,(edge+1)%points.size).forEach{i->points[i]=PlanPoint(points[i].x+dx,points[i].z+dz)}
        val updated=PolygonGeometry.fromWorldPoints(id,room.name,room.type,room.floor,points).copy(finish=room.finish,roofStyle=room.roofStyle)
        require(updated.outline.size==room.outline.size){"Keep distinct corners when moving an edge."}
        return p.copy(rooms=p.rooms.map{if(it.id==id)updated else it})
    }
    private fun resizeWall(p:PlanDocument,id:String,side:String,dx:Float,dz:Float):PlanDocument=p.copy(rooms=p.rooms.map{room ->
        if(room.id!=id)room else when(side) {
            "N"->room.copy(z=room.z+dz/2,depth=room.depth-dz)
            "S"->room.copy(z=room.z+dz/2,depth=room.depth+dz)
            "W"->room.copy(x=room.x+dx/2,width=room.width-dx)
            else->room.copy(x=room.x+dx/2,width=room.width+dx)
        }
    })
    fun removeSelected() {
        val room=state.value.selectedRoom;val wall=state.value.selectedWall;val item=state.value.selectedFurniture;val opening=state.value.selectedOpening
        change{p -> when{
            opening!=null->p.copy(openings=p.openings.filterNot{it.id==opening})
            item!=null->p.copy(furniture=p.furniture.filterNot{it.id==item})
            wall!=null && p.extraWalls.any{it.id==wall}->p.copy(extraWalls=p.extraWalls.filterNot{it.id==wall},openings=p.openings.filterNot{it.wallId==wall})
            room!=null->p.copy(rooms=p.rooms.filterNot{it.id==room},furniture=p.furniture.filterNot{it.roomId==room},
                openings=p.openings.filterNot{it.wallId.startsWith("$room:")})
            else->p
        }}
        mutable.value=mutable.value.copy(selectedRoom=null,selectedWall=null,selectedFurniture=null,selectedOpening=null)
    }
    fun addFurniture(kind:FurnitureKind) {
        val room=state.value.plan?.rooms?.firstOrNull{it.id==state.value.selectedRoom}?:return
        val plan=state.value.plan?:return
        val item=FurniturePlacement.firstFit(plan,room.id,kind)
        if(item==null){mutable.value=state.value.copy(error="No clear place fits this item without blocking a doorway. Move furniture or choose a smaller item.");return}
        change{it.copy(furniture=it.furniture+item)}
    }
    fun rotateFurniture() {val id=state.value.selectedFurniture;change{p->p.copy(furniture=p.furniture.map{if(it.id==id)it.copy(rotation=(it.rotation+90)%360)else it})}}
    fun addFloor() {val count=state.value.plan?.floorCount?:return;change{it.copy(floorCount=count+1)};if(state.value.error==null)floor(count)}
    fun removeEmptyTopFloor() {
        change{p->require(p.floorCount>1 && p.rooms.none{it.floor==p.floorCount-1}){"Only an empty top floor can be removed."}
            val wallIds=p.extraWalls.filter{it.floor==p.floorCount-1}.map{it.id}.toSet()
            p.copy(floorCount=p.floorCount-1,extraWalls=p.extraWalls.filterNot{it.id in wallIds},
                openings=p.openings.filterNot{it.wallId in wallIds},services=p.services.filter{it.floor<p.floorCount-1},blueprint=null,blueprints=p.allBlueprints().filter{it.floor<p.floorCount-1})}
        floor(0)
    }
    fun clearFloor() {val f=state.value.floor;change{p ->
        val rooms=p.rooms.filter{it.floor==f}.map{it.id}.toSet()
        val wallIds=p.walls().filter{it.floor==f}.map{it.id}.toSet()
        p.copy(rooms=p.rooms.filterNot{it.id in rooms},extraWalls=p.extraWalls.filter{it.floor!=f},
            openings=p.openings.filterNot{it.wallId in wallIds},furniture=p.furniture.filterNot{it.roomId in rooms},services=p.services.filter{it.floor!=f})
    }}
    fun finishPolygon(){
        try{
            val room=PolygonGeometry.fromWorldPoints(UUID.randomUUID().toString(),"New polygon room",RoomType.LIVING,state.value.floor,state.value.polygonDraft)
            change{it.copy(rooms=it.rooms+room)}
            if(state.value.error==null){mutable.value=state.value.copy(polygonDraft=emptyList(),tool=DesignTool.SELECT);selectRoom(room.id)}
        }catch(e:IllegalArgumentException){mutable.value=state.value.copy(error=e.message)}
    }
    fun cancelPolygon(){mutable.value=state.value.copy(polygonDraft=emptyList())}
    fun importBlueprint(uri:Uri,page:Int=0) {
        val p=state.value.plan?:return
        val floor=state.value.floor
        viewModelScope.launch {
            mutable.value=mutable.value.copy(busy=true,error=null)
            try {
                val ref=assets.importImage(uri,p.plotWidth,page)
                mutable.value=mutable.value.copy(busy=false)
                change{it.withBlueprint(floor,ref)}
            }catch(cancelled:CancellationException){throw cancelled}catch(error:Exception){mutable.value=mutable.value.copy(busy=false,error=error.message)}
        }
    }
    fun calibrate(distance:Float) {if(distance.isFinite() && distance>0){calibrationDistance=distance;tool(DesignTool.CALIBRATE)}}
    fun detectBlueprint(threshold:Int,bridgeMetres:Float) {
        if(state.value.busy)return
        val image=state.value.plan?.blueprintFor(state.value.floor)?:return
        viewModelScope.launch {
            mutable.value=state.value.copy(busy=true,error=null)
            try {
                require(bridgeMetres.isFinite() && bridgeMetres in 0f..2f){"Bridge gaps between 0 and 2 metres."}
                val result=analyzer.analyze(image,threshold,bridgeMetres)
                mutable.value=state.value.copy(busy=false,detection=result)
            }catch(cancelled:CancellationException){throw cancelled}catch(error:Exception){mutable.value=state.value.copy(busy=false,error=error.message?:"The blueprint could not be analysed.")}
        }
    }
    fun dismissDetection(){mutable.value=state.value.copy(detection=null)}
    fun acceptDetection(ids:Set<String>,replace:Boolean) {
        val result=state.value.detection?:return
        change { p->
            require(p.blueprintFor(result.image.floor)==result.image){"The blueprint changed. Analyse it again before applying."}
            require(ids.isNotEmpty()){"Select at least one proposed room."}
            p.withDetectedRooms(result.image.floor,result.rooms.filter{it.room.id in ids}.map{it.room},replace)
        }
        if(state.value.error==null){floor(result.image.floor);dismissDetection()}
    }
}
