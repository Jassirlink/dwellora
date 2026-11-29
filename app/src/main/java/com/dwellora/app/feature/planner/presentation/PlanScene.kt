package com.dwellora.app.feature.planner.presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.google.android.filament.MaterialInstance
import com.dwellora.app.core.designsystem.LocalMotion
import com.dwellora.app.feature.design.domain.*
import io.github.sceneview.*
import io.github.sceneview.gesture.Inertia
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.math.Position
import io.github.sceneview.math.Size
import io.github.sceneview.math.Rotation
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

enum class HeatLayer(val label:String) { NONE("Materials"), PROGRESS("Build progress"), BUDGET("Budget heatmap") }
data class SceneSettings(val allFloors:Boolean=false,val cutaway:Boolean=true,val roofRemoval:Float=1f,
    val explode:Float=0f,val night:Float=0f,val electrical:Boolean=false,val plumbing:Boolean=false,
    val heat:HeatLayer=HeatLayer.NONE,val solar:SolarPosition?=null)

class PlanMaterials(loader:MaterialLoader){
    val floors=FloorFinish.entries.associateWith{loader.createColorInstance(Color(it.argb.toInt()),roughness=if(it==FloorFinish.STONE)0.55f else 0.9f).apply{setDoubleSided(true)}}
    val walls=WallFinish.entries.associateWith{loader.createColorInstance(Color(it.argb.toInt()),roughness=0.85f)}
    val ghost=loader.createColorInstance(Color(0xFFF1EBDD).copy(alpha=0.14f),roughness=0.8f).apply{setDoubleSided(true)}
    val selection=loader.createColorInstance(Color(0xFFE0B56C),roughness=0.65f).apply{setDoubleSided(true)}
    val timber=loader.createColorInstance(Color(0xFF947C5D),roughness=0.8f)
    val fabric=loader.createColorInstance(Color(0xFFE4DCC8),roughness=1f)
    val glass=loader.createColorInstance(Color(0xFFB6DADF).copy(alpha=0.35f),roughness=0.15f)
    val base=loader.createColorInstance(Color(0xFF374E40),roughness=0.95f)
    val electrical=loader.createUnlitColorInstance(Color(0xFFFFC64C))
    val plumbing=loader.createUnlitColorInstance(Color(0xFF48B8EC))
    val roofs=(0..8).map{loader.createColorInstance(Color(0xFF526C58).copy(alpha=(it+1)/9f),roughness=0.9f).apply{setDoubleSided(true)}}
    val heat=listOf(0xFFC6CCBE,0xFF9FB99B,0xFF6E986E,0xFFD7B879,0xFFCA7966).map{loader.createColorInstance(Color(it.toInt()),roughness=0.9f).apply{setDoubleSided(true)}}
}
@Composable
fun rememberPlanMaterials(loader:MaterialLoader):PlanMaterials=remember(loader){PlanMaterials(loader)}

/** This exact geometry is shared between the 3D studio and AR anchor content. */
@Composable
fun SceneScope.DesignGeometry(plan:PlanDocument,floor:Int,selectedId:String?,settings:SceneSettings,
    materials:PlanMaterials,progress:Map<String,Float> = emptyMap(),budget:Map<String,Float> = emptyMap()) {
    val floorStep=3f+settings.explode*3.5f
    val xray=settings.electrical || settings.plumbing
    val visibleRooms=plan.rooms.filter{settings.allFloors || it.floor==floor}
    val walls=remember(plan){WallGeometry.boxes(plan)}
    visibleRooms.forEach { room -> key("room:${room.id}") {
        val heat=when(settings.heat){
            HeatLayer.NONE->null
            HeatLayer.PROGRESS->progress[room.id]?.let{when{it>=0.999f->2;it>0f->1;else->0}}
            HeatLayer.BUDGET->budget[room.id]?.let{when{it>1f->4;it>0.8f->3;else->1}}
        }
        val material=when{
            room.id==selectedId->materials.selection
            xray->materials.ghost
            heat!=null->materials.heat[heat]
            settings.heat!=HeatLayer.NONE->materials.heat[0]
            else->materials.floors.getValue(room.finish)
        }
        val alphaIndex=((1-settings.roofRemoval)*8).roundToInt().coerceIn(0,8)
        RoomEnvelope(room,room.floor*floorStep,material,materials.roofs[alphaIndex],if(plan.staircases.any{it.lowerRoomId==room.id})1f else settings.roofRemoval,StairGeometry.holes(plan,room.id))
    }}
    walls.filter{settings.allFloors || it.floor==floor}.forEach { wall -> key(wall.id) {
        val bottom=wall.y-wall.height/2
        val high=if(settings.cutaway)min(wall.y+wall.height/2,0.95f)else wall.y+wall.height/2
        if(high>bottom)CubeNode(size=Size(wall.width,high-bottom,wall.depth),
            position=Position(wall.x,wall.floor*floorStep+(high+bottom)/2,wall.z),rotation=Rotation(y=wall.yaw),
            materialInstance=if(xray)materials.ghost else materials.walls.getValue(plan.wallFinish),
            apply={name=wall.roomId?.let{"room:$it"}})
    }}
    ConnectedStairs(plan,floor,floorStep,settings.allFloors,materials.timber)
    val planWalls=remember(plan){plan.walls().associateBy{it.id}}
    plan.openings.mapNotNull { opening -> planWalls[opening.wallId]?.let { opening to it } }
        .filter { settings.allFloors || it.second.floor==floor }.forEach { (opening,wall) -> key("opening:${opening.id}") {
        val x=wall.a.x+(wall.b.x-wall.a.x)*opening.fraction
        val z=wall.a.z+(wall.b.z-wall.a.z)*opening.fraction
        val y=wall.floor*floorStep+opening.sill+opening.height/2
        if(!settings.cutaway){
            Node(position=Position(x,y,z),rotation=Rotation(y=(-atan2(wall.b.z-wall.a.z,wall.b.x-wall.a.x)*180/PI).toFloat())){
                if(opening.kind==OpeningKind.WINDOW)CubeNode(size=Size(opening.width,opening.height,0.025f),materialInstance=materials.glass)
                listOf(-1,1).forEach{sign->CubeNode(size=Size(0.05f,opening.height,0.13f),position=Position(sign*opening.width/2,0f,0f),materialInstance=materials.timber)}
                CubeNode(size=Size(opening.width+0.05f,0.05f,0.13f),position=Position(0f,opening.height/2,0f),materialInstance=materials.timber)
                if(opening.kind==OpeningKind.WINDOW)CubeNode(size=Size(opening.width+0.05f,0.05f,0.13f),position=Position(0f,-opening.height/2,0f),materialInstance=materials.timber)
            }
        }
    }}
    plan.furniture.mapNotNull { item -> plan.rooms.firstOrNull{it.id==item.roomId}?.let { item to it } }
        .filter { settings.allFloors || it.second.floor==floor }.forEach { (item,room) -> key("furniture:${item.id}") {
        Node(position=Position(item.x,room.floor*floorStep,item.z),rotation=Rotation(y=item.rotation.toFloat())) {
            val w=item.kind.width;val d=item.kind.depth
            fun tag()="room:${room.id}"
            when(item.kind) {
                FurnitureKind.BED -> {
                    CubeNode(size=Size(w,0.3f,d),position=Position(0f,0.15f,0f),materialInstance=materials.timber,apply={name=tag()})
                    CubeNode(size=Size(w*0.96f,0.18f,d*0.96f),position=Position(0f,0.39f,0f),materialInstance=materials.fabric,apply={name=tag()})
                    CubeNode(size=Size(w,0.8f,0.08f),position=Position(0f,0.4f,-d/2),materialInstance=materials.timber,apply={name=tag()})
                }
                FurnitureKind.SOFA -> {
                    CubeNode(size=Size(w,0.4f,d),position=Position(0f,0.2f,0f),materialInstance=materials.fabric,apply={name=tag()})
                    CubeNode(size=Size(w,0.75f,0.16f),position=Position(0f,0.375f,-d/2),materialInstance=materials.timber,apply={name=tag()})
                }
                FurnitureKind.TABLE -> {
                    CubeNode(size=Size(w,0.08f,d),position=Position(0f,0.75f,0f),materialInstance=materials.timber,apply={name=tag()})
                    for(x in listOf(-w/2+0.08f,w/2-0.08f))for(z in listOf(-d/2+0.08f,d/2-0.08f))
                        CubeNode(size=Size(0.08f,0.7f,0.08f),position=Position(x,0.35f,z),materialInstance=materials.timber,apply={name=tag()})
                }
                FurnitureKind.PLANT -> {
                    CylinderNode(radius=0.18f,height=0.35f,position=Position(0f,0.175f,0f),materialInstance=materials.timber)
                    SphereNode(radius=0.25f,position=Position(0f,0.5f,0f),materialInstance=materials.floors.getValue(FloorFinish.SAGE),apply={name=tag()})
                }
                FurnitureKind.STAIRS -> repeat(12){step->
                    val height=(step+1)*2.8f/12
                    CubeNode(size=Size(w,height,d/12),position=Position(0f,height/2,-d/2+(step+0.5f)*d/12),
                        materialInstance=materials.timber,apply={name=tag()})
                }
                else -> {
                    val height=if(item.kind==FurnitureKind.WARDROBE)2f else 0.85f
                    CubeNode(size=Size(w,height,d),position=Position(0f,height/2,0f),materialInstance=materials.timber,apply={name=tag()})
                }
            }
        }
    }}
    plan.services.filter{(settings.allFloors || it.floor==floor) &&
        ((it.kind==ServiceKind.ELECTRICAL && settings.electrical)||(it.kind==ServiceKind.PLUMBING && settings.plumbing))}.forEach { run ->
        key("service:${run.id}") {
            val dx=run.b.x-run.a.x;val dz=run.b.z-run.a.z
            val y=run.floor*floorStep+if(run.kind==ServiceKind.ELECTRICAL)1.15f else 0.3f
            val material=if(run.kind==ServiceKind.ELECTRICAL)materials.electrical else materials.plumbing
            CubeNode(size=Size(run.a.distance(run.b),0.045f,0.045f),
                position=Position((run.a.x+run.b.x)/2,y,(run.a.z+run.b.z)/2),
                rotation=Rotation(y=(-atan2(dz,dx)*180/PI).toFloat()),materialInstance=material)
            SphereNode(radius=0.08f,position=Position(run.a.x,y,run.a.z),materialInstance=material)
            SphereNode(radius=0.08f,position=Position(run.b.x,y,run.b.z),materialInstance=material)
        }
    }
}

@Composable
fun PlanScene(plan:PlanDocument,floor:Int,selectedId:String?,reset:Int,onSelect:(String?)->Unit,onFirstFrame:()->Unit,
    modifier:Modifier=Modifier,viewportPadding:PaddingValues=PaddingValues(),settings:SceneSettings=SceneSettings(),
    progress:Map<String,Float> = emptyMap(),budget:Map<String,Float> = emptyMap(),focusRoom:Boolean=false,
    walkPosition:PlanPoint?=null,walkYaw:Float=0f,walkPitch:Float=0f,onLook:(Float,Float)->Unit={_,_->},
    onCameraChanged:((StudioCameraPose)->Unit)?=null,walkEyeHeight:Float?=null) {
    val engine=rememberEngine()
    val materialLoader=rememberMaterialLoader(engine)
    val materials=rememberPlanMaterials(materialLoader)
    val cameraNode=rememberCameraNode(engine)
    val environmentLoader=rememberEnvironmentLoader(engine)
    val environment=rememberEnvironment(environmentLoader)
    val invalidator=rememberRenderInvalidator()
    val sceneNight=settings.solar?.night?:settings.night
    val light=rememberMainLightNode(engine){
        intensity=settings.solar?.intensity?: (100_000f*(1-sceneNight)+1200f*sceneNight)
        val ray=settings.solar?.ray()
        if(ray!=null)lightDirection=io.github.sceneview.math.Direction(ray[0],ray[1],ray[2])
        else lightDirection=io.github.sceneview.math.Direction(-.5f,-1f,-.4f)
    }
    SideEffect {
        environment.indirectLight?.intensity=30_000f*(1-sceneNight)+800f*sceneNight
        val t=sceneNight
        environment.skybox?.setColor(0.92f*(1-t)+0.035f*t,0.93f*(1-t)+0.055f*t,0.89f*(1-t)+0.07f*t,1f)
        invalidator.requestRender()
    }
    val reduced=LocalMotion.current.reduced
    val selected=plan.rooms.firstOrNull{it.id==selectedId}
    val bounds=remember(plan.rooms,plan.plotWidth,plan.plotDepth){
        if(plan.rooms.isEmpty())floatArrayOf(-plan.plotWidth/2,plan.plotWidth/2,-plan.plotDepth/2,plan.plotDepth/2)
        else floatArrayOf(plan.rooms.minOf{it.x-it.width/2},plan.rooms.maxOf{it.x+it.width/2},
            plan.rooms.minOf{it.z-it.depth/2},plan.rooms.maxOf{it.z+it.depth/2})
    }
    val step=3f+settings.explode*3.5f
    val target=if(focusRoom && selected!=null)selected.interiorPoint().let{Position(it.x,selected.floor*step+0.7f,it.z)}
        else Position((bounds[0]+bounds[1])/2,if(settings.allFloors)(plan.floorCount-1)*step/2 else floor*step+0.3f,(bounds[2]+bounds[3])/2)
    val radius=if(focusRoom && selected!=null)max(selected.width,selected.depth)*2.2f
        else max(max(bounds[1]-bounds[0],bounds[3]-bounds[2]),if(settings.allFloors)plan.floorCount*step else 3f)*1.8f
    val home=Position(target.x+radius*0.6f,target.y+radius*0.65f,target.z+radius*0.8f)
    var cinematic by remember{mutableStateOf(false)}
    var previousTarget by remember{mutableStateOf(target)}
    var previousShot by remember{mutableStateOf<String?>(null)}
    val shot="$floor:$focusRoom:${if(focusRoom)selectedId else null}:$reset:${walkPosition!=null}"
    LaunchedEffect(shot,reduced){
        val first=previousShot==null
        previousShot=shot
        if(!first && walkPosition==null && !reduced){
            val start=cameraNode.worldPosition
            val lookStart=previousTarget
            cinematic=true
            try{
                Animatable(0f).animateTo(1f,spring(dampingRatio=1f,stiffness=60f)){
                    val t=value.coerceIn(0f,1f)
                    cameraNode.position=Position(start.x+(home.x-start.x)*t,start.y+(home.y-start.y)*t,start.z+(home.z-start.z)*t)
                    cameraNode.lookAt(Position(lookStart.x+(target.x-lookStart.x)*t,lookStart.y+(target.y-lookStart.y)*t,lookStart.z+(target.z-lookStart.z)*t))
                    invalidator.requestRender()
                }
            }finally{cinematic=false}
        }
        previousTarget=target
    }
    val manipulator=rememberCameraManipulator(orbitHomePosition=home,
        targetPosition=target,key=reset,inertia=if(reduced)Inertia.None else Inertia.Default)
    SideEffect {
        if(walkPosition!=null) {
            val y=walkEyeHeight?: (floor*step+1.6f);val yaw=walkYaw*PI.toFloat()/180;val pitch=walkPitch*PI.toFloat()/180
            cameraNode.position=Position(walkPosition.x,y,walkPosition.z)
            cameraNode.lookAt(Position(walkPosition.x+sin(yaw),y+tan(pitch),walkPosition.z-cos(yaw)))
        }
    }
    val select by rememberUpdatedState(onSelect);val frame by rememberUpdatedState(onFirstFrame)
    val cameraChanged by rememberUpdatedState(onCameraChanged);val look by rememberUpdatedState(onLook)
    val reported=remember{AtomicBoolean(false)}
    key(if(reduced)reset else 0) {
        SceneView(modifier=modifier.fillMaxSize(),engine=engine,materialLoader=materialLoader,
            environmentLoader=environmentLoader,environment=environment,mainLightNode=light,renderInvalidator=invalidator,
            cameraNode=cameraNode,cameraManipulator=if(walkPosition==null && !cinematic)manipulator else null,
            contentPadding=viewportPadding,autoCenterContent=false,frameRatePolicy=FrameRatePolicy.OnDemand(maxFps=60),
            onGestureListener=rememberOnGestureListener(
                onSingleTapConfirmed={_,node->select(node?.name?.takeIf{it.startsWith("room:")}?.removePrefix("room:"))},
                onScroll={_,_,_,distance->if(walkPosition!=null)look(distance.x,distance.y)}),
            onFrame={
                if(reported.compareAndSet(false,true))frame()
                cameraChanged?.let{val p=cameraNode.worldPosition;it(StudioCameraPose(p.x,p.y,p.z))}
            }) {
            DesignGeometry(plan,floor,selectedId,settings,materials,progress,budget)
        }
    }
}
