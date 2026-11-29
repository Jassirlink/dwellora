package com.dwellora.app

import android.app.Activity
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.dwellora.app.core.designsystem.DwelloraTheme
import com.dwellora.app.core.preferences.UserPreferences
import com.dwellora.app.feature.planner.domain.GenerateConceptLayout
import com.dwellora.app.feature.planner.presentation.PlanScene
import com.dwellora.app.feature.planner.presentation.SceneSettings
import com.dwellora.app.feature.design.domain.CreatePlanFromBrief
import com.dwellora.app.feature.planner.presentation.StudioCameraPose
import com.dwellora.app.feature.projects.domain.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicBoolean
import com.dwellora.app.feature.design.domain.*
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Exercises the real Filament viewport: no model, engine or gesture substitutes. */
class StudioRenderingTest {
    @get:Rule val compose = createComposeRule()

    private fun radius(pose: StudioCameraPose) = sqrt(pose.x * pose.x + pose.y * pose.y + pose.z * pose.z)

    @Test fun rendersOrbitsZoomsPicksResetsAndRecreates() {
        val project = HouseProject("render-test", "Spatial study", 12.0, 18.0, 108.0, 1, 2, 1, 1,
            listOf(RoomRequirement(RoomType.LIVING, 1)), 0, 0)
        val layout = CreatePlanFromBrief()(project)
        val frame = AtomicBoolean(false)
        val pose = AtomicReference<StudioCameraPose?>(null)
        val selection = AtomicReference<String?>(null)
        val selected = mutableStateOf<String?>(null)
        val reset = mutableIntStateOf(0)
        val visible = mutableStateOf(true)
        val activity=AtomicReference<Activity?>()
        compose.setContent {
            activity.set(requireNotNull(LocalActivity.current))
            DwelloraTheme(UserPreferences(reduceMotion = true, haptics = false)) {
                if (visible.value) PlanScene(layout, 0, selected.value, reset.intValue,
                    onSelect = { selection.set(it); selected.value = it },
                    onFirstFrame = { frame.set(true) },
                    modifier = Modifier.fillMaxSize().testTag("live-scene"),
                    onCameraChanged = { pose.set(it) })
            }
        }
        compose.waitUntil(30_000) { frame.get() && pose.get() != null }
        assertNativePixels(requireNotNull(activity.get()))
        val initial = requireNotNull(pose.get())

        compose.onNodeWithTag("live-scene").performTouchInput {
            swipe(Offset(width * 0.3f, height * 0.5f), Offset(width * 0.7f, height * 0.5f), 600)
        }
        compose.waitUntil(10_000) {
            val current = pose.get() ?: return@waitUntil false
            abs(current.x - initial.x) + abs(current.z - initial.z) > 0.1f
        }
        val beforeZoom = radius(requireNotNull(pose.get()))
        compose.onNodeWithTag("live-scene").performTouchInput {
            pinch(Offset(width * 0.4f, height * 0.5f), Offset(width * 0.6f, height * 0.5f),
                Offset(width * 0.2f, height * 0.5f), Offset(width * 0.8f, height * 0.5f), 600)
        }
        compose.waitUntil(10_000) { pose.get()?.let { abs(radius(it) - beforeZoom) > 0.1f } == true }

        compose.runOnIdle { reset.intValue++ }
        compose.waitUntil(10_000) { pose.get()?.let { abs(radius(it) - radius(initial)) < 0.1f } == true }
        compose.onNodeWithTag("live-scene").performTouchInput { click(center) }
        compose.waitUntil(10_000) { selection.get() != null }
        assertTrue(layout.rooms.any { it.id == selection.get() })

        // Leaving and returning creates a fresh engine and must present another real GPU frame.
        compose.runOnIdle { visible.value = false }
        compose.onNodeWithTag("live-scene").assertDoesNotExist()
        frame.set(false)
        compose.runOnIdle { visible.value = true }
        compose.waitUntil(30_000) { frame.get() }
        compose.onNodeWithTag("live-scene").assertExists()
    }
    @Test fun advancedLayersAndEyeHeightCameraRenderWithSharedGeometry(){
        val brief=HouseProject("layers","Layered home",12.0,18.0,160.0,2,2,1,1,
            listOf(RoomRequirement(RoomType.LIVING,1)),0,0)
        val seed=CreatePlanFromBrief()(brief)
        val room=seed.rooms.first()
        val plan=seed.copy(
            furniture=listOf(PlanFurniture("plant",room.id,FurnitureKind.PLANT,room.x,room.z)),
            openings=listOf(PlanOpening("window","${room.id}:N",width=0.8f,height=1f,sill=1f,kind=OpeningKind.WINDOW)),
            services=listOf(ServiceRun("wire",room.floor,ServiceKind.ELECTRICAL,PlanPoint(room.x-0.3f,room.z),PlanPoint(room.x+0.3f,room.z))))
        PlanRules.requireValid(plan)
        val settings=mutableStateOf(SceneSettings())
        val walk=mutableStateOf<PlanPoint?>(null)
        val floor=mutableIntStateOf(0)
        val frames=AtomicInteger(0)
        val pose=AtomicReference<StudioCameraPose?>()
        val activity=AtomicReference<Activity?>()
        compose.setContent{
            activity.set(requireNotNull(LocalActivity.current))
            DwelloraTheme(UserPreferences(reduceMotion=true,haptics=false)){
                PlanScene(plan,floor.intValue,null,0,{},{},settings=settings.value,
                    progress=mapOf(room.id to 0.5f),budget=mapOf(room.id to 1.2f),walkPosition=walk.value,
                    onCameraChanged={pose.set(it);frames.incrementAndGet()})
            }
        }
        compose.waitUntil(30_000){frames.get()>0}
        val before=frames.get()
        compose.runOnIdle{settings.value=SceneSettings(allFloors=true,cutaway=false,roofRemoval=0f,
            explode=1f,night=1f,electrical=true,plumbing=true,heat=com.dwellora.app.feature.planner.presentation.HeatLayer.PROGRESS)}
        compose.waitUntil(10_000){frames.get()>before}
        assertNativePixels(requireNotNull(activity.get()))
        val upstairs=plan.rooms.first{it.floor==1}
        compose.runOnIdle{
            settings.value=SceneSettings(cutaway=false)
            floor.intValue=1
            walk.value=PlanPoint(upstairs.x,upstairs.z)
        }
        compose.waitUntil(10_000){pose.get()?.let{kotlin.math.abs(it.y-4.6f)<0.1f}==true}
    }
    @Test fun polygonRoomsAndPitchedRoofsPresentNativePixels(){
        val polygon=PolygonGeometry.fromWorldPoints("poly","L-shaped home",RoomType.LIVING,0,
            listOf(PlanPoint(-6f,-3f),PlanPoint(-1f,-3f),PlanPoint(-1f,-1f),PlanPoint(-3f,-1f),PlanPoint(-3f,3f),PlanPoint(-6f,3f)))
        val triangle=PolygonGeometry.fromWorldPoints("hip","Hip roof",RoomType.STUDY,0,
            listOf(PlanPoint(2f,5f),PlanPoint(6f,5f),PlanPoint(4f,8f))).copy(roofStyle=RoofStyle.HIP)
        val plan=PlanDocument(plotWidth=20f,plotDepth=20f,floorCount=1,rooms=listOf(polygon,
            PlanRoom("gable","Gable",RoomType.BEDROOM,0,3f,0f,3f,5f,roofStyle=RoofStyle.GABLE),triangle),
            openings=listOf(PlanOpening("angled-window","hip:P1",width=0.8f,height=1f,sill=0.9f,kind=OpeningKind.WINDOW)))
        PlanRules.requireValid(plan)
        val frame=AtomicBoolean(false);val activity=AtomicReference<Activity?>()
        compose.setContent{
            activity.set(requireNotNull(LocalActivity.current))
            DwelloraTheme(UserPreferences(reduceMotion=true,haptics=false)){
                PlanScene(plan,0,null,0,{},{frame.set(true)},settings=SceneSettings(cutaway=false,roofRemoval=0f))
            }
        }
        compose.waitUntil(30_000){frame.get()};assertNativePixels(requireNotNull(activity.get()))
    }
    @Test fun stairOpeningsRenderAtBothFloorsAndCameraAcceptsIntermediateHeight(){
        val low=PlanRoom("lo","Lower",RoomType.LIVING,0,0f,0f,8f,8f)
        val plan=PlanDocument(plotWidth=12f,plotDepth=12f,floorCount=2,rooms=listOf(low,low.copy(id="hi",floor=1)),staircases=listOf(PlanStair("stair","lo","hi",0f,0f)))
        PlanRules.requireValid(plan)
        val ready=AtomicBoolean(false);val activity=AtomicReference<Activity?>();val pose=AtomicReference<StudioCameraPose?>()
        compose.setContent{activity.set(requireNotNull(LocalActivity.current));DwelloraTheme(UserPreferences(reduceMotion=true)){
            PlanScene(plan,0,null,0,{},{ready.set(true)},settings=SceneSettings(allFloors=true,solar=SolarStudy(8.9,76.6,20000,330).position(720f)),walkPosition=PlanPoint(0f,0f),walkEyeHeight=3.1f,onCameraChanged={pose.set(it)})
        }}
        compose.waitUntil(30_000){ready.get()};assertNativePixels(requireNotNull(activity.get()))
        assertEquals(3.1f,pose.get()!!.y,.05f)
    }
    private fun assertNativePixels(activity:Activity){
        fun surface(view:View):SurfaceView?{
            if(view is SurfaceView)return view
            if(view is ViewGroup)for(index in 0 until view.childCount){surface(view.getChildAt(index))?.let{return it}}
            return null
        }
        var viewport:SurfaceView?=null
        compose.runOnIdle{viewport=surface(activity.window.decorView)}
        val view=requireNotNull(viewport){"No real rendering SurfaceView exists"}
        val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
        try{
            var copied=false
            compose.waitUntil(15_000){
                val done=CountDownLatch(1);val result=AtomicInteger(-1)
                PixelCopy.request(view,bitmap,{result.set(it);done.countDown()},Handler(Looper.getMainLooper()))
                done.await(3,TimeUnit.SECONDS)
                copied=result.get()==PixelCopy.SUCCESS
                copied
            }
            assertTrue("GPU surface must present copyable pixels",copied)
            val colors=mutableSetOf<Int>()
            for(y in 0 until bitmap.height step 13)for(x in 0 until bitmap.width step 13)colors+=bitmap.getPixel(x,y)
            assertTrue("The live GPU surface must contain shaded geometry, not a blank frame",colors.size>12)
        }finally{bitmap.recycle()}
    }
}
