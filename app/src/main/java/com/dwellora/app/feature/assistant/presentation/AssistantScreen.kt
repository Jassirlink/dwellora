package com.dwellora.app.feature.assistant.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.feature.assistant.domain.PlanningIntent
import com.dwellora.app.feature.design.presentation.PlanPreview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(viewModel:AssistantViewModel,onBack:()->Unit,onDesign:()->Unit){
    val state by viewModel.state.collectAsStateWithLifecycle()
    var request by rememberSaveable{mutableStateOf("")}
    var confirm by remember{mutableStateOf(false)}
    Scaffold(topBar={TopAppBar(title={Text("Offline planning assistant")},navigationIcon={
        IconButton(onClick=onBack){DwelloraIcon(Glyph.BACK,description="Go back")}
    })}){padding->
        LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
            item{Eyebrow("IDEAS THAT STAY ON DEVICE");Text("Make room for possibilities.",style=MaterialTheme.typography.displaySmall)}
            item{InfoCard("Small local model. Clear constraints.",
                "A bundled intent classifier understands a few planning requests. Geometric rules create the suggestions. It works offline and does not use a conversational AI or upload your plan.")}
            when{
                state.loading->item{LoadingPanel()}
                state.plan==null->item{StatePanel("Assistant unavailable",state.error?:"Please retry.","Retry",viewModel::load)}
                else->{
                    item{OutlinedTextField(request,{request=it.take(500)},label={Text("Try: connect adjacent rooms with doors")},
                        supportingText={Text("One request at a time: review, furniture, doors, warm, cool or layout. English requests are supported.")},modifier=Modifier.fillMaxWidth())}
                    item{PrimaryButton("Find a suggestion",{viewModel.suggest(request)},Modifier.fillMaxWidth(),enabled=request.isNotBlank(),busy=state.busy)}
                    item{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        PlanningIntent.entries.forEach{intent->SuggestionChip(onClick={viewModel.suggest(intent.label,intent)},label={Text(intent.label)},enabled=!state.busy)}
                    }}
                    state.error?.let{error->item{InfoCard("Please review",error)}}
                    if(state.applied)item{
                        InfoCard("Suggestion applied","Your saved design has been updated. You can undo this change here or refine it in the designer.")
                        Row{TextButton(onClick=viewModel::undo,enabled=!state.busy){Text("Undo suggestion")};TextButton(onClick=onDesign){Text("Open designer")}}
                    }
                    state.advice?.let{advice->
                        item{Text(advice.intent.label,style=MaterialTheme.typography.headlineMedium);Text(advice.explanation)}
                        advice.notes.forEach{note->item{Text("• $note",style=MaterialTheme.typography.bodyLarge)}}
                        advice.proposed?.let{candidate->
                            item{
                                var floor by rememberSaveable{mutableIntStateOf(0)}
                                Row(Modifier.horizontalScroll(rememberScrollState())){
                                    repeat(candidate.floorCount){f->FilterChip(floor==f,{floor=f},label={Text(if(f==0)"Ground"else"Floor $f")})}
                                }
                                PlanPreview(candidate,floor.coerceIn(0,candidate.floorCount-1),Modifier.fillMaxWidth().height(300.dp))
                            }
                            item{InfoCard("Preview of changes",
                                "${candidate.rooms.size} rooms · ${candidate.furniture.size} furniture items\n${candidate.openings.size} openings · ${candidate.services.size} service annotations\nWall finish: ${candidate.wallFinish.label}")}
                            item{PrimaryButton("Review and apply",{confirm=true},Modifier.fillMaxWidth(),busy=state.busy)}
                        }
                    }
                }
            }
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Apply this suggestion?")},
        text={Text("This replaces the saved design with the previewed proposal. Construction records and milestones are preserved. You can undo this suggestion on this screen.")},
        confirmButton={TextButton(onClick={confirm=false;viewModel.apply()}){Text("Apply to saved design")}},
        dismissButton={TextButton(onClick={confirm=false}){Text("Keep current design")}})
}
