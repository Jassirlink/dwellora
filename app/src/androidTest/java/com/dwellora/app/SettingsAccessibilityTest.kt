package com.dwellora.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.dwellora.app.core.designsystem.DwelloraTheme
import com.dwellora.app.core.preferences.UserPreferences
import com.dwellora.app.feature.settings.SettingsScreen
import org.junit.Rule
import org.junit.Test

class SettingsAccessibilityTest {
    @get:Rule val compose=createComposeRule()
    @Test fun preferencesAndOfflineNoticesRemainReachableAtTwoHundredPercentFonts(){
        compose.setContent {
            val density=LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density,2f)) {
                val preferences=UserPreferences(reduceMotion=true,haptics=false)
                DwelloraTheme(preferences){SettingsScreen(preferences,false,{},{},{})}
            }
        }
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Maintenance notifications"))
        compose.onNodeWithText("Maintenance notifications").assertIsDisplayed()
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Third-party licences & notices"))
        compose.onNodeWithText("Third-party licences & notices").performClick()
        compose.onNodeWithText("Third-party notices").assertIsDisplayed()
        compose.onNodeWithText("Done").assertIsDisplayed().performClick()
    }
}
