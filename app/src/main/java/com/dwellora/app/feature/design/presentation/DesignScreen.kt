package com.dwellora.app.feature.design.presentation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.domain.RoomType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesignScreen(viewModel:DesignViewModel,onBack:()->Unit,on3D:()->Unit,onAssist:()->Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var zoom by rememberSaveable{mutableFloatStateOf(1f)}
    var inspector by remember{mutableStateOf(false)}
    var newRoom by remember{mutableStateOf<PlanRoom?>(null)}
    var services by remember{mutableStateOf(false)}
    var furniture by remember{mutableStateOf(false)}
    var blueprint by remember{mutableStateOf(false)}
    var stairs by remember{mutableStateOf(false)}
    var floorMenu by remember{mutableStateOf(false)}
    var leave by remember{mutableStateOf(false)}
    var clear by remember{mutableStateOf(false)}
    var reload by remember{mutableStateOf(false)}
    var scaleDistance by rememberSaveable{mutableStateOf("1")}
    var pdfPage by rememberSaveable{mutableStateOf("1")}
    var darkness by rememberSaveable{mutableFloatStateOf(125f)}
    var gap by rememberSaveable{mutableFloatStateOf(.8f)}
    fun back(){if(state.dirty || state.polygonDraft.isNotEmpty())leave=true else viewModel.leave(onBack)}
    BackHandler{back()}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->uri?.let{viewModel.importBlueprint(it,(pdfPage.toIntOrNull()?:1)-1)}}
    val plan=state.plan
    Scaffold(topBar={
        TopAppBar(title={Column{Text("2D designer");Text(when{state.draftSaving->"Keeping your draft…";state.dirty->"Draft on this device · Save to use in 3D";state.recovered->"Recovered edit history";else->state.name},style=MaterialTheme.typography.bodySmall)}},
            navigationIcon={IconButton(onClick={back()}){DwelloraIcon(Glyph.BACK,description="Go back")}},
            actions={
                TextButton(onClick=viewModel::undo,enabled=(state.canUndo || state.polygonDraft.isNotEmpty()) && !state.busy){Text("Undo")}
                TextButton(onClick=viewModel::redo,enabled=state.canRedo && !state.busy){Text("Redo")}
                TextButton(onClick={viewModel.save()},enabled=plan!=null && !state.busy){Text(if(state.busy)"Saving…" else "Save")}
            })
    }){padding->
        when {
            state.loading -> Box(Modifier.padding(padding)){LoadingPanel("Opening your design…")}
            plan==null -> Column(Modifier.padding(padding)){
                StatePanel("Design unavailable",state.error?:"Please retry.","Retry",{viewModel.load()})
                TextButton(onClick={reload=true}){Text("Discard draft & open saved design")}
            }
            else -> Column(Modifier.fillMaxSize().padding(padding)) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    DesignTool.entries.filter{it!=DesignTool.CALIBRATE}.forEach { tool ->
                        FilterChip(state.tool==tool,{viewModel.tool(tool)},label={Text(tool.label)},enabled=!state.busy)
                    }
                }
                Text(when(state.tool){
                    DesignTool.SELECT->"Drag a room, wall or furniture. Pinch with two fingers to zoom and pan."
                    DesignTool.POLYGON->"Tap each corner, then tap the first point or Finish shape. Snaps to 0.1 m."
                    DesignTool.DOOR,DesignTool.WINDOW->"Tap a wall to place an opening."
                    DesignTool.CALIBRATE->"Drag between two blueprint points that are $scaleDistance m apart."
                    else->"Drag on the canvas to draw. Snaps to 0.1 m."
                },Modifier.padding(horizontal=16.dp,vertical=6.dp),style=MaterialTheme.typography.bodySmall)
                Box(Modifier.weight(1f)) {
                    PlanCanvas(plan,state.floor,state.tool,state.selectedRoom,state.selectedWall,state.selectedFurniture,
                        zoom,{zoom=it},viewModel::tap,viewModel::drag,polygonDraft=state.polygonDraft)
                    Column(Modifier.align(Alignment.TopStart).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Surface(shape=RoundedCornerShape(16.dp),shadowElevation=4.dp) {
                            TextButton(onClick={floorMenu=true}){Text(if(state.floor==0)"Ground floor ▾" else "Floor ${state.floor} ▾")}
                        }
                        Surface(shape=RoundedCornerShape(16.dp),shadowElevation=4.dp) {
                            Column{
                                IconButton(onClick={zoom=(zoom*1.25f).coerceAtMost(5f)}){DwelloraIcon(Glyph.ADD,description="Zoom in")}
                                IconButton(onClick={zoom=(zoom/1.25f).coerceAtLeast(0.6f)}){DwelloraIcon(Glyph.MINUS,description="Zoom out")}
                            }
                        }
                    }
                    Surface(Modifier.align(Alignment.BottomCenter).padding(12.dp),shape=RoundedCornerShape(18.dp),shadowElevation=5.dp) {
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(6.dp),verticalAlignment=Alignment.CenterVertically) {
                            if(state.polygonDraft.isNotEmpty()){
                                TextButton(onClick=viewModel::finishPolygon,enabled=state.polygonDraft.size>=3){Text("Finish shape")}
                                TextButton(onClick=viewModel::cancelPolygon){Text("Cancel shape")}
                            }
                            TextButton(onClick={newRoom=null;inspector=true},enabled=state.selectedRoom!=null || state.selectedWall!=null){Text("Details")}
                            TextButton(onClick={furniture=true},enabled=state.selectedRoom!=null){Text("Furnish")}
                            IconButton(onClick=viewModel::rotateFurniture,enabled=state.selectedFurniture!=null){DwelloraIcon(Glyph.RESET,description="Rotate furniture")}
                            IconButton(onClick=viewModel::removeSelected,enabled=state.selectedRoom!=null || state.selectedWall!=null){DwelloraIcon(Glyph.DELETE,description="Remove selection")}
                        }
                    }
                }
                state.error?.let { error->
                    Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(error,Modifier.weight(1f),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                        TextButton(onClick=viewModel::clearError){Text("Dismiss")}
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=12.dp),
                    horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick={blueprint=true}){Text("Blueprint")}
                    TextButton(onClick={newRoom=null;viewModel.clearSelection();inspector=true}){Text("Rooms")}
                    TextButton(onClick={services=true}){Text("Services")}
                    TextButton(onClick={stairs=true}){Text("Stairs")}
                    TextButton(onClick={if(state.dirty)viewModel.save(onAssist)else onAssist()},enabled=!state.busy){Text("Assistant")}
                    TextButton(onClick={reload=true}){Text("Reload")}
                    Button(onClick={if(state.dirty)viewModel.save(on3D)else on3D()},enabled=!state.busy,
                        shape=RoundedCornerShape(14.dp)){Text("View 3D")}
                }
            }
        }
    }
    if(inspector && plan!=null) DwelloraSheet({inspector=false;newRoom=null}) {
        val selected=newRoom?:plan.rooms.firstOrNull{it.id==state.selectedRoom}
        val opening=plan.openings.firstOrNull{it.id==state.selectedOpening}
        val partition=plan.extraWalls.firstOrNull{it.id==state.selectedWall}
        if(opening!=null)OpeningInspector(opening,plan.walls().first{it.id==opening.wallId},viewModel){inspector=false}
        else if(partition!=null)PartitionInspector(partition,viewModel){inspector=false}
        else if(selected!=null) RoomInspector(selected,plan,viewModel,onDone={inspector=false;newRoom=null})
        else {
            Text("Rooms on this floor",style=MaterialTheme.typography.headlineMedium)
            Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())) {
                plan.rooms.filter{it.floor==state.floor}.forEach { room ->
                    TextButton(onClick={viewModel.selectRoom(room.id)}){Text("${room.name} · ${room.area.toDouble().areaText()} m²")}
                }
                if(plan.rooms.none{it.floor==state.floor})Text("Choose Room, then drag to draw your first space.")
            }
            TextButton(onClick={newRoom=PlanRoom(java.util.UUID.randomUUID().toString(),"New room",RoomType.LIVING,state.floor,0f,0f,3f,3f)}){Text("Add room by dimensions")}
            Text("Shared walls resize the room on the selected side. Edits that overlap another room are rejected.",style=MaterialTheme.typography.bodySmall)
        }
        state.error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
    }
    if(services && plan!=null)DwelloraSheet({services=false}){
        Text("Service annotations",style=MaterialTheme.typography.headlineMedium)
        Text("Use Wire or Pipe, then drag between endpoints. Routes are shown at schematic heights in X-Ray mode.")
        Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState())){
            val runs=plan.services.filter{it.floor==state.floor}
            if(runs.isEmpty())Text("No routes on this floor yet.")
            runs.forEach{run->
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("${run.kind.name.lowercase()} · ${run.a.distance(run.b).toDouble().areaText()} m",Modifier.weight(1f))
                    TextButton(onClick={viewModel.change{it.copy(services=it.services.filterNot{r->r.id==run.id})}}){Text("Delete")}
                }
            }
        }
    }
    if(furniture && plan!=null)DwelloraSheet({furniture=false}) {
        Text("A little more lived in",style=MaterialTheme.typography.headlineMedium)
        Text("Furniture is placed in the selected room. Drag it to reposition; use rotate for quarter turns.")
        Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){
            FurnitureKind.entries.forEach { kind ->
                TextButton(onClick={viewModel.addFurniture(kind)}){Text("${kind.label} · ${kind.width} × ${kind.depth} m")}
            }
        }
        state.error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        TextButton(onClick={furniture=false}){Text("Done")}
    }
    if(blueprint && plan!=null)DwelloraSheet({blueprint=false}) {
        Text("From blueprint to space",style=MaterialTheme.typography.headlineMedium)
        Column(Modifier.heightIn(max=430.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Text("Each floor has its own blueprint. Import an image or a selected PDF page, calibrate a known distance, then trace rooms and openings.")
            DimensionField("PDF page number · ignored for images",pdfPage,{pdfPage=it})
            PrimaryButton("Import blueprint",{picker.launch(arrayOf("image/*","application/pdf"));blueprint=false},Modifier.fillMaxWidth(),busy=state.busy)
            plan.blueprintFor(state.floor)?.let { image ->
                var opacity by remember(image.fileName,image.opacity){mutableFloatStateOf(image.opacity)}
                var imageX by remember(image.fileName,image.center){mutableStateOf(image.center.x.toString())}
                var imageZ by remember(image.fileName,image.center){mutableStateOf(image.center.z.toString())}
                var angle by remember(image.fileName,image.rotationDegrees){mutableStateOf(image.rotationDegrees.toString())}
                Text("Blueprint opacity")
                Slider(opacity,{opacity=it},onValueChangeFinished={viewModel.change{it.withBlueprint(state.floor,image.copy(opacity=opacity))}})
                Text("Overlay alignment",style=MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Box(Modifier.weight(1f)){DimensionField("Centre X · m",imageX,{imageX=it})}
                    Box(Modifier.weight(1f)){DimensionField("Centre Z · m",imageZ,{imageZ=it})}
                }
                DimensionField("Clockwise rotation · degrees",angle,{angle=it})
                TextButton(onClick={
                    val x=imageX.toFloatOrNull();val z=imageZ.toFloatOrNull();val rotation=angle.toFloatOrNull()
                    if(x!=null && z!=null && rotation!=null)viewModel.change{it.withBlueprint(state.floor,image.copy(center=PlanPoint(x,z),rotationDegrees=rotation))}
                }){Text("Apply alignment")}
                DimensionField("Known distance · m",scaleDistance,{scaleDistance=it})
                PrimaryButton("Calibrate on canvas",{
                    scaleDistance.toFloatOrNull()?.takeIf{it>0}?.let{viewModel.calibrate(it);blueprint=false}
                },Modifier.fillMaxWidth(),enabled=scaleDistance.toFloatOrNull()?.let{it.isFinite() && it>0}==true)
                TextButton(onClick={clear=true;blueprint=false}){Text("Clear this floor for tracing")}
                TextButton(onClick={viewModel.change{it.withBlueprint(state.floor,null)}}){Text("Remove blueprint overlay")}
                HorizontalDivider()
                Text("Find enclosed rectangular spaces",style=MaterialTheme.typography.titleMedium)
                Text("Calibrate first. This offline boundary detector proposes spaces for review; text labels, doors and irregular rooms need manual correction.",style=MaterialTheme.typography.bodySmall)
                Text("Darkness threshold · ${darkness.toInt()}");Slider(darkness,{darkness=it},valueRange=20f..230f)
                Text("Bridge gaps up to ${gap.toDouble().areaText()} m");Slider(gap,{gap=it},valueRange=0f..2f)
                PrimaryButton("Analyse this floor",{blueprint=false;viewModel.detectBlueprint(darkness.toInt(),gap)},Modifier.fillMaxWidth(),busy=state.busy)
            }
            Text("Images are analysed on this device. No image upload, OCR or paid service is used.",style=MaterialTheme.typography.bodySmall)
        }
    }
    state.detection?.let{result->if(plan!=null)DwelloraSheet(viewModel::dismissDetection){BlueprintDetectionReview(plan,result,viewModel::acceptDetection)}}
    if(stairs && plan!=null)DwelloraSheet({stairs=false}){StairEditor(plan,state.floor,viewModel)}
    if(floorMenu && plan!=null)DwelloraSheet({floorMenu=false}) {
        Text("Your floors",style=MaterialTheme.typography.headlineMedium)
        repeat(plan.floorCount){f->TextButton(onClick={viewModel.floor(f);floorMenu=false}){Text(if(f==0)"Ground floor" else "Floor $f")}}
        TextButton(onClick={viewModel.addFloor();floorMenu=false},enabled=plan.floorCount<6){Text("Add an empty floor")}
        TextButton(onClick={viewModel.removeEmptyTopFloor();floorMenu=false},enabled=plan.floorCount>1){Text("Remove empty top floor")}
    }
    if(leave)AlertDialog(onDismissRequest={leave=false},title={Text("Leave the editor?")},
        text={Text("Completed edits and undo history stay in a draft on this device. Save the design to use these changes in 3D, Build and backups. Unfinished polygon corners are discarded.")},
        confirmButton={TextButton(onClick={leave=false;viewModel.leave(onBack)}){Text("Keep draft & leave")}},dismissButton={TextButton(onClick={leave=false}){Text("Keep editing")}})
    if(clear)AlertDialog(onDismissRequest={clear=false},title={Text("Clear this floor?")},
        text={Text("Rooms, furnishings, openings and service runs on this floor will be removed. You can undo before leaving the editor. Construction records remain in Build.")},
        confirmButton={TextButton(onClick={viewModel.clearFloor();clear=false}){Text("Clear floor")}},
        dismissButton={TextButton(onClick={clear=false}){Text("Keep floor")}})
    if(reload)AlertDialog(onDismissRequest={reload=false},title={Text("Reload saved design?")},
        text={Text("This discards the current draft and loads the most recently saved version.")},
        confirmButton={TextButton(onClick={viewModel.load(true);reload=false}){Text("Reload")}},
        dismissButton={TextButton(onClick={reload=false}){Text("Keep editing")}})
}

@Composable
private fun RoomInspector(room:PlanRoom,plan:PlanDocument,vm:DesignViewModel,onDone:()->Unit) {
    var name by remember(room.id){mutableStateOf(room.name)}
    var width by remember(room.id){mutableStateOf(room.width.toString())}
    var depth by remember(room.id){mutableStateOf(room.depth.toString())}
    var x by remember(room.id){mutableStateOf(room.x.toString())}
    var z by remember(room.id){mutableStateOf(room.z.toString())}
    var type by remember(room.id){mutableStateOf(room.type)}
    var finish by remember(room.id){mutableStateOf(room.finish)}
    var roof by remember(room.id){mutableStateOf(room.roofStyle)}
    Text("Refine your room",style=MaterialTheme.typography.headlineMedium)
    Column(Modifier.heightIn(max=430.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(name,{name=it.take(60)},label={Text("Room name")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            DimensionField("Width · m",width,{width=it},Modifier.weight(1f))
            DimensionField("Depth · m",depth,{depth=it},Modifier.weight(1f))
        }
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            DimensionField("Centre X · m",x,{x=it},Modifier.weight(1f))
            DimensionField("Centre Z · m",z,{z=it},Modifier.weight(1f))
        }
        Text("Room type",style=MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            RoomType.entries.forEach{value->FilterChip(type==value,{type=value},label={Text(value.label)})}
        }
        Text("Floor material",style=MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            FloorFinish.entries.forEach{value->FilterChip(finish==value,{finish=value},label={Text(value.label)})}
        }
        Text("Roof form",style=MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            RoofStyle.entries.forEach{value->FilterChip(roof==value,{roof=value},label={Text(value.label)},
                enabled=when(value){RoofStyle.FLAT->true;RoofStyle.GABLE->room.outline.isEmpty();RoofStyle.HIP->PolygonGeometry.isConvex(room.vertices())})}
        }
        if(room.outline.isNotEmpty())PolygonCorners(room,vm)
        Text("Wall finish · whole design",style=MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            WallFinish.entries.forEach{value->FilterChip(plan.wallFinish==value,{vm.change{it.copy(wallFinish=value)}},label={Text(value.label)})}
        }
        val openings=plan.openings.filter{it.wallId.startsWith("${room.id}:")}
        openings.forEach{opening->
            TextButton(onClick={vm.change{it.copy(openings=it.openings.filterNot{o->o.id==opening.id})}}){
                Text("Remove ${opening.kind.name.lowercase()} · ${opening.width} m")}
        }
    }
    Spacer(Modifier.height(12.dp))
    PrimaryButton("Apply room details",{
        vm.change{p -> val dx=(x.toFloatOrNull()?:Float.NaN)-room.x;val dz=(z.toFloatOrNull()?:Float.NaN)-room.z
            val updated=room.copy(name=name.trim(),type=type,finish=finish,roofStyle=roof,width=width.toFloatOrNull()?:Float.NaN,
                depth=depth.toFloatOrNull()?:Float.NaN,x=room.x+dx,z=room.z+dz)
            p.copy(rooms=if(p.rooms.any{it.id==room.id})p.rooms.map{if(it.id==room.id)updated else it}else p.rooms+updated,
                furniture=p.furniture.map{if(it.roomId==room.id)it.copy(x=it.x+dx,z=it.z+dz)else it})}
        if(vm.state.value.error==null)onDone()
    },Modifier.fillMaxWidth())
}

@Composable
fun DimensionField(label:String,value:String,onChange:(String)->Unit,modifier:Modifier=Modifier,signed:Boolean=false) {
    OutlinedTextField(value,{onChange(it.take(32))},modifier.fillMaxWidth(),label={Text(label)},singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=if(signed)KeyboardType.Text else KeyboardType.Decimal),shape=RoundedCornerShape(14.dp))
}
