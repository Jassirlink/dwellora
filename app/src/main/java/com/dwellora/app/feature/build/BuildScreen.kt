package com.dwellora.app.feature.build

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.feature.home.ProjectCard
import com.dwellora.app.feature.projects.presentation.ProjectsUiState

@Composable
fun BuildScreen(state: ProjectsUiState, onProject: (String) -> Unit, onCreate: () -> Unit, onRetry: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item { Eyebrow("FROM VISION TO FOUNDATION"); Text("Build with intention.", style = MaterialTheme.typography.displayMedium) }
        item { InfoCard("Your construction workspaces", "Open a project to record room checklists, estimates, spending, photos, maintenance and site milestones.", glyph = Glyph.BUILD) }
        when {
            state.loading -> item { LoadingPanel() }
            state.error != null -> item { StatePanel("Briefs unavailable", state.error, "Retry", onRetry) }
            state.projects.isEmpty() -> item { StatePanel("Lay the first foundation",
                "Create a house project to start your brief.", "Create a project", onCreate, Glyph.BUILD) }
            else -> items(state.projects, key = { it.id }) { project -> ProjectCard(project) { onProject(project.id) } }
        }
        item {
            InfoCard("Recorded on site, available offline",
                "The live studio shows progress and budget heatmaps from your records. Capture milestones to revisit earlier designs with the Construction Time Machine.",
                glyph = Glyph.BUILD)
        }
    }
}
