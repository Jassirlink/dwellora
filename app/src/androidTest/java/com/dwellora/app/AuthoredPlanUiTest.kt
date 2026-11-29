package com.dwellora.app

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.core.designsystem.DwelloraTheme
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.core.preferences.UserPreferences
import com.dwellora.app.feature.build.data.OfflineWorkspaceRepository
import com.dwellora.app.feature.design.presentation.*
import com.dwellora.app.feature.projects.data.OfflineProjectRepository
import com.dwellora.app.feature.projects.domain.HouseProject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AuthoredPlanUiTest{
    @get:Rule val compose=createComposeRule()
    @Test fun drawsRoomUndoesRedoesAndSavesThroughRealRoomRepository()=runBlocking{
        val context=ApplicationProvider.getApplicationContext<Context>()
        val db=Room.inMemoryDatabaseBuilder(context,DwelloraDatabase::class.java).build()
        try{
            OfflineProjectRepository(db.projectDao()).save(HouseProject("design-ui","Canvas home",12.0,18.0,108.0,1,2,1,1,emptyList(),1,1))
            val repository=OfflineWorkspaceRepository(db,db.workspaceDao())
            val seed=repository.get("design-ui")!!.plan
            repository.savePlan("design-ui",seed.copy(rooms=emptyList()),0)
            val vm=DesignViewModel(SavedStateHandle(mapOf("projectId" to "design-ui")),repository,UserAssets(context))
            compose.setContent{DwelloraTheme(UserPreferences(reduceMotion=true,haptics=false)){
                DesignScreen(vm,{},{},{})
            }}
            compose.waitUntil(10_000){vm.state.value.plan!=null}
            compose.onNodeWithText("Room",useUnmergedTree=true).performClick()
            compose.onNodeWithTag("plan-canvas").performTouchInput{
                swipe(Offset(width*0.3f,height*0.35f),Offset(width*0.6f,height*0.65f),500)
            }
            compose.waitUntil(5000){vm.state.value.plan?.rooms?.size==1}
            assertTrue(vm.state.value.dirty)
            compose.onNodeWithText("Undo").performClick()
            compose.waitUntil(5000){vm.state.value.plan?.rooms?.isEmpty()==true}
            compose.onNodeWithText("Redo").performClick()
            compose.waitUntil(5000){vm.state.value.plan?.rooms?.size==1}
            compose.onNodeWithText("Save").performClick()
            compose.waitUntil(10_000){vm.state.value.saved}
            val saved=repository.get("design-ui")!!.plan
            assertEquals(1,saved.rooms.size);assertEquals(2L,saved.revision)
            assertTrue(saved.rooms.single().width>=0.8f)
        }finally{db.close()}
    }
}
