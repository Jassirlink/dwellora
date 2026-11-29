package com.dwellora.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.feature.projects.domain.HouseProject
import com.dwellora.app.feature.projects.presentation.ProjectsUiState

@Composable
fun HomeScreen(state: ProjectsUiState, onCreate: () -> Unit, onProject: (String) -> Unit, onPlanner: () -> Unit,
    onDemo: () -> Unit, onRetry: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Eyebrow("YOUR PERSONAL DESIGN STUDIO")
                    Text("dwellora", style = MaterialTheme.typography.headlineLarge)
                }
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                    DwelloraIcon(Glyph.HOME, modifier = Modifier.padding(14.dp))
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(28.dp), color = DwelloraColors.Forest, contentColor = DwelloraColors.Ivory) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val wide = maxWidth > 580.dp
                    Column(Modifier.padding(28.dp).fillMaxWidth(if (wide) 0.6f else 1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("SPACE FOR WHAT’S NEXT", style = MaterialTheme.typography.labelMedium, color = DwelloraColors.Sand)
                        Text("A home,\nshaped by you.", style = MaterialTheme.typography.displayMedium)
                        Text("From the first idea to a space you can explore.", color = DwelloraColors.Ivory.copy(alpha = 0.8f))
                        Button(onClick = onCreate, shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DwelloraColors.Sand, contentColor = DwelloraColors.Forest),
                            contentPadding = PaddingValues(16.dp)) {
                            DwelloraIcon(Glyph.ADD); Spacer(Modifier.width(10.dp)); Text("New house project")
                        }
                        if (!wide) ArchitecturalArt(Modifier.fillMaxWidth().height(160.dp), color = DwelloraColors.Sage)
                    }
                    if (wide) ArchitecturalArt(Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.45f).height(280.dp))
                }
            }
        }
        if (!state.loading && state.error == null && state.projects.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat(state.projects.size.toString(), "Projects")
                Stat(state.projects.sumOf { it.totalRooms }.toString(), "Rooms imagined")
                Stat(areaLabel(state.projects.sumOf { it.builtUpAreaSqm }), "planned area")
            }
        }
        item { SectionTitle("Your spaces", if (state.projects.isEmpty()) null else "View all", onPlanner) }
        when {
            state.loading -> item { LoadingPanel() }
            state.error != null -> item { StatePanel("Let’s try again", state.error, "Retry", onRetry) }
            state.projects.isEmpty() -> item {
                StatePanel("Room for your first idea", "Tell us about your house. Your projects stay saved on this device.",
                    "Create a project", onCreate)
            }
            else -> items(state.projects.take(3), key = { it.id }) { project -> ProjectCard(project) { onProject(project.id) } }
        }
        item {
            Surface(onClick = onDemo, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth().padding(22.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    DwelloraIcon(Glyph.CUBE, modifier = Modifier.size(32.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Take the 3D studio for a spin", style = MaterialTheme.typography.titleMedium)
                        Text("Interactive room demo · no project needed", style = MaterialTheme.typography.bodyMedium)
                    }
                    DwelloraIcon(Glyph.ARROW)
                }
            }
        }
        item { Text("Made for the places we call home.", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp)) }
    }
}

@Composable
fun ProjectCard(project: HouseProject, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    OutlinedCard(onClick = { haptic(); onClick() }, shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    DwelloraIcon(Glyph.PLAN, modifier = Modifier.padding(12.dp))
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(project.name,modifier=Modifier.projectTitleTransition(project.id), style = MaterialTheme.typography.titleLarge)
                    Text("${project.bedrooms} bed · ${project.bathrooms} bath · ${project.floorCount} floor" +
                        (if (project.floorCount == 1) "" else "s") + " in brief", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DwelloraIcon(Glyph.ARROW)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${areaLabel(project.builtUpAreaSqm)} requested", style = MaterialTheme.typography.labelLarge)
                Text("Saved on device", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
            }
        }
    }
}
