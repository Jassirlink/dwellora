package com.dwellora.app

import android.Manifest
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.core.content.ContextCompat
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.core.designsystem.DwelloraTheme
import com.dwellora.app.core.preferences.UserPreferences
import com.dwellora.app.feature.ar.ARScreen
import com.dwellora.app.feature.build.data.OfflineWorkspaceRepository
import com.dwellora.app.feature.ar.ARViewModel
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.HouseProject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ARIntroUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun openingArIntroductionDoesNotRequestCamera()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val permission=ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)
        val db=Room.inMemoryDatabaseBuilder(context,DwelloraDatabase::class.java).build()
        try {
            OfflineProjectRepository(db.projectDao()).save(HouseProject("ar-intro","AR home",12.0,18.0,108.0,1,2,1,1,emptyList(),1,1))
            val vm=ARViewModel(SavedStateHandle(mapOf("projectId" to "ar-intro")),OfflineWorkspaceRepository(db,db.workspaceDao()),UserAssets(context))
            compose.setContent { DwelloraTheme(UserPreferences(reduceMotion=true,haptics=false)) { ARScreen(vm,{},{}) } }
            compose.waitUntil(10_000){!vm.state.value.loading}
            compose.onNodeWithText("Start AR and enable camera").performScrollTo().assertIsDisplayed()
            assertEquals(permission,ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA))
        } finally { db.close() }
    }
}
