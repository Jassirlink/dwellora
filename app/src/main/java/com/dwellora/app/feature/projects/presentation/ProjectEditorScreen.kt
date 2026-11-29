package com.dwellora.app.feature.projects.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.feature.projects.domain.RoomType
import com.dwellora.app.feature.projects.domain.ProjectCurrencies
import com.dwellora.app.feature.projects.domain.AreaUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectEditorScreen(viewModel: ProjectEditorViewModel, onBack: () -> Unit, onSaved: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var discard by rememberSaveable { mutableStateOf(false) }
    var showRooms by rememberSaveable { mutableStateOf(false) }
    fun leave() { if (state.dirty && !state.saving) discard = true else if (!state.saving) onBack() }
    BackHandler { leave() }
    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(if (viewModel.isEditing) "Refine your space" else "A new beginning") },
                navigationIcon = { IconButton(onClick = { leave() }, enabled = !state.saving) { DwelloraIcon(Glyph.BACK, description = "Go back") } })
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp) {
                Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 24.dp, vertical = 12.dp)) {
                    if (state.errors.isNotEmpty()) Text("Please check the highlighted details.", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
                    PrimaryButton(if (viewModel.isEditing) "Save changes" else "Create my project", viewModel::save,
                        Modifier.fillMaxWidth(), enabled = !state.loading && state.error == null, busy = state.saving)
                }
            }
        },
    ) { padding ->
        if (state.loading) Box(Modifier.padding(padding)) { LoadingPanel("Preparing your project…") }
        else if (state.error != null && viewModel.isEditing && !state.dirty)
            Box(Modifier.padding(padding)) { StatePanel("Unable to open project", state.error!!, "Retry", viewModel::load) }
        else LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            item {
                Eyebrow("PROJECT DETAILS")
                Text("Make room for\nyour ideas.", style = MaterialTheme.typography.displayMedium)
                Text("Start with the essentials. You can refine them anytime.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            }
            state.error?.let { error -> item {
                InfoCard("Not saved yet", error)
                TextButton(onClick = { viewModel.update { it } }) { Text("Keep editing") }
            } }
            item {
                FormField("Project name", state.form.name, { value -> viewModel.update { it.copy(name = value.take(60)) } },
                    state.errors["name"], false, "e.g. Our courtyard home", !state.saving)
            }
            item { HorizontalDivider(); Spacer(Modifier.height(20.dp)); Text("The canvas", style = MaterialTheme.typography.headlineMedium) }
            item {
                Text("Project currency",style=MaterialTheme.typography.titleMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    ProjectCurrencies.supported.forEach{code->FilterChip(state.form.currencyCode==code,{viewModel.update{it.copy(currencyCode=code)}},label={Text(code)},enabled=!viewModel.isEditing && !state.saving)}
                }
                Text("Currency is fixed when a project is created. Amounts are entered directly; no exchange-rate conversion is performed.",style=MaterialTheme.typography.bodySmall)
                state.errors["currency"]?.let{Text(it,color=MaterialTheme.colorScheme.error)}
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FormField("Plot width · m", state.form.width, { v -> viewModel.update { it.copy(width = v) } },
                        state.errors["width"], true, "12", !state.saving, Modifier.weight(1f))
                    FormField("Plot length · m", state.form.length, { v -> viewModel.update { it.copy(length = v) } },
                        state.errors["length"], true, "18", !state.saving, Modifier.weight(1f))
                }
            }
            item {
                FormField("Total built-up area · ${state.form.areaUnit.symbol}", state.form.area, { v -> viewModel.update { it.copy(area = v) } },
                    state.errors["area"], true, "120", !state.saving)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){AreaUnit.entries.forEach{unit->FilterChip(state.form.areaUnit==unit,{viewModel.areaUnit(unit)},label={Text(unit.symbol)},enabled=!state.saving)}}
                Text("Total of all floors. Each floor has an equal area in the concept model.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp))
            }
            item {
                CountControl("Floors", state.form.floors, 1, 6, !state.saving) { v -> viewModel.update { it.copy(floors = v) } }
                state.errors["floors"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            item { HorizontalDivider(); Spacer(Modifier.height(20.dp)); Text("Life inside", style = MaterialTheme.typography.headlineMedium) }
            item { CountControl("Bedrooms", state.form.bedrooms, 1, 12, !state.saving) { v -> viewModel.update { it.copy(bedrooms = v) } } }
            item { CountControl("Kitchens", state.form.kitchens, 1, 6, !state.saving) { v -> viewModel.update { it.copy(kitchens = v) } } }
            item { CountControl("Bathrooms", state.form.bathrooms, 1, 12, !state.saving) { v -> viewModel.update { it.copy(bathrooms = v) } } }
            item {
                OutlinedCard(onClick = { showRooms = true }, enabled = !state.saving, shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Additional rooms", style = MaterialTheme.typography.titleMedium)
                            Text(state.form.extraRooms.filterValues { it > 0 }.entries.joinToString { "${it.value} ${it.key.label.lowercase()}" }
                                .ifEmpty { "Living, dining, study and more" }, style = MaterialTheme.typography.bodyMedium)
                        }
                        DwelloraIcon(Glyph.ADD)
                    }
                }
                state.errors["rooms"]?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            }
            item { InfoCard("A concept, shaped around you", "Your room counts generate a spatial study, not a building approval plan. Setbacks, structural design, stairs and local regulations need an architect’s review.") }
        }
    }
    if (showRooms) DwelloraSheet({ showRooms = false }) {
        Text("A little more room", style = MaterialTheme.typography.headlineMedium)
        Text("Choose up to 32 rooms in total.", style = MaterialTheme.typography.bodyMedium)
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            RoomType.additional.forEach { type ->
                CountControl(type.label, state.form.extraRooms[type] ?: 0, 0, 6, !state.saving) { count ->
                    viewModel.update { it.copy(extraRooms = it.extraRooms + (type to count)) }
                }
            }
        }
        PrimaryButton("Done", { showRooms = false }, Modifier.fillMaxWidth())
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Leave this draft?") },
        text = { Text("Your unsaved changes will be discarded.") },
        confirmButton = { TextButton(onClick = onBack) { Text("Discard") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Keep editing") } })
}

@Composable
private fun FormField(label: String, value: String, onChange: (String) -> Unit, error: String?,
    numeric: Boolean, hint: String, enabled: Boolean, modifier: Modifier = Modifier) {
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), enabled = enabled, label = { Text(label) },
        placeholder = { Text(hint) }, singleLine = true, isError = error != null,
        supportingText = error?.let { { Text(it) } }, shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text))
}

@Composable
fun CountControl(label: String, value: Int, min: Int, max: Int, enabled: Boolean = true, onChange: (Int) -> Unit) {
    val haptic = rememberHaptic()
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        OutlinedIconButton(onClick = { haptic(); onChange(value - 1) }, enabled = enabled && value > min,
            modifier = Modifier.size(48.dp)) { DwelloraIcon(Glyph.MINUS, description = "Remove one $label") }
        Text("$value", Modifier.widthIn(min = 30.dp), style = MaterialTheme.typography.titleLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        OutlinedIconButton(onClick = { haptic(); onChange(value + 1) }, enabled = enabled && value < max,
            modifier = Modifier.size(48.dp)) { DwelloraIcon(Glyph.ADD, description = "Add one $label") }
    }
}
