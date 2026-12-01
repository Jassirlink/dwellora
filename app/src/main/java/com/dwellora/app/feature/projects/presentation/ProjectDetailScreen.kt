package com.dwellora.app.feature.projects.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.feature.build.domain.ConstructionRules
import com.dwellora.app.feature.design.presentation.PlanPreview
import com.dwellora.app.feature.build.presentation.paiseText
import io.github.zainkhalid91.motionicons.TrashIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(viewModel:ProjectDetailViewModel,onBack:()->Unit,onEdit:(String)->Unit,on3D:(String)->Unit,
    onDesign:(String)->Unit={},onBuild:(String)->Unit={},onExport:(String)->Unit={},onAssist:(String)->Unit={},onAR:(String)->Unit={},transferBusy:Boolean=false,onExportFiles:(String)->Unit={}){
    val state by viewModel.state.collectAsStateWithLifecycle()
    var deleteSheet by rememberSaveable{mutableStateOf(false)}
    var floor by rememberSaveable{mutableIntStateOf(0)}
    LaunchedEffect(state.deleted){if(state.deleted)onBack()}
    val project=state.project
    val w=state.workspace
    LaunchedEffect(w?.plan?.floorCount){w?.let{floor=floor.coerceIn(0,it.plan.floorCount-1)}}
    Scaffold(topBar={TopAppBar(title={Text("Your space")},
        navigationIcon={IconButton(onClick=onBack){DwelloraIcon(Glyph.BACK,description="Go back")}},
        actions={if(project!=null){
            IconButton(onClick={onEdit(project.id)},enabled=!state.deleting){DwelloraIcon(Glyph.EDIT,description="Edit project")}
            IconButton(onClick = { deleteSheet = true }, enabled = !state.deleting) {
                DwelloraMotionIcon {
                    TrashIcon(open = deleteSheet, contentDescription = "Delete project")
                }
            }
        }})}){padding->
        when{
            state.loading->Box(Modifier.padding(padding)){LoadingPanel()}
            project==null || w==null->Box(Modifier.padding(padding)){StatePanel("Space unavailable",state.error?:"This project no longer exists.","Retry",viewModel::retry)}
            else->LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("project-details-list"),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
                item{Eyebrow("SAVED ON THIS DEVICE");Text(project.name,Modifier.projectTitleTransition(project.id),style=MaterialTheme.typography.displayMedium)
                    Text("A place for your next chapter.",style=MaterialTheme.typography.bodyLarge)}
                state.error?.let{e->item{InfoCard("Please try again",e)}}
                item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Stat(areaLabel(w.plan.rooms.sumOf{it.area.toDouble()}),"Designed area")
                    Stat(w.plan.floorCount.toString(),"Floors");Stat(w.plan.rooms.size.toString(),"Rooms")}}
                item{Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(24.dp)){
                    PlanPreview(w.plan,floor.coerceIn(0,w.plan.floorCount-1),Modifier.fillMaxWidth().height(280.dp))}}
                item{PrimaryButton("Open 2D designer",{onDesign(project.id)},Modifier.fillMaxWidth())}
                item{OutlinedButton(onClick={on3D(project.id)},modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)){Text("Explore in live 3D")}}
                item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick={onBuild(project.id)},modifier=Modifier.weight(1f)){Text("Build workspace")}
                    OutlinedButton(onClick={onAR(project.id)},modifier=Modifier.weight(1f)){Text("View in AR")}}}
                item{InfoCard("Your construction record",
                    "${(ConstructionRules.progress(w.tasks)*100).toInt()}% weighted progress · ${w.tasks.size} tasks\n${paiseText(w.budget.sumOf{it.spentPaise},project.currencyCode)} spent · ${w.snapshots.size} milestones")}
                item{SectionTitle("Inside your design")}
                item{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    repeat(w.plan.floorCount){f->FilterChip(floor==f,{floor=f},label={Text(if(f==0)"Ground"else"Floor $f")})}}}
                items(w.plan.rooms.filter{it.floor==floor},key={it.id}){room->
                    ListItem(headlineContent={Text(room.name)},supportingContent={Text("${room.width.toDouble().areaText()} × ${room.depth.toDouble().areaText()} m · ${room.finish.label}")},
                        leadingContent={DwelloraIcon(Glyph.PLAN)})}
                item{TextButton(onClick={onAssist(project.id)},modifier=Modifier.fillMaxWidth()){Text("Ask the offline planning assistant")}}
                item{OutlinedButton(onClick={onExport(project.id)},enabled=!transferBusy,modifier=Modifier.fillMaxWidth()){Text(if(transferBusy)"Preparing backup…"else"Export project backup")}}
                item{OutlinedButton(onClick={onExportFiles(project.id)},enabled=!transferBusy,modifier=Modifier.fillMaxWidth()){Text("Export drawings, reports & 3D structure")}}
                item{InfoCard("Your original brief",
                    "${project.plotWidthMeters.areaText()} × ${project.plotLengthMeters.areaText()} m plot\n${areaLabel(project.builtUpAreaSqm)} requested · ${project.floorCount} floors · ${project.totalRooms} rooms.\n\nThe saved design is independent of the brief. Editing the brief preserves your authored plan and site records.")}
                item{InfoCard("A design study, made yours","Room dimensions, openings, furniture and service annotations are editable. Structural engineering, stairs compliance and statutory setbacks require professional review.")}
            }
        }
    }
    if(deleteSheet && project!=null)DwelloraSheet({if(!state.deleting)deleteSheet=false}){
        Text("Delete this space?",style=MaterialTheme.typography.headlineMedium)
        Text("“${project.name}”, its design, construction records and milestones will be removed from this device. Export a backup first if you need a copy.")
        Spacer(Modifier.height(20.dp))
        Button(onClick=viewModel::delete,enabled=!state.deleting,modifier=Modifier.fillMaxWidth(),
            colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error)){Text(if(state.deleting)"Deleting…"else"Delete project")}
        TextButton(onClick={deleteSheet=false},enabled=!state.deleting){Text("Keep my project")}
    }
}
