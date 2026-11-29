package com.dwellora.app.feature.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.designsystem.*
import kotlinx.coroutines.launch

@Composable
fun DwelloraSplash() {
    val motion = LocalMotion.current
    val progress = remember { Animatable(if (motion.reduced) 1f else 0f) }
    LaunchedEffect(motion.reduced) { progress.animateTo(1f, motion.spring()) }
    Surface(Modifier.fillMaxSize(), color = DwelloraColors.Forest, contentColor = DwelloraColors.Ivory) {
        Column(Modifier.safeDrawingPadding().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            ArchitecturalArt(Modifier.fillMaxWidth().widthIn(max = 380.dp).height(240.dp)
                .scale(0.95f + 0.05f * progress.value), progress.value, DwelloraColors.Sand)
            Text("dwellora", style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.graphicsLayer { alpha = progress.value })
            Spacer(Modifier.height(12.dp))
            Text("A little closer to home.", style = MaterialTheme.typography.bodyLarge, color = DwelloraColors.Sage)
        }
    }
}

private data class IntroPage(val number: String, val title: String, val body: String, val note: String)
private val Pages = listOf(
    IntroPage("01 / IMAGINE", "Every home begins\nwith a possibility.",
        "Bring your rooms, dimensions and ideas together in one thoughtful workspace.", "Your vision, given space."),
    IntroPage("02 / EXPLORE", "Step inside\nyour next chapter.",
        "Explore a live 3D concept. Orbit your rooms, get closer and see how your space fits together.", "Built with real-time 3D."),
    IntroPage("03 / MAKE IT YOURS", "Good foundations.\nBeautiful beginnings.",
        "Create and refine your house projects, saved on this device. Start small and build with intention.", "Offline. Personal. Yours."),
)

@Composable
fun OnboardingScreen(onComplete: () -> Unit, saving: Boolean) {
    val pager = rememberPagerState(pageCount = { Pages.size })
    val scope = rememberCoroutineScope()
    val reduced = LocalMotion.current.reduced
    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth > 700.dp
            Column(Modifier.fillMaxSize().widthIn(max = 1000.dp).align(Alignment.Center).padding(24.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("dwellora", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                    TextButton(onClick = onComplete, enabled = !saving) { Text("Skip intro") }
                }
                HorizontalPager(state = pager, modifier = Modifier.weight(1f), key = { it }) { index ->
                    val page = Pages[index]
                    if (wide) {
                        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            ArchitecturalArt(Modifier.weight(1f).height(340.dp), color = MaterialTheme.colorScheme.tertiary)
                            IntroCopy(page, Modifier.weight(1f))
                        }
                    } else {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                            ArchitecturalArt(Modifier.fillMaxWidth().height(220.dp),
                                color = MaterialTheme.colorScheme.tertiary)
                            IntroCopy(page)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    repeat(Pages.size) { index ->
                        Box(Modifier.padding(end = 6.dp).size(if (index == pager.currentPage) 10.dp else 6.dp)
                            .background(if (index == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape))
                    }
                    Spacer(Modifier.weight(1f))
                    PrimaryButton(if (pager.currentPage == Pages.lastIndex) "Create my space" else "Continue", {
                        if (pager.currentPage == Pages.lastIndex) onComplete()
                        else scope.launch {
                            if (reduced) pager.scrollToPage(pager.currentPage + 1) else pager.animateScrollToPage(pager.currentPage + 1)
                        }
                    }, busy = saving)
                }
                Spacer(Modifier.height(20.dp))
                Text("VISUAL HOME & CONSTRUCTION PLANNER", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun IntroCopy(page: IntroPage, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Eyebrow(page.number)
        Text(page.title, style = MaterialTheme.typography.displayMedium)
        Text(page.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(page.note, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
    }
}
