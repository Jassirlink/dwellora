package com.dwellora.app.feature.planner.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.feature.home.ProjectCard
import com.dwellora.app.feature.projects.presentation.ProjectsUiState

@Composable
fun PlannerScreen(state: ProjectsUiState, onProject: (String) -> Unit, onCreate: () -> Unit, onRetry: () -> Unit, onImport:()->Unit={}, transferBusy:Boolean=false) {
    var search by rememberSaveable { mutableStateOf("") }
    val filtered = remember(state.projects, search) { state.projects.filter { it.name.contains(search.trim(), ignoreCase = true) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item { Eyebrow("IDEAS INTO SPACES"); Text("Your planner", style = MaterialTheme.typography.displayMedium) }
        item { PrimaryButton("New house project", onCreate, Modifier.fillMaxWidth()) }
        item { OutlinedButton(onClick=onImport,enabled=!transferBusy,modifier=Modifier.fillMaxWidth()){Text(if(transferBusy)"Importing…"else"Import project backup")} }
        if (state.projects.isNotEmpty()) item {
            OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), label = { Text("Search your projects") },
                singleLine = true, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
        }
        when {
            state.loading -> item { LoadingPanel() }
            state.error != null -> item { StatePanel("Projects unavailable", state.error, "Retry", onRetry) }
            state.projects.isEmpty() -> item { StatePanel("A fresh canvas", "Create a house project to explore dimensions, rooms and a live 3D concept.") }
            filtered.isEmpty() -> item { StatePanel("No matching spaces", "Try another project name.", "Clear search", { search = "" }) }
            else -> items(filtered, key = { it.id }) { ProjectCard(it) { onProject(it.id) } }
        }
        item { InfoCard("A foundation for your ideas", "Edit rooms, walls, doors and windows in the 2D designer. Import and calibrate a blueprint, trace it and explore the same geometry in live 3D.") }
    }
}
