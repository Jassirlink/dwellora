package com.dwellora.app

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.pressBack
import androidx.work.WorkManager
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.HouseProject
import com.dwellora.app.validation.ValidationEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.UUID
import java.util.concurrent.TimeUnit

class AppNavigationTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    @Test fun productionActivityInjectsNavigatesSharesProjectTitleAndSchedulesOfflineCare()=runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val entry=EntryPointAccessors.fromApplication(context,ValidationEntryPoint::class.java)
        val projects=OfflineProjectRepository(entry.database().projectDao())
        val id="navigation-${UUID.randomUUID()}"
        val name="Navigation test ${id.takeLast(5)}"
        try {
            entry.preferences().completeOnboarding()
            val now=System.currentTimeMillis()
            projects.save(HouseProject(id,name,12.0,18.0,100.0,1,2,1,1,emptyList(),now,now))
            compose.waitUntil(15_000){compose.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithText(name).performScrollTo().performClick()
            compose.waitUntil(10_000){compose.onAllNodesWithText("A place for your next chapter.").fetchSemanticsNodes().isNotEmpty()}
            compose.waitForIdle()
            compose.onNodeWithText(name).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("project-details-list").performScrollToNode(hasText("Export drawings, reports & 3D structure"))
            compose.onNodeWithText("Export drawings, reports & 3D structure").performClick()
            compose.onNodeWithText("Floor plans · PDF").assertIsDisplayed()
            compose.onNodeWithText("3D structure · OBJ + MTL ZIP").assertIsDisplayed()
            pressBack()
            pressBack()
            compose.waitUntil(10_000){compose.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty()}
            assertEquals(1,WorkManager.getInstance(context).getWorkInfosForUniqueWork("workspace-daily-care").get(10,TimeUnit.SECONDS).size)
        }finally{projects.delete(id)}
    }
}
