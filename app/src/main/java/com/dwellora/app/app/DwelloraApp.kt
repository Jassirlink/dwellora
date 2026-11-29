package com.dwellora.app.app

import android.app.Activity
import com.dwellora.app.MaintenanceTarget
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.core.preferences.UserPreferences
import com.dwellora.app.feature.assistant.presentation.AssistantScreen
import com.dwellora.app.feature.ar.ARScreen
import com.dwellora.app.feature.build.BuildScreen
import com.dwellora.app.feature.build.presentation.BuildWorkspaceScreen
import com.dwellora.app.feature.design.presentation.DesignScreen
import com.dwellora.app.feature.transfer.TransferViewModel
import com.dwellora.app.feature.transfer.ProjectReportDestination
import com.dwellora.app.feature.transfer.domain.ProjectExportKind
import com.dwellora.app.feature.explore.ExploreScreen
import com.dwellora.app.feature.home.HomeScreen
import com.dwellora.app.feature.onboarding.DwelloraSplash
import com.dwellora.app.feature.onboarding.OnboardingScreen
import com.dwellora.app.feature.planner.presentation.PlannerScreen
import com.dwellora.app.feature.planner.presentation.StudioScreen
import com.dwellora.app.feature.projects.presentation.*
import com.dwellora.app.feature.settings.SettingsScreen
import kotlinx.coroutines.delay

private data class Destination(val route: String, val label: String, val glyph: Glyph)
private val Destinations = listOf(
    Destination("home", "Home", Glyph.HOME), Destination("planner", "Planner", Glyph.PLAN),
    Destination("explore", "Explore", Glyph.EXPLORE), Destination("build", "Build", Glyph.BUILD),
    Destination("settings", "Settings", Glyph.SETTINGS),
)

@Composable
fun DwelloraApp(viewModel: AppViewModel = hiltViewModel(),maintenanceTarget:MaintenanceTarget?=null,onMaintenanceOpened:()->Unit={}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DwelloraTheme(state.preferences ?: UserPreferences()) {
        val reduced = LocalMotion.current.reduced
        var splashFinished by rememberSaveable { mutableStateOf(false) }
        val view = LocalView.current
        val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
        }
        LaunchedEffect(reduced) { if (!reduced) delay(850); splashFinished = true }
        val snackbar = remember { SnackbarHostState() }
        LaunchedEffect(state.error) {
            if (state.preferences != null) state.error?.let { snackbar.showSnackbar(it); viewModel.dismissError() }
        }
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                when {
                    state.loading || !splashFinished -> DwelloraSplash()
                    state.preferences == null -> Box(Modifier.safeDrawingPadding().align(Alignment.Center)) {
                        StatePanel("Your workspace needs a moment", state.error ?: "Preferences unavailable.", "Retry", viewModel::retry)
                    }
                    !state.preferences!!.onboardingComplete -> OnboardingScreen(viewModel::completeOnboarding, state.saving)
                    else -> Workspace(state.preferences!!, state.saving, viewModel,maintenanceTarget,onMaintenanceOpened)
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            }
        }
    }
}

@Composable
@OptIn(ExperimentalSharedTransitionApi::class)
private fun Workspace(preferences: UserPreferences, saving: Boolean, app: AppViewModel,maintenanceTarget:MaintenanceTarget?,onMaintenanceOpened:()->Unit) {
    val nav = rememberNavController()
    LaunchedEffect(maintenanceTarget?.request) {
        maintenanceTarget?.let{target->
            nav.navigate(target.projectId?.let{"construction/$it"}?:"build"){launchSingleTop=true}
            onMaintenanceOpened()
        }
    }
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route ?: "home"
    val inTabs = Destinations.any { it.route == current }
    val transfer:TransferViewModel=hiltViewModel()
    val transferState by transfer.state.collectAsStateWithLifecycle()
    val transferSnackbar=remember{SnackbarHostState()}
    var exportId by rememberSaveable{mutableStateOf<String?>(null)}
    var exportFiles by rememberSaveable{mutableStateOf<String?>(null)}
    var reportId by rememberSaveable{mutableStateOf<String?>(null)}
    var reportKind by rememberSaveable{mutableStateOf(ProjectExportKind.PLAN_PDF)}
    val reportPicker=rememberLauncherForActivityResult(ProjectReportDestination()){uri->if(uri!=null)reportId?.let{transfer.exportReport(it,uri,reportKind)}}
    val importPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->uri?.let(transfer::import)}
    val exportPicker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->if(uri!=null)exportId?.let{transfer.export(it,uri)}}
    LaunchedEffect(transferState.importedId,transferState.message){
        transferState.importedId?.let{nav.navigate("project/$it")}
        transferState.message?.let{transferSnackbar.showSnackbar(it)}
        transfer.consumed()
    }
    val projectViewModel: ProjectsViewModel = hiltViewModel()
    val projects by projectViewModel.state.collectAsStateWithLifecycle()
    val reduced = LocalMotion.current.reduced
    val haptic = rememberHaptic()
    val navigateTab: (String) -> Unit = { route ->
        haptic()
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true; restoreState = true
        }
    }
    val create: () -> Unit = { nav.navigate("editor/new") }
    val open: (String) -> Unit = { nav.navigate("project/$it") }
    SharedTransitionLayout {
    CompositionLocalProvider(LocalProjectTransitionScope provides this){
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= 840.dp && inTabs
        Scaffold(
            contentWindowInsets = WindowInsets(0,0,0,0),
            snackbarHost={SnackbarHost(transferSnackbar)},
            bottomBar = {
                if (inTabs && !rail) NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Destinations.forEach { destination ->
                        NavigationBarItem(selected = current == destination.route, onClick = { navigateTab(destination.route) },
                            icon = { DwelloraIcon(destination.glyph) }, label = { Text(destination.label) })
                    }
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (rail) NavigationRail(Modifier.fillMaxHeight(), containerColor = MaterialTheme.colorScheme.surface) {
                    Spacer(Modifier.height(24.dp))
                    DwelloraIcon(Glyph.HOME, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(48.dp))
                    Destinations.forEach { destination ->
                        NavigationRailItem(selected = current == destination.route, onClick = { navigateTab(destination.route) },
                            icon = { DwelloraIcon(destination.glyph) }, label = { Text(destination.label) })
                        Spacer(Modifier.height(16.dp))
                    }
                }
                NavHost(navController = nav, startDestination = "home",
                    modifier = Modifier.weight(1f).fillMaxHeight().then(if (inTabs) Modifier.statusBarsPadding() else Modifier),
                    enterTransition = { if (reduced) EnterTransition.None else fadeIn(tween(180)) },
                    exitTransition = { if (reduced) ExitTransition.None else fadeOut(tween(120)) },
                    popEnterTransition = { if (reduced) EnterTransition.None else fadeIn(tween(180)) },
                    popExitTransition = { if (reduced) ExitTransition.None else fadeOut(tween(120)) },
                ) {
                    composable("home") {
                        CompositionLocalProvider(LocalProjectAnimatedScope provides this){
                        HomeScreen(projects, create, open, { navigateTab("planner") },
                            { nav.navigate("studio/demo") }, projectViewModel::retry)
                        }
                    }
                    composable("planner") { CompositionLocalProvider(LocalProjectAnimatedScope provides this){PlannerScreen(projects, open, create, projectViewModel::retry, { importPicker.launch(arrayOf("application/zip","application/octet-stream")) }, transferState.busy)} }
                    composable("explore") { ExploreScreen { nav.navigate("studio/demo") } }
                    composable("build") { BuildScreen(projects, { nav.navigate("construction/$it") }, create, projectViewModel::retry) }
                    composable("settings") {
                        SettingsScreen(preferences, saving, app::setTheme, app::setReduceMotion, app::setHaptics,app::setMaintenanceNotifications,app::setAreaUnit)
                    }
                    composable("editor/{projectId}") { backStack ->
                        val editor: ProjectEditorViewModel = hiltViewModel(backStack)
                        ProjectEditorScreen(editor, { nav.popBackStack() }) { id ->
                            nav.popBackStack()
                            if (!editor.isEditing) nav.navigate("project/$id")
                        }
                    }
                    composable("project/{projectId}") { backStack ->
                        CompositionLocalProvider(LocalProjectAnimatedScope provides this){
                        ProjectDetailScreen(hiltViewModel(backStack), { nav.popBackStack() },
                            { nav.navigate("editor/$it") }, { nav.navigate("studio/$it") },
                            onDesign={nav.navigate("design/$it")},onBuild={nav.navigate("construction/$it")},
                            onExport={exportId=it;exportPicker.launch("Dwellora-backup.zip")},
                            onAssist={nav.navigate("assistant/$it")},onAR={nav.navigate("ar/$it")},transferBusy=transferState.busy,onExportFiles={exportFiles=it})
                        }
                    }
                    composable("design/{projectId}"){backStack->
                        val id=checkNotNull(backStack.arguments?.getString("projectId"))
                        DesignScreen(hiltViewModel(backStack),{nav.popBackStack()},
                            {nav.navigate("studio/$id")},{nav.navigate("assistant/$id")})
                    }
                    composable("ar/{projectId}"){backStack->
                        val id=checkNotNull(backStack.arguments?.getString("projectId"))
                        ARScreen(hiltViewModel(backStack),{nav.popBackStack()},{nav.navigate("studio/$id"){popUpTo("ar/$id"){inclusive=true}}})
                    }
                    composable("assistant/{projectId}"){backStack->
                        val id=checkNotNull(backStack.arguments?.getString("projectId"))
                        AssistantScreen(hiltViewModel(backStack),{nav.popBackStack()},{nav.navigate("design/$id")})
                    }
                    composable("construction/{projectId}"){backStack->
                        val id=checkNotNull(backStack.arguments?.getString("projectId"))
                        BuildWorkspaceScreen(hiltViewModel(backStack),{nav.popBackStack()},{nav.navigate("studio/$id")})
                    }
                    composable("studio/{projectId}") { backStack ->
                        val id=backStack.arguments?.getString("projectId")?:"demo"
                        StudioScreen(hiltViewModel(backStack),{nav.popBackStack()},
                            {nav.navigate("design/$id")},{nav.navigate("ar/$id")})
                    }
                }
            }
        }
    }
    }}
    exportFiles?.let{id->DwelloraSheet({exportFiles=null}){
        Text("Take your work with you",style=MaterialTheme.typography.headlineMedium)
        Text("Exports use the saved design and site records. Save editor changes first.")
        ProjectExportKind.entries.forEach{kind->OutlinedButton(onClick={reportId=id;reportKind=kind;exportFiles=null;reportPicker.launch(kind)},enabled=!transferState.busy,modifier=Modifier.fillMaxWidth()){Text(kind.title)}}
        Text("The OBJ contains schematic floors, walls with opening voids, and roofs in metres. Furniture, services and photos stay out of this structure export. Use a project ZIP backup to restore editable work.",style=MaterialTheme.typography.bodySmall)
    }}
}
