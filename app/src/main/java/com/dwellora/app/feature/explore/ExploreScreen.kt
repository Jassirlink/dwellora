package com.dwellora.app.feature.explore

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.designsystem.*

private data class DesignNote(val title: String, val subtitle: String, val body: String)
private val Notes = listOf(
    DesignNote("Begin with the way you live", "A brief before a blueprint",
        "Write down who will live in the home, the spaces used every day and what needs privacy. Count bedrooms, bathrooms and shared spaces. Include storage, laundry and a comfortable place to work.\n\nIn Dwellora, capture these as room requirements first. The generated arrangement is a spatial study you can discuss with your architect."),
    DesignNote("Give daylight a place", "Light, air and everyday comfort",
        "Notice the sun’s path, neighbouring buildings and the prevailing breeze on your plot. Think about when each room is used and how it can receive light and ventilation.\n\nThe studio changes lighting from day to night for visual exploration; it does not calculate site-specific solar exposure. Bring a site survey and your observations to a qualified architect before deciding window sizes and positions."),
    DesignNote("Think beyond the room count", "Connections matter",
        "Consider the journey from entrance to living space, kitchen to dining, and bedroom to bathroom. Circulation, stairs, door swings and accessible movement need space too.\n\nThe generated starting layout divides the requested area into rooms. Use the designer to reserve circulation, add doorways and annotate services. Structural spans and code compliance still require professional review."),
)

@Composable
fun ExploreScreen(onDemo: () -> Unit) {
    var note by remember { mutableStateOf<DesignNote?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item { Eyebrow("A NEW POINT OF VIEW"); Text("Room to imagine.", style = MaterialTheme.typography.displayMedium) }
        item {
            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ArchitecturalArt(Modifier.fillMaxWidth().height(200.dp), color = MaterialTheme.colorScheme.tertiary)
                    Text("Meet the spatial studio", style = MaterialTheme.typography.headlineMedium)
                    Text("A small, live 3D study built from geometry. Drag to orbit, pinch to zoom and tap a room to explore.")
                    PrimaryButton("Open interactive demo", onDemo, Modifier.fillMaxWidth())
                }
            }
        }
        item { SectionTitle("Notes for a thoughtful home") }
        Notes.forEachIndexed { index, item ->
            item {
                OutlinedCard(onClick = { note = item }, shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Eyebrow("DESIGN NOTE / 0${index + 1}")
                        Text(item.title, style = MaterialTheme.typography.headlineMedium)
                        Row { Text(item.subtitle, Modifier.weight(1f)); DwelloraIcon(Glyph.ARROW) }
                    }
                }
            }
        }
        item { Text("Design notes are general guidance. Site-specific decisions belong with your architect.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    note?.let { selected ->
        DwelloraSheet({ note = null }) {
            Eyebrow("DESIGN NOTE")
            Text(selected.title, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            Text(selected.body, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = { note = null }, modifier = Modifier.fillMaxWidth()) { Text("Back to exploring") }
        }
    }
}
