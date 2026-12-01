package com.dwellora.app.feature.build.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.core.media.AssetImage
import com.dwellora.app.core.media.rememberAssetBitmap
import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.design.domain.PlanRoom
import io.github.zainkhalid91.motionicons.CheckboxIcon
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

enum class BuildPanel(val label:String){ TASKS("Checklist"),SCHEDULE("Schedule"),BUDGET("Budget"),PHOTOS("Dream / reality"),MAINTENANCE("Maintenance"),HISTORY("Milestones") }
fun paiseText(value:Long,currencyCode:String="INR"):String=NumberFormat.getCurrencyInstance(if(currencyCode=="INR")Locale.forLanguageTag("en-IN")else Locale.getDefault()).apply{currency=java.util.Currency.getInstance(currencyCode)}.format(value.toBigDecimal().movePointLeft(2))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildWorkspaceScreen(viewModel:BuildViewModel,onBack:()->Unit,onStudio:()->Unit){
    val state by viewModel.state.collectAsStateWithLifecycle()
    var panel by rememberSaveable{mutableStateOf(BuildPanel.TASKS)}
    var roomId by rememberSaveable{mutableStateOf<String?>(null)}
    var taskEditor by remember{mutableStateOf(false)};var task by remember{mutableStateOf<ConstructionTask?>(null)}
    var budgetEditor by remember{mutableStateOf(false)};var budget by remember{mutableStateOf<BudgetLine?>(null)}
    var reminderEditor by remember{mutableStateOf(false)}
    var capture by remember{mutableStateOf(false)}
    var photoEditor by remember{mutableStateOf(false)}
    var photoKind by rememberSaveable{mutableStateOf(PhotoKind.DREAM)}
    var photoRoom by rememberSaveable{mutableStateOf("")}
    var photoCaption by rememberSaveable{mutableStateOf("")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null && photoRoom.isNotBlank()){viewModel.photo(uri,photoRoom,photoKind,photoCaption);photoEditor=false}
    }
    val w=state.workspace
    val currency=w?.project?.currencyCode?:"INR"
    Scaffold(topBar={TopAppBar(title={Column{Text("Build workspace");Text(w?.project?.name.orEmpty(),style=MaterialTheme.typography.bodySmall)}},
        navigationIcon={IconButton(onClick=onBack){DwelloraIcon(Glyph.BACK,description="Go back")}},
        actions={TextButton(onClick=onStudio){Text("Live 3D")}})}){padding->
        when{
            state.loading->Box(Modifier.padding(padding)){LoadingPanel()}
            w==null->Box(Modifier.padding(padding)){StatePanel("Workspace unavailable",state.error?:"Please retry.","Retry",viewModel::retry)}
            else->Column(Modifier.fillMaxSize().padding(padding)){
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    BuildPanel.entries.forEach{p->FilterChip(panel==p,{panel=p},label={Text(p.label)})}
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    FilterChip(roomId==null,{roomId=null},label={Text("All rooms")})
                    w.plan.rooms.forEach{r->FilterChip(roomId==r.id,{roomId=r.id},label={Text(r.name)})}
                }
                if(state.busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                (state.error?:state.notice)?.let{message->
                    Surface(color=if(state.error!=null)MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer){
                        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                            Text(message,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                            TextButton(onClick=viewModel::dismiss){Text("Dismiss")}
                        }
                    }
                }
                val roomName:(String)->String={id->w.plan.rooms.firstOrNull{it.id==id}?.name?:"Archived room"}
                LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                    when(panel){
                        BuildPanel.TASKS->{
                            val rows=w.tasks.filter{roomId==null || it.roomId==roomId}
                            val progress=ConstructionRules.progress(rows)
                            item{
                                Eyebrow("ROOM BY ROOM")
                                Text("${(progress*100).toInt()}% complete",style=MaterialTheme.typography.headlineLarge)
                                Text("${rows.count{it.done}} of ${rows.size} tasks · weighted by recorded effort")
                                LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth().padding(top=12.dp))
                            }
                            item{PrimaryButton("Add construction task",{task=null;taskEditor=true},Modifier.fillMaxWidth(),enabled=!state.busy && w.plan.rooms.isNotEmpty())}
                            if(rows.isEmpty())item{InfoCard("Record the real work","Add tasks for a room and check them off as work is completed. Progress and the 3D heatmap use only these records.")}
                            items(rows,key={it.id}){t->Surface(shape=RoundedCornerShape(18.dp)){
                                Column(Modifier.padding(12.dp)){
                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        IconToggleButton(
                                            checked = t.done,
                                            onCheckedChange = { viewModel.task(t.copy(done = it)) },
                                            enabled = !state.busy,
                                            colors = IconButtonDefaults.iconToggleButtonColors(
                                                checkedContentColor = MaterialTheme.colorScheme.primary,
                                            ),
                                        ) {
                                            DwelloraMotionIcon {
                                                CheckboxIcon(
                                                    checked = t.done,
                                                    contentDescription = "Completion for ${t.title}",
                                                )
                                            }
                                        }
                                        Column(Modifier.weight(1f)){
                                            Text(t.title,style=MaterialTheme.typography.titleMedium)
                                            Text("${roomName(t.roomId)} · ${t.category.label}",style=MaterialTheme.typography.bodySmall)
                                            Text("Effort ${t.weight}${t.dueEpochDay?.let{day->" · due ${LocalDate.ofEpochDay(day)}"}.orEmpty()}",style=MaterialTheme.typography.bodySmall)
                                            if(!t.done && t.dueEpochDay?.let{it<LocalDate.now().toEpochDay()}==true)Text("Overdue",color=MaterialTheme.colorScheme.error)
                                        }
                                        IconButton(onClick={task=t;taskEditor=true},enabled=!state.busy){DwelloraIcon(Glyph.EDIT,description="Edit task")}
                                    }
                                    if(t.notes.isNotEmpty())Text(t.notes,Modifier.padding(start=12.dp),style=MaterialTheme.typography.bodySmall)
                                }
                            }}
                        }
                        BuildPanel.BUDGET->{
                            val rows=w.budget.filter{roomId==null || it.roomId==roomId}
                            val estimated=rows.sumOf{it.estimatedPaise};val spent=rows.sumOf{it.spentPaise}
                            item{Eyebrow("YOUR RECORDED COSTS · $currency");Text(paiseText(spent,currency),style=MaterialTheme.typography.headlineLarge)
                                Text("Spent · ${paiseText(estimated,currency)} estimated")
                                Text(if(spent>estimated)"Over estimate by ${paiseText(spent-estimated,currency)}"else"Remaining estimate: ${paiseText(estimated-spent,currency)}",
                                    color=if(spent>estimated)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)}
                            item{PrimaryButton("Add budget line",{budget=null;budgetEditor=true},Modifier.fillMaxWidth(),enabled=!state.busy && w.plan.rooms.isNotEmpty())}
                            if(rows.isEmpty())item{InfoCard("Give your budget a shape","Enter estimates and actual spending in $currency. No market rates or costs are invented.")}
                            items(rows,key={it.id}){line->OutlinedCard(onClick={budget=line;budgetEditor=true},enabled=!state.busy){
                                Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                    Text(line.title,style=MaterialTheme.typography.titleMedium);Text(roomName(line.roomId),style=MaterialTheme.typography.bodySmall)
                                    Text("Estimated  ${paiseText(line.estimatedPaise,currency)}");Text("Spent  ${paiseText(line.spentPaise,currency)}")
                                }
                            }}
                        }
                        BuildPanel.PHOTOS->{
                            val rows=w.photos.filter{roomId==null || it.roomId==roomId}
                            item{Eyebrow("DREAM VS REALITY");Text("See the transformation",style=MaterialTheme.typography.headlineMedium)
                                Text("Choose one room to compare its latest dream and reality photographs. Similar camera viewpoints give the best alignment.",style=MaterialTheme.typography.bodyMedium)}
                            item{PrimaryButton("Add a room photograph",{photoRoom=roomId?:w.plan.rooms.firstOrNull()?.id.orEmpty();photoEditor=true},Modifier.fillMaxWidth(),enabled=!state.busy && w.plan.rooms.isNotEmpty())}
                            if(roomId!=null){
                                val dream=rows.filter{it.kind==PhotoKind.DREAM}.maxByOrNull{it.createdAt}
                                val reality=rows.filter{it.kind==PhotoKind.REALITY}.maxByOrNull{it.createdAt}
                                if(dream!=null && reality!=null)item{PhotoComparison(dream,reality,state.busy,state.photoProposal,
                                    {viewModel.suggestAlignment(dream.id,reality.id)},{viewModel.saveAlignment(reality.id,it)})}
                                else item{InfoCard("A pair tells the story","Add a dream image and a reality photo for this room to reveal the comparison slider.")}
                            }
                            if(rows.isEmpty())item{InfoCard("Your photos stay private","Selected images are copied into app storage, resized and stripped of source metadata.")}
                            items(rows.sortedByDescending{it.createdAt},key={it.id}){photo->
                                Surface(shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(12.dp)){
                                    AssetImage(photo.fileName,"${photo.kind} photograph of ${roomName(photo.roomId)}",Modifier.fillMaxWidth().height(190.dp))
                                    Text("${photo.kind.name.lowercase().replaceFirstChar{it.uppercase()}} · ${roomName(photo.roomId)}",style=MaterialTheme.typography.titleSmall)
                                    if(photo.caption.isNotEmpty())Text(photo.caption,style=MaterialTheme.typography.bodySmall)
                                    TextButton(onClick={viewModel.deletePhoto(photo.id)},enabled=!state.busy){Text("Remove photo")}
                                }}
                            }
                        }
                        BuildPanel.SCHEDULE->{
                            val rows=w.tasks.filter{roomId==null || it.roomId==roomId}.sortedWith(compareBy<ConstructionTask>({it.dueEpochDay?:Long.MAX_VALUE},{it.startEpochDay?:Long.MAX_VALUE},{it.title}))
                            val today=LocalDate.now().toEpochDay()
                            val forecast=TaskDependencies.forecast(w.tasks,today)
                            item{Eyebrow("MAKE ROOM FOR PROGRESS");Text("Construction schedule",style=MaterialTheme.typography.headlineMedium)
                                Text("Dates and effort are set by you. Completing a task updates progress; dates alone do not mark work complete.")}
                            if(rows.isEmpty())item{InfoCard("Plan the next site visit","Add a construction task, then give it start and due dates.")}
                            items(rows,key={it.id}){t->Surface(shape=RoundedCornerShape(18.dp)){
                                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                    Text(t.title,style=MaterialTheme.typography.titleMedium);Text(roomName(t.roomId))
                                    Text("${t.startEpochDay?.let{LocalDate.ofEpochDay(it).toString()}?:"Start not set"} → ${t.dueEpochDay?.let{LocalDate.ofEpochDay(it).toString()}?:"Due not set"}")
                                    val label=when{t.done->"Completed";t.dueEpochDay!=null && t.dueEpochDay<today->"Overdue";t.startEpochDay!=null && t.startEpochDay>today->"Upcoming";t.startEpochDay!=null->"Scheduled work period";else->"Unscheduled"}
                                    val predicted=forecast[t.id]
                                    if(t.dependsOn.isNotEmpty())Text("Requires: "+t.dependsOn.joinToString{dependency->w.tasks.firstOrNull{it.id==dependency}?.title?:dependency},style=MaterialTheme.typography.bodySmall)
                                    if(predicted!=null)Text("Dependency forecast: ${LocalDate.ofEpochDay(predicted.first)} → ${LocalDate.ofEpochDay(predicted.last)}",style=MaterialTheme.typography.bodySmall)
                                    if(!t.done && TaskDependencies.blockedBy(t,w.tasks).isNotEmpty())Text("Waiting for prerequisites",color=MaterialTheme.colorScheme.tertiary)
                                    Text("$label · effort ${t.weight}",color=if(label=="Overdue")MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row{TextButton(onClick={task=t;taskEditor=true}){Text("Edit dates / task")};TextButton(onClick={viewModel.task(t.copy(done=!t.done))},enabled=!state.busy){Text(if(t.done)"Reopen"else"Complete")}}
                                }
                            }}
                        }
                        BuildPanel.MAINTENANCE->{
                            val rows=w.maintenance.filter{roomId==null || it.roomId==roomId}.sortedBy{it.dueEpochDay}
                            item{Eyebrow("CARE THROUGH THE YEARS");Text("Home maintenance",style=MaterialTheme.typography.headlineMedium)
                                Text("Due dates are always available here. Enable daily notifications in Settings for background reminders. Monthly recurrence schedules the next item when you complete the current one.")}
                            item{PrimaryButton("Schedule maintenance",{reminderEditor=true},Modifier.fillMaxWidth(),enabled=!state.busy && w.plan.rooms.isNotEmpty())}
                            if(rows.isEmpty())item{InfoCard("A well cared for home","Schedule filter changes, paint checks or appliance servicing for each room.")}
                            items(rows,key={it.id}){m->
                                Surface(shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                    Text(m.title,style=MaterialTheme.typography.titleMedium)
                                    Text("${roomName(m.roomId)} · due ${LocalDate.ofEpochDay(m.dueEpochDay)}")
                                    if(m.repeatMonths>0)Text("Every ${m.repeatMonths} month(s)",style=MaterialTheme.typography.bodySmall)
                                    if(m.completedEpochDay!=null)Text("Completed ${LocalDate.ofEpochDay(m.completedEpochDay)}")
                                    else{
                                        if(m.dueEpochDay<LocalDate.now().toEpochDay())Text("Overdue",color=MaterialTheme.colorScheme.error)
                                        Button(onClick={viewModel.completeMaintenance(m.id)},enabled=!state.busy){Text("Mark complete")}
                                    }
                                    TextButton(onClick={viewModel.deleteMaintenance(m.id)},enabled=!state.busy){Text("Remove reminder")}
                                }}
                            }
                        }
                        BuildPanel.HISTORY->{
                            item{Eyebrow("CONSTRUCTION TIME MACHINE");Text("Keep the milestones",style=MaterialTheme.typography.headlineMedium)
                                Text("Each snapshot stores the current saved design, tasks and budget. Changes after capture leave the recorded milestone intact.")}
                            item{PrimaryButton("Record a milestone",{capture=true},Modifier.fillMaxWidth(),enabled=!state.busy)}
                            item{OutlinedButton(onClick=onStudio,modifier=Modifier.fillMaxWidth()){Text("Open Time Machine in 3D")}}
                            if(w.snapshots.isEmpty())item{InfoCard("Your build, over time","Record the first milestone, then return after each site visit to capture progress.")}
                            items(w.snapshots,key={it.id}){s->InfoCard(s.title,
                                "${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(s.recordedAt))}\n${s.state.tasks.count{it.done}} / ${s.state.tasks.size} tasks · ${paiseText(s.state.budget.sumOf{it.spentPaise},currency)} spent")
                                TextButton(onClick={viewModel.deleteSnapshot(s.id)},enabled=!state.busy){Text("Delete milestone")}}
                        }
                    }
                    item{Spacer(Modifier.height(16.dp))}
                }
            }
        }
    }
    if(taskEditor && w!=null)TaskSheet(task,w.plan.rooms,roomId,state.busy,{taskEditor=false},viewModel::task,viewModel::deleteTask,w.tasks)
    if(budgetEditor && w!=null)BudgetSheet(budget,w.plan.rooms,roomId,state.busy,{budgetEditor=false},viewModel::budget,viewModel::deleteBudget,currency)
    if(reminderEditor && w!=null)MaintenanceSheet(w.plan.rooms,roomId,{reminderEditor=false},viewModel::maintenance)
    if(capture)DwelloraSheet({capture=false}){
        var title by rememberSaveable{mutableStateOf("")}
        Text("Name this milestone",style=MaterialTheme.typography.headlineMedium)
        OutlinedTextField(title,{title=it.take(100)},label={Text("For example: Ground floor slab")},modifier=Modifier.fillMaxWidth())
        PrimaryButton("Capture saved state",{viewModel.capture(title);capture=false},Modifier.fillMaxWidth(),enabled=title.trim().isNotEmpty())
    }
    if(photoEditor && w!=null)DwelloraSheet({photoEditor=false}){
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Add a photograph",style=MaterialTheme.typography.headlineMedium)
            RoomChooser(w.plan.rooms,photoRoom,{photoRoom=it})
            Row{PhotoKind.entries.forEach{k->FilterChip(photoKind==k,{photoKind=k},label={Text(k.name.lowercase().replaceFirstChar{it.uppercase()})})}}
            OutlinedTextField(photoCaption,{photoCaption=it.take(200)},label={Text("Caption (optional)")},modifier=Modifier.fillMaxWidth())
            PrimaryButton("Choose image",{picker.launch(arrayOf("image/*"))},Modifier.fillMaxWidth(),enabled=photoRoom.isNotBlank())
        }
    }
}
@Composable
private fun RoomChooser(rooms:List<PlanRoom>,selected:String,onSelect:(String)->Unit){
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        rooms.forEach{r->FilterChip(selected==r.id,{onSelect(r.id)},label={Text(r.name)})}
    }
}
@Composable
private fun TaskSheet(task:ConstructionTask?,rooms:List<PlanRoom>,initialRoom:String?,busy:Boolean,onDismiss:()->Unit,
    onSave:(ConstructionTask)->Unit,onDelete:(String)->Unit,allTasks:List<ConstructionTask>){
    var title by rememberSaveable{mutableStateOf(task?.title.orEmpty())}
    var dependencies by rememberSaveable{mutableStateOf(task?.dependsOn.orEmpty())}
    var notes by rememberSaveable{mutableStateOf(task?.notes.orEmpty())}
    var weight by rememberSaveable{mutableStateOf((task?.weight?:1).toString())}
    var start by rememberSaveable{mutableStateOf(task?.startEpochDay?.let{LocalDate.ofEpochDay(it).toString()}.orEmpty())}
    var due by rememberSaveable{mutableStateOf(task?.dueEpochDay?.let{LocalDate.ofEpochDay(it).toString()}.orEmpty())}
    val startDay=runCatching{LocalDate.parse(start).toEpochDay()}.getOrNull()
    val dueDay=runCatching{LocalDate.parse(due).toEpochDay()}.getOrNull()
    val validDates=(start.isBlank() || (startDay!=null && startDay in 0..100_000)) && (due.isBlank() || (dueDay!=null && dueDay in 0..100_000)) && (startDay==null || dueDay==null || startDay<=dueDay)
    val effort=weight.toIntOrNull()
    var room by rememberSaveable{mutableStateOf(task?.roomId?:initialRoom?:rooms.firstOrNull()?.id.orEmpty())}
    var category by rememberSaveable{mutableStateOf(task?.category?:BuildCategory.STRUCTURE)}
    DwelloraSheet(onDismiss){Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(if(task==null)"New construction task" else "Edit task",style=MaterialTheme.typography.headlineMedium)
        RoomChooser(rooms,room,{room=it})
        OutlinedTextField(title,{title=it.take(100)},label={Text("Task name")},modifier=Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState())){BuildCategory.entries.forEach{c->FilterChip(category==c,{category=c},label={Text(c.label)})}}
        OutlinedTextField(notes,{notes=it.take(1000)},label={Text("Site notes")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(weight,{weight=it.take(3)},label={Text("Effort weight · 1–100")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth(),isError=effort !in 1..100)
        Text("Use higher weights for work that takes more effort. All earlier tasks use weight 1.",style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(start,{start=it.take(10)},label={Text("Start date · YYYY-MM-DD · optional")},modifier=Modifier.fillMaxWidth(),isError=start.isNotBlank() && startDay==null)
        OutlinedTextField(due,{due=it.take(10)},label={Text("Due date · YYYY-MM-DD · optional")},modifier=Modifier.fillMaxWidth(),isError=due.isNotBlank() && dueDay==null)
        if(!validDates)Text("Use supported dates and put the due date on or after the start.",color=MaterialTheme.colorScheme.error)
        Text("Prerequisite tasks",style=MaterialTheme.typography.titleMedium)
        Column(Modifier.heightIn(max=180.dp).verticalScroll(rememberScrollState())){allTasks.filter{it.id!=task?.id}.forEach{other->
            Row(verticalAlignment=Alignment.CenterVertically){Checkbox(other.id in dependencies,{checked->dependencies=if(checked)dependencies+other.id else dependencies-other.id});Text(other.title)}
        }}
        PrimaryButton("Save task",{if(effort!=null){onSave(ConstructionTask(task?.id?:UUID.randomUUID().toString(),room,title.trim(),category,task?.done?:false,notes,effort,startDay,dueDay,dependencies));onDismiss()}},
            Modifier.fillMaxWidth(),enabled=title.trim().length>=2 && room.isNotBlank() && effort in 1..100 && validDates && !busy)
        if(task!=null)TextButton(onClick={onDelete(task.id);onDismiss()},enabled=!busy){Text("Delete task")}
    }}
}
@Composable
private fun BudgetSheet(line:BudgetLine?,rooms:List<PlanRoom>,initialRoom:String?,busy:Boolean,onDismiss:()->Unit,
    onSave:(BudgetLine)->Unit,onDelete:(String)->Unit,currency:String){
    var title by rememberSaveable{mutableStateOf(line?.title.orEmpty())}
    var room by rememberSaveable{mutableStateOf(line?.roomId?:initialRoom?:rooms.firstOrNull()?.id.orEmpty())}
    var estimate by rememberSaveable{mutableStateOf(line?.estimatedPaise?.toBigDecimal()?.movePointLeft(2)?.toPlainString().orEmpty())}
    var spent by rememberSaveable{mutableStateOf(line?.spentPaise?.toBigDecimal()?.movePointLeft(2)?.toPlainString().orEmpty())}
    val e=ConstructionRules.moneyToPaise(estimate);val s=ConstructionRules.moneyToPaise(spent)
    DwelloraSheet(onDismiss){Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(if(line==null)"New budget line"else"Edit budget line",style=MaterialTheme.typography.headlineMedium)
        RoomChooser(rooms,room,{room=it})
        OutlinedTextField(title,{title=it.take(100)},label={Text("Item / work")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(estimate,{estimate=it.take(16)},label={Text("Estimated $currency")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth(),isError=estimate.isNotBlank() && e==null)
        OutlinedTextField(spent,{spent=it.take(16)},label={Text("Spent $currency")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth(),isError=spent.isNotBlank() && s==null)
        Text("Up to two decimal places. Enter 0 for amounts not yet recorded.",style=MaterialTheme.typography.bodySmall)
        PrimaryButton("Save budget line",{if(e!=null && s!=null){onSave(BudgetLine(line?.id?:UUID.randomUUID().toString(),room,title.trim(),e,s));onDismiss()}},
            Modifier.fillMaxWidth(),enabled=title.trim().length>=2 && room.isNotBlank() && e!=null && s!=null && !busy)
        if(line!=null)TextButton(onClick={onDelete(line.id);onDismiss()},enabled=!busy){Text("Delete budget line")}
    }}
}
@Composable
private fun MaintenanceSheet(rooms:List<PlanRoom>,initialRoom:String?,onDismiss:()->Unit,onSave:(MaintenanceItem)->Unit){
    var title by rememberSaveable{mutableStateOf("")}
    var room by rememberSaveable{mutableStateOf(initialRoom?:rooms.firstOrNull()?.id.orEmpty())}
    var date by rememberSaveable{mutableStateOf(LocalDate.now().plusMonths(1).toString())}
    var months by rememberSaveable{mutableStateOf("0")}
    val due=runCatching{LocalDate.parse(date)}.getOrNull()
    val recurrence=months.toIntOrNull()
    DwelloraSheet(onDismiss){Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text("Schedule maintenance",style=MaterialTheme.typography.headlineMedium)
        RoomChooser(rooms,room,{room=it})
        OutlinedTextField(title,{title=it.take(100)},label={Text("Maintenance task")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(date,{date=it.take(10)},label={Text("Due date · YYYY-MM-DD")},modifier=Modifier.fillMaxWidth(),isError=due==null)
        OutlinedTextField(months,{months=it.take(2)},label={Text("Repeat every months · 0 = once")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.fillMaxWidth(),isError=recurrence !in 0..60)
        PrimaryButton("Save maintenance",{if(due!=null && recurrence!=null){onSave(MaintenanceItem(UUID.randomUUID().toString(),room,title.trim(),due.toEpochDay(),recurrence));onDismiss()}},
            Modifier.fillMaxWidth(),enabled=title.trim().length>=2 && room.isNotBlank() && due!=null && due.toEpochDay() in 0..100_000 && recurrence in 0..60)
    }}
}
