package com.dwellora.app

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.dwellora.app.core.designsystem.DwelloraTheme
import com.dwellora.app.core.preferences.UserPreferences
import com.dwellora.app.feature.planner.presentation.WalkJoystick
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class WalkJoystickTest {
    @get:Rule val compose=createComposeRule()
    @Test fun movementStickClampsItsSpeedAndStopsOnRelease(){
        var latest=Offset.Zero
        compose.setContent{
            var value by remember{mutableStateOf(Offset.Zero)}
            DwelloraTheme(UserPreferences()){WalkJoystick(value,{value=it;latest=it})}
        }
        compose.onNodeWithTag("walk-joystick").performTouchInput{down(center);moveTo(center+Offset(0f,-height.toFloat()),100)}
        compose.runOnIdle{assertTrue(latest.y<-.9f);assertTrue(latest.getDistance()<=1.001f)}
        compose.onNodeWithTag("walk-joystick").performTouchInput{up()}
        compose.runOnIdle{assertEquals(Offset.Zero,latest)}
    }
}
