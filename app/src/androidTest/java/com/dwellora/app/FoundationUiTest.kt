package com.dwellora.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.dwellora.app.core.designsystem.DwelloraTheme
import com.dwellora.app.core.preferences.UserPreferences
import com.dwellora.app.feature.home.HomeScreen
import com.dwellora.app.feature.projects.presentation.ProjectsUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FoundationUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun emptyDashboardHasAnActionableCreateFlow() {
        var created = false
        compose.setContent {
            DwelloraTheme(UserPreferences(reduceMotion = true)) {
                HomeScreen(ProjectsUiState(loading = false), { created = true }, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("New house project").performClick()
        assertTrue(created)
    }
    @Test fun dashboardFailureOffersRetry() {
        var retried = false
        compose.setContent {
            DwelloraTheme(UserPreferences(reduceMotion = true)) {
                HomeScreen(ProjectsUiState(loading = false, error = "Storage unavailable"), {}, {}, {}, {}, { retried = true })
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Retry"))
        compose.onNodeWithText("Retry").performClick()
        assertTrue(retried)
    }
}
