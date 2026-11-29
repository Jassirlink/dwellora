package com.dwellora.app.feature.design.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.designsystem.PrimaryButton
import com.dwellora.app.feature.design.domain.*

@Composable
fun OpeningInspector(opening:PlanOpening,wall:PlanWall,vm:DesignViewModel,onDone:()->Unit){
    var width by remember(opening.id){mutableStateOf(opening.width.toString())}
    var height by remember(opening.id){mutableStateOf(opening.height.toString())}
    var sill by remember(opening.id){mutableStateOf(opening.sill.toString())}
    var offset by remember(opening.id){mutableStateOf((opening.fraction*wall.length).toString())}
    var kind by remember(opening.id){mutableStateOf(opening.kind)}
    Text("Refine your opening",style=MaterialTheme.typography.headlineMedium)
    Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row{OpeningKind.entries.forEach{k->FilterChip(kind==k,{
            kind=k;height=if(k==OpeningKind.DOOR)"2.1"else"1.2";sill=if(k==OpeningKind.DOOR)"0"else"0.9"
        },label={Text(k.name.lowercase().replaceFirstChar{it.uppercase()})})}}
        DimensionField("Width · m",width,{width=it})
        DimensionField("Height · m",height,{height=it})
        DimensionField("Sill above floor · m",sill,{sill=it})
        DimensionField("Centre from wall start · m",offset,{offset=it})
        Text("Wall length: ${wall.length} m. Leave 0.04 m at each end. Shared-wall openings cut through both room boundaries.",style=MaterialTheme.typography.bodySmall)
    }
    PrimaryButton("Apply opening",{
        vm.change{p->p.copy(openings=p.openings.map{if(it.id==opening.id)it.copy(
            kind=kind,width=width.toFloatOrNull()?:Float.NaN,height=height.toFloatOrNull()?:Float.NaN,
            sill=sill.toFloatOrNull()?:Float.NaN,fraction=(offset.toFloatOrNull()?:Float.NaN)/wall.length)else it})}
        if(vm.state.value.error==null)onDone()
    },Modifier.fillMaxWidth())
    TextButton(onClick={vm.change{it.copy(openings=it.openings.filterNot{o->o.id==opening.id})};onDone()}){Text("Delete opening")}
}
@Composable
fun PartitionInspector(wall:PlanWall,vm:DesignViewModel,onDone:()->Unit){
    var ax by remember(wall.id){mutableStateOf(wall.a.x.toString())};var az by remember(wall.id){mutableStateOf(wall.a.z.toString())}
    var bx by remember(wall.id){mutableStateOf(wall.b.x.toString())};var bz by remember(wall.id){mutableStateOf(wall.b.z.toString())}
    var height by remember(wall.id){mutableStateOf(wall.height.toString())};var thickness by remember(wall.id){mutableStateOf(wall.thickness.toString())}
    Text("Refine your partition",style=MaterialTheme.typography.headlineMedium)
    Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){DimensionField("Start X · m",ax,{ax=it},Modifier.weight(1f));DimensionField("Start Z · m",az,{az=it},Modifier.weight(1f))}
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){DimensionField("End X · m",bx,{bx=it},Modifier.weight(1f));DimensionField("End Z · m",bz,{bz=it},Modifier.weight(1f))}
        DimensionField("Height · m",height,{height=it});DimensionField("Thickness · m",thickness,{thickness=it})
        Text("Angled partitions and their doors/windows use the same geometry in the plan, studio and AR.",style=MaterialTheme.typography.bodySmall)
    }
    PrimaryButton("Apply partition",{
        vm.change{p->p.copy(extraWalls=p.extraWalls.map{if(it.id==wall.id)it.copy(
            a=PlanPoint(ax.toFloatOrNull()?:Float.NaN,az.toFloatOrNull()?:Float.NaN),
            b=PlanPoint(bx.toFloatOrNull()?:Float.NaN,bz.toFloatOrNull()?:Float.NaN),
            height=height.toFloatOrNull()?:Float.NaN,thickness=thickness.toFloatOrNull()?:Float.NaN)else it})}
        if(vm.state.value.error==null)onDone()
    },Modifier.fillMaxWidth())
}
@Composable
fun PolygonCorners(room:PlanRoom,vm:DesignViewModel){
    var editing by remember(room.id){mutableStateOf(false)}
    var value by remember(room.id){mutableStateOf(room.vertices().joinToString("\n"){"${it.x}, ${it.z}"})}
    TextButton(onClick={editing=!editing}){Text(if(editing)"Hide corner coordinates"else"Edit polygon corners")}
    if(editing){
        OutlinedTextField(value,{value=it.take(3000)},label={Text("One X, Z corner per line · metres")},modifier=Modifier.fillMaxWidth(),minLines=4)
        PrimaryButton("Apply corner coordinates",{
            vm.change{p->
                val points=value.lineSequence().filter{it.isNotBlank()}.map{line->
                    val values=line.split(",");require(values.size==2){"Enter each corner as X, Z on a separate line."}
                    PlanPoint(values[0].trim().toFloatOrNull()?:Float.NaN,values[1].trim().toFloatOrNull()?:Float.NaN)
                }.toList()
                require(points.size==room.outline.size){"Keep ${room.outline.size} corners so existing openings stay attached."}
                val updated=PolygonGeometry.fromWorldPoints(room.id,room.name,room.type,room.floor,points).copy(finish=room.finish,roofStyle=room.roofStyle)
                require(updated.outline.size==room.outline.size){"Keep distinct corners; a corner cannot lie on the adjacent straight edge."}
                p.copy(rooms=p.rooms.map{if(it.id==room.id)updated else it})
            }
            if(vm.state.value.error==null)editing=false
        },Modifier.fillMaxWidth())
    }
}
