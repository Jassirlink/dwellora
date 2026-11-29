package com.dwellora.app.feature.design.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwellora.app.feature.design.domain.*
import java.util.UUID

@Composable
fun StairEditor(plan:PlanDocument,floor:Int,vm:DesignViewModel){
    val state by vm.state.collectAsStateWithLifecycle()
    val lowerRooms=plan.rooms.filter{it.floor==floor};val upperRooms=plan.rooms.filter{it.floor==floor+1}
    var lower by remember{mutableStateOf(lowerRooms.firstOrNull()?.id.orEmpty())}
    var upper by remember{mutableStateOf(upperRooms.firstOrNull()?.id.orEmpty())}
    val room=lowerRooms.firstOrNull{it.id==lower}
    var editId by remember{mutableStateOf<String?>(null)}
    var x by remember{mutableStateOf(room?.x?.toString()?:"0")}
    var z by remember{mutableStateOf(room?.z?.toString()?:"0")}
    var width by remember{mutableStateOf("1")};var run by remember{mutableStateOf("3.8")}
    var rotation by remember{mutableIntStateOf(0)}
    Text("Connect your floors",style=MaterialTheme.typography.headlineMedium)
    Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text("Stairs create a real upper-floor opening and a guided walking path. Leave room for the run and both landings. Dimensions are a design aid; have structural and stair regulations checked before building.")
        plan.staircases.filter{s->lowerRooms.any{it.id==s.lowerRoomId}}.forEach{s->Row{
            TextButton(onClick={editId=s.id;lower=s.lowerRoomId;upper=s.upperRoomId;x=s.x.toString();z=s.z.toString();width=s.width.toString();run=s.run.toString();rotation=s.rotation}){Text("Edit stair · ${plan.rooms.firstOrNull{it.id==s.lowerRoomId}?.name}")}
            TextButton(onClick={vm.change{it.copy(staircases=it.staircases.filterNot{stair->stair.id==s.id})};editId=null}){Text("Remove")}
        }}
        if(lowerRooms.isEmpty() || upperRooms.isEmpty())Text("Add overlapping rooms on this floor and the next floor first.")
        else{
            Text("Lower room");Row(Modifier.horizontalScroll(rememberScrollState())){lowerRooms.forEach{r->FilterChip(lower==r.id,{lower=r.id;x=r.x.toString();z=r.z.toString()},label={Text(r.name)})}}
            Text("Upper room");Row(Modifier.horizontalScroll(rememberScrollState())){upperRooms.forEach{r->FilterChip(upper==r.id,{upper=r.id},label={Text(r.name)})}}
            DimensionField("Centre X · m",x,{x=it},signed=true);DimensionField("Centre Z · m",z,{z=it},signed=true)
            DimensionField("Width · m",width,{width=it});DimensionField("Run · m",run,{run=it})
            TextButton(onClick={rotation=(rotation+90)%360}){Text("Rotation $rotation° · rotate")}
            Button(onClick={val a=x.toFloatOrNull();val b=z.toFloatOrNull();val w=width.toFloatOrNull();val d=run.toFloatOrNull()
                if(a!=null && b!=null && w!=null && d!=null)vm.change{it.copy(staircases=it.staircases.filterNot{s->s.id==editId}+PlanStair(editId?:UUID.randomUUID().toString(),lower,upper,a,b,w,d,rotation))}
            },enabled=listOf(x,z,width,run).all{it.toFloatOrNull()?.isFinite()==true}){Text(if(editId==null)"Add connecting stair"else"Save stair changes")}
        }
        state.error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
    }
}
