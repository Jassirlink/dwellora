package com.dwellora.app.feature.planner.presentation

import android.app.ActivityManager
import android.content.Context
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.Job
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.feature.build.domain.ConstructionRules
import com.dwellora.app.feature.design.domain.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlin.math.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(viewModel:StudioViewModel,onBack:()->Unit,onDesign:()->Unit={},onAR:()->Unit={}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var floor by rememberSaveable{mutableIntStateOf(0)}
    var selectedId by rememberSaveable{mutableStateOf<String?>(null)}
    var snapshotId by rememberSaveable{mutableStateOf<String?>(null)}
    var reset by remember{mutableIntStateOf(0)}
    var retry by remember{mutableIntStateOf(0)}
    var firstFrame by remember(retry){mutableStateOf(false)}
    var stalled by remember(retry){mutableStateOf(false)}
    var controls by remember{mutableStateOf(false)}
    var timeline by remember{mutableStateOf(false)}
    var allFloors by rememberSaveable{mutableStateOf(false)}
    var cutaway by rememberSaveable{mutableStateOf(true)}
    var roof by rememberSaveable{mutableFloatStateOf(1f)}
    var explode by rememberSaveable{mutableFloatStateOf(0f)}
    var sunEnabled by rememberSaveable{mutableStateOf(false)}
    var sunTime by rememberSaveable{mutableFloatStateOf(720f)}
    var night by rememberSaveable{mutableFloatStateOf(0f)}
    var electrical by rememberSaveable{mutableStateOf(false)}
    var plumbing by rememberSaveable{mutableStateOf(false)}
    var heat by rememberSaveable{mutableStateOf(HeatLayer.NONE)}
    var focus by rememberSaveable{mutableStateOf(false)}
    var walking by rememberSaveable{mutableStateOf(false)}
    var walkPoint by rememberSaveable(saver=Saver<MutableState<PlanPoint?>,List<Float>>(
        save={it.value?.let{point->listOf(point.x,point.z)}?:emptyList()},
        restore={mutableStateOf(if(it.size==2)PlanPoint(it[0],it[1])else null)}
    )){mutableStateOf<PlanPoint?>(null)}
    var yaw by rememberSaveable{mutableFloatStateOf(0f)}
    var pitch by rememberSaveable{mutableFloatStateOf(0f)}
    var walkMessage by remember{mutableStateOf<String?>(null)}
    var stairEye by remember{mutableStateOf<Float?>(null)}
    var travelling by remember{mutableStateOf(false)}
    var joystick by remember{mutableStateOf(Offset.Zero)}
    var travelJob by remember{mutableStateOf<Job?>(null)}
    BackHandler(travelling){travelJob?.cancel()}
    val reduced=LocalMotion.current.reduced
    val spec=if(reduced)snap<Float>()else spring(stiffness=70f,dampingRatio=0.88f)
    val animatedRoof by animateFloatAsState(roof,spec,label="Roof removal")
    val animatedExplode by animateFloatAsState(explode,spec,label="Exploded floors")
    val animatedNight by animateFloatAsState(night,spec,label="Day and night")
    val scope=rememberCoroutineScope()
    val haptic=rememberHaptic()
    val context=LocalContext.current
    val supported=remember(context){(context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).deviceConfigurationInfo.reqGlEsVersion>=0x30000}
    val w=state.workspace
    val snapshot=w?.snapshots?.firstOrNull{it.id==snapshotId}
    val plan=snapshot?.state?.plan?:w?.plan
    val solar=if(sunEnabled)plan?.solarStudy?.position(sunTime)else null
    val tasks=snapshot?.state?.tasks?:w?.tasks.orEmpty()
    val budgets=snapshot?.state?.budget?:w?.budget.orEmpty()
    val currentJoystick by rememberUpdatedState(joystick)
    val currentYaw by rememberUpdatedState(yaw)
    val currentWalkPoint by rememberUpdatedState(walkPoint)
    val lifecycleOwner=LocalLifecycleOwner.current
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE){joystick=Offset.Zero;travelJob?.cancel()}
    LaunchedEffect(walking,travelling,joystick!=Offset.Zero,plan,floor,lifecycleOwner) {
        if(!walking || travelling || joystick==Offset.Zero || plan==null)return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var previous=withFrameNanos{it};var blocked=false
            while(isActive) {
                val time=withFrameNanos{it};val delta=((time-previous)/1_000_000_000f).coerceIn(0f,.05f);previous=time
                val start=currentWalkPoint?:continue
                val input=currentJoystick
                val radians=currentYaw*PI.toFloat()/180
                val dx=(sin(radians)*-input.y+cos(radians)*input.x)*1.2f*delta
                val dz=(-cos(radians)*-input.y+sin(radians)*input.x)*1.2f*delta
                val end=PlanNavigation.move(plan,floor,start,dx,dz)
                if(end==start){if(!blocked)haptic();blocked=true;walkMessage="Wall or furniture ahead. Move toward a clear doorway."}
                else {walkPoint=end;blocked=false;walkMessage=null}
            }
        }
    }
    LaunchedEffect(plan,retry,supported){
        if(plan!=null && supported){delay(12_000);if(!firstFrame)stalled=true}
    }
    LaunchedEffect(plan?.floorCount){plan?.let{floor=floor.coerceIn(0,it.floorCount-1)}}
    var previousFloor by rememberSaveable{mutableIntStateOf(floor)}
    var previousSnapshot by rememberSaveable{mutableStateOf(snapshotId)}
    LaunchedEffect(floor,snapshotId){
        if(previousFloor!=floor || previousSnapshot!=snapshotId){
            walking=false;walkPoint=null;joystick=Offset.Zero;selectedId=null;focus=false
            previousFloor=floor;previousSnapshot=snapshotId
        }
    }
    LaunchedEffect(walking){if(!walking)joystick=Offset.Zero}
    LaunchedEffect(plan,walking,travelling){
        val p=plan;val point=walkPoint
        if(p!=null && walking && !travelling && (point==null || !PlanNavigation.canMove(p,floor,point,point))){
            val room=p.rooms.firstOrNull{it.id==selectedId && it.floor==floor}?:p.rooms.firstOrNull{it.floor==floor}
            val safe=room?.let{PlanNavigation.spawn(p,it.id)}
            walkPoint=safe
            if(safe==null)walking=false
            walkMessage="The saved plan changed. Your walking position has been reset."
        }
    }
    fun step(direction:Float){
        val p=plan?:return;val start=walkPoint?:return
        val radians=(yaw+direction)*PI.toFloat()/180
        val end=PlanPoint(start.x+sin(radians)*0.28f,start.z-cos(radians)*0.28f)
        val moved=PlanNavigation.move(p,floor,start,end.x-start.x,end.z-start.z)
        if(moved!=start){walkPoint=moved;walkMessage=null}
        else{haptic();walkMessage="Wall or furniture ahead. Move toward a clear doorway."}
    }
    Scaffold(topBar={
        TopAppBar(title={Column{Text("Spatial studio");Text(snapshot?.title?:w?.project?.name.orEmpty(),style=MaterialTheme.typography.bodySmall)}},
            navigationIcon={IconButton(onClick={if(travelling)travelJob?.cancel() else onBack()}){DwelloraIcon(Glyph.BACK,description="Go back")}},
            actions={TextButton(onClick={controls=true},enabled=plan!=null && !travelling){Text("Scene")}
                if(!state.demo)TextButton(onClick=onDesign,enabled=!travelling){Text("2D")}})
    }){padding->
        when{
            state.loading->Box(Modifier.padding(padding)){LoadingPanel("Preparing your saved geometry…")}
            state.error!=null || plan==null->Box(Modifier.padding(padding)){StatePanel("Studio unavailable",state.error?:"No geometry available.","Retry",viewModel::retry)}
            !supported->Box(Modifier.padding(padding)){StatePanel("3D isn’t supported here","This device needs OpenGL ES 3.0. Your 2D plans remain available.","Back",onBack)}
            stalled->Box(Modifier.padding(padding)){StatePanel("The renderer hasn’t responded","Retry the live studio.","Retry 3D",{retry++})}
            else->{
                val currentFloor=floor.coerceIn(0,plan.floorCount-1)
                val room=plan.rooms.firstOrNull{it.id==selectedId && it.floor==currentFloor}
                val progress=remember(tasks){tasks.groupBy{it.roomId}.mapValues{ConstructionRules.progress(it.value)}}
                val budget=remember(budgets){budgets.groupBy{it.roomId}.mapValues{(_,lines)->
                    val estimate=lines.sumOf{it.estimatedPaise};val spent=lines.sumOf{it.spentPaise}
                    if(estimate==0L)if(spent>0)2f else 0f else spent.toFloat()/estimate}}
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)){
                    val wide=maxWidth>800.dp && maxWidth>maxHeight
                    val insets=if(walking)PaddingValues() else if(wide)PaddingValues(top=70.dp,end=310.dp)else PaddingValues(top=85.dp,bottom=220.dp)
                    key(retry){
                        PlanScene(plan,currentFloor,selectedId,reset,{id->haptic();selectedId=id},
                            {scope.launch{firstFrame=true}},viewportPadding=insets,
                            settings=SceneSettings(travelling || walking || allFloors,if(walking)false else cutaway,
                                if(walking)1f else animatedRoof.coerceIn(0f,1f),if(walking)0f else animatedExplode.coerceIn(0f,1f),(solar?.night?:animatedNight).coerceIn(0f,1f),
                                electrical,plumbing,heat,solar),progress=progress,budget=budget,focusRoom=focus,
                            walkPosition=if(walking)walkPoint else null,walkYaw=yaw,walkPitch=pitch,walkEyeHeight=stairEye,
                            onLook={dx,dy->yaw-=dx*0.2f;pitch=(pitch+dy*0.15f).coerceIn(-50f,50f)})
                    }
                    Column(Modifier.align(Alignment.TopStart).padding(12.dp)){
                        Surface(shape=RoundedCornerShape(30.dp),color=MaterialTheme.colorScheme.surface.copy(alpha=0.96f)){
                            Text(if(snapshot==null)"LIVE 3D · SAVED DESIGN" else "TIME MACHINE · RECORDED STATE",
                                Modifier.padding(12.dp),style=MaterialTheme.typography.labelMedium)
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            repeat(plan.floorCount){f->FilterChip(currentFloor==f,{floor=f;reset++},enabled=!travelling,
                                label={Text(if(f==0)"Ground" else "Floor $f")})}
                        }
                    }
                    if(!firstFrame)Surface(Modifier.align(Alignment.Center),shape=RoundedCornerShape(20.dp)){LoadingPanel("Starting live rendering…")}
                    Column(Modifier.align(if(wide)Alignment.BottomEnd else Alignment.BottomCenter)
                        .then(if(wide)Modifier.width(310.dp)else Modifier.fillMaxWidth()).padding(12.dp),
                        verticalArrangement=Arrangement.spacedBy(8.dp)){
                        if(walking){
                            Surface(shape=RoundedCornerShape(22.dp)){
                                Column(Modifier.padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally){
                                    Text(walkMessage?:"Drag the scene to look · movement stick to walk",style=MaterialTheme.typography.bodySmall)
                                    if(travelling)Text("Moving between floors…") else WalkJoystick(joystick,{joystick=it})
                                    val point=walkPoint
                                    plan.staircases.forEach{s->
                                        val lower=plan.rooms.firstOrNull{it.id==s.lowerRoomId}!!
                                        val up=floor==lower.floor
                                        val landing=s.landing(!up)
                                        if(!travelling && (floor==lower.floor || floor==lower.floor+1) && point!=null && point.distance(landing)<.85f && PlanNavigation.canMove(plan,floor,point,landing)){
                                            Button(onClick={travelJob=scope.launch{
                                                travelling=true;joystick=Offset.Zero;val startFloor=floor
                                                val targetFloor=if(up)floor+1 else floor-1
                                                val start=point;val end=s.landing(up)
                                                yaw=if(up)180f-s.rotation else -s.rotation.toFloat();pitch=0f
                                                var completed=false
                                                try{
                                                    Animatable(0f).animateTo(1f,if(reduced)snap()else tween(3000)){
                                                        val t=value
                                                        val rise=((t-.1f)/.8f).coerceIn(0f,1f)
                                                        val entrance=s.world(0f,(if(up)-1 else 1)*s.run/2)
                                                        val exit=s.world(0f,(if(up)1 else -1)*s.run/2)
                                                        fun mix(a:PlanPoint,b:PlanPoint,f:Float)=PlanPoint(a.x+(b.x-a.x)*f,a.z+(b.z-a.z)*f)
                                                        walkPoint=when{t<.1f->mix(start,entrance,t/.1f);t>.9f->mix(exit,end,(t-.9f)/.1f);else->mix(entrance,exit,rise)}
                                                        stairEye=(startFloor+(if(up)rise else -rise))*3f+1.6f
                                                    }
                                                    completed=true;previousFloor=targetFloor;floor=targetFloor;selectedId=if(up)s.upperRoomId else s.lowerRoomId
                                                }finally{if(!completed)walkPoint=start;travelling=false;stairEye=null}
                                            }}){Text(if(up)"Climb to floor ${floor+1}"else"Descend to floor ${floor-1}")}
                                        }
                                    }
                                    Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                        OutlinedButton(enabled=!travelling,onClick={step(-90f)}){Text("Left")}
                                        Button(enabled=!travelling,onClick={step(0f)}){Text("Forward")}
                                        OutlinedButton(enabled=!travelling,onClick={step(90f)}){Text("Right")}
                                    }
                                    Row{
                                        TextButton(enabled=!travelling,onClick={step(180f)}){Text("Backwards")}
                                        TextButton(onClick={yaw-=30f}){Text("Turn left")}
                                        TextButton(onClick={yaw+=30f}){Text("Turn right")}
                                    }
                                    TextButton(enabled=!travelling,onClick={walking=false;reset++}){Text("Exit walkthrough")}
                                }
                            }
                        }else{
                            Surface(shape=RoundedCornerShape(22.dp),shadowElevation=3.dp){
                                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        Text(room?.name?:"A new perspective",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                                        IconButton(onClick={focus=false;reset++}){DwelloraIcon(Glyph.RESET,description="Reset camera")}
                                    }
                                    Text(if(room==null)"Drag to orbit · pinch to zoom · tap to select" else
                                        "${room.width.toDouble().areaText()} × ${room.depth.toDouble().areaText()} m · ${areaLabel(room.area.toDouble())}",
                                        style=MaterialTheme.typography.bodySmall)
                                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                        plan.rooms.filter{it.floor==currentFloor}.forEach{r->
                                            FilterChip(selectedId==r.id,{selectedId=r.id;haptic()},label={Text(r.name)})}
                                    }
                                    Row(Modifier.horizontalScroll(rememberScrollState())){
                                        TextButton(onClick={focus=!focus;reset++},enabled=room!=null){Text(if(focus)"Whole house" else "Focus room")}
                                        TextButton(onClick={room?.let{
                                            val start=PlanNavigation.spawn(plan,it.id)
                                            if(start!=null){walkPoint=start;walking=true;pitch=0f;yaw=0f;walkMessage=null}
                                            else walkMessage="There is no clear walking space in this room. Move furniture in the designer."
                                        }},enabled=room!=null){Text("Walk inside")}
                                        if(!state.demo)TextButton(onClick={timeline=true}){Text("Time Machine")}
                                    }
                                    if(walkMessage!=null)Text(walkMessage!!,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if(controls && plan!=null)DwelloraSheet({controls=false}){
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Shape the atmosphere",style=MaterialTheme.typography.headlineMedium)
            SceneToggle("Show all floors",allFloors){allFloors=it}
            SceneToggle("Low wall cutaway",cutaway){cutaway=it}
            Text("Roof removal · ${(roof*100).roundToInt()}%");Slider(roof,{roof=it},valueRange=0f..1f)
            Text("Exploded floors · ${(explode*100).roundToInt()}%");Slider(explode,{explode=it},valueRange=0f..1f,enabled=allFloors)
            Text("Day → night");Slider(night,{night=it},valueRange=0f..1f,enabled=solar==null)
            if(plan.solarStudy!=null){
                SceneToggle("Use saved site sun position",sunEnabled){sunEnabled=it}
                Text("Local time · ${sunTime.toInt()/60}:${(sunTime.toInt()%60).toString().padStart(2,'0')}")
                Slider(sunTime,{sunTime=it},valueRange=0f..1439f,enabled=sunEnabled)
                solar?.let{Text("Sun elevation ${it.elevation.roundToInt()}° · azimuth ${it.azimuth.roundToInt()}°")}
            }
            if(snapshot==null)SolarStudyControls(plan.solarStudy,state.saving,state.notice,viewModel::solar)
            SceneToggle("Electrical X-Ray · gold",electrical){electrical=it}
            SceneToggle("Plumbing X-Ray · blue",plumbing){plumbing=it}
            Text("Service lines come from your Wire and Pipe tools. They are design annotations, not engineering routes.",style=MaterialTheme.typography.bodySmall)
            Row(Modifier.horizontalScroll(rememberScrollState())){HeatLayer.entries.forEach{h->FilterChip(heat==h,{heat=h},label={Text(h.label)})}}
            Text("Progress uses completed tasks weighted by their recorded effort. Budget compares recorded spending to your estimates; grey rooms have no records.",style=MaterialTheme.typography.bodySmall)
            if(!state.demo)PrimaryButton("Place in augmented reality",{controls=false;onAR()},Modifier.fillMaxWidth())
        }
    }
    if(timeline && w!=null)DwelloraSheet({timeline=false}){
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Construction Time Machine",style=MaterialTheme.typography.headlineMedium)
            Text("Recorded design, checklist and budget states. Save snapshots from the Build workspace.",style=MaterialTheme.typography.bodyMedium)
            TextButton(onClick={snapshotId=null;timeline=false;reset++}){Text("Current design")}
            if(w.snapshots.isEmpty())Text("No snapshots yet. Record your first site milestone in Build.")
            w.snapshots.sortedBy{it.recordedAt}.forEach{s->
                OutlinedButton(onClick={snapshotId=s.id;selectedId=null;timeline=false;reset++},modifier=Modifier.fillMaxWidth()){
                    Column{Text(s.title);Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(s.recordedAt)),style=MaterialTheme.typography.bodySmall)}
                }
            }
        }
    }
}
@Composable
private fun SceneToggle(title:String,value:Boolean,onChange:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(title,Modifier.weight(1f));Switch(value,onChange)}
}
