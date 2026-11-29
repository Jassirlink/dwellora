package com.dwellora.app.feature.design.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.feature.design.domain.*

@Composable
fun BlueprintDetectionReview(plan:PlanDocument,result:BlueprintDetection,onApply:(Set<String>,Boolean)->Unit) {
    var selected by remember(result){mutableStateOf(result.rooms.map{it.room.id}.toSet())}
    var replace by remember{mutableStateOf(false)}
    val proposed=remember(plan,result,selected,replace){plan.withDetectedRooms(result.image.floor,result.rooms.filter{it.room.id in selected}.map{it.room},replace)}
    val errors=remember(proposed){PlanRules.errors(proposed)}
    Text("Review detected spaces",style=MaterialTheme.typography.headlineMedium)
    Text("Boundary fit measures how rectangular each enclosed white region is. It is not an accuracy guarantee. Confirm scale, rooms and openings before saving.",style=MaterialTheme.typography.bodySmall)
    if(result.rooms.isEmpty())Text("No enclosed rectangular spaces were found. Adjust the darkness or gap setting, or trace rooms manually with Room and Polygon.")
    else {
        PlanPreview(proposed,result.image.floor,Modifier.fillMaxWidth().height(200.dp))
        Column(Modifier.heightIn(max=230.dp).verticalScroll(rememberScrollState())) {
            result.rooms.forEach{candidate->
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Checkbox(candidate.room.id in selected,{checked->selected=if(checked)selected+candidate.room.id else selected-candidate.room.id})
                    Column{Text(candidate.room.name);Text("${candidate.room.width.toDouble().areaText()} × ${candidate.room.depth.toDouble().areaText()} m · boundary fit ${(candidate.boundaryFit*100).toInt()}%",style=MaterialTheme.typography.bodySmall)}
                }
            }
        }
        if(plan.rooms.any{it.floor==result.image.floor}) {
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(replace,{replace=it});Text("Replace this floor’s current design",Modifier.weight(1f))}
            if(replace)Text("Rooms, furniture, partitions, openings and services on this floor will be replaced. Undo restores them. Build records remain archived.",style=MaterialTheme.typography.bodySmall)
        }
        errors.firstOrNull()?.let{Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)}
        PrimaryButton("Apply selected spaces",{onApply(selected,replace)},Modifier.fillMaxWidth(),enabled=selected.isNotEmpty() && errors.isEmpty())
        Text("Use Details to correct names, dimensions and corners, then add doors and windows. Save to generate the corresponding live 3D model.",style=MaterialTheme.typography.bodySmall)
    }
}
