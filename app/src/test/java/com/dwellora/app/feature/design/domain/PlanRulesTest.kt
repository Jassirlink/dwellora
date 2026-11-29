package com.dwellora.app.feature.design.domain

import com.dwellora.app.feature.projects.domain.*
import org.junit.Assert.*
import org.junit.Test

class PlanRulesTest {
    private fun plan()=PlanDocument(plotWidth=12f,plotDepth=18f,floorCount=1,rooms=listOf(
        PlanRoom("r1","Bedroom",RoomType.BEDROOM,0,-2f,0f,4f,4f),
        PlanRoom("r2","Living",RoomType.LIVING,0,2f,0f,4f,4f)))
    @Test fun adjacentRoomsAreValidAndSharedWallsAreDeduplicated() {
        assertTrue(PlanRules.errors(plan()).isEmpty())
        val shared=WallGeometry.boxes(plan()).filter{it.width<0.2f && kotlin.math.abs(it.x)<0.001f}
        assertEquals(1,shared.size)
    }
    @Test fun overlappingRoomsAreRejected() {
        assertTrue(PlanRules.errors(plan().copy(rooms=plan().rooms.map{it.copy(x=0f)})).any{it.contains("overlap")})
    }
    @Test fun roomsOutsidePlotAreRejected() {
        assertTrue(PlanRules.errors(plan().copy(rooms=listOf(plan().rooms.first().copy(x=6f)))).any{it.contains("inside")})
    }
    @Test fun nanCoordinatesAreRejected() {
        assertFalse(PlanRules.errors(plan().copy(rooms=listOf(plan().rooms.first().copy(x=Float.NaN)))).isEmpty())
    }
    @Test fun openingMustFitItsWall() {
        assertFalse(PlanRules.errors(plan().copy(openings=listOf(PlanOpening("o","r1:N",0f)))).isEmpty())
    }
    @Test fun doorwayCutsThroughBothSidesOfASharedWall() {
        val p=plan().copy(openings=listOf(PlanOpening("door","r1:E",width=1f,height=2f)))
        PlanRules.requireValid(p)
        val shared=WallGeometry.boxes(p).filter{it.width<0.2f && kotlin.math.abs(it.x)<0.001f}
        assertEquals(3,shared.size)
        assertFalse(shared.any{it.y-it.height/2<1.99f && kotlin.math.abs(it.z)<0.49f})
    }
    @Test fun windowPreservesSillAndLintel() {
        val p=plan().copy(openings=listOf(PlanOpening("window","r1:N",width=1f,height=1f,sill=1f,kind=OpeningKind.WINDOW)))
        val middle=WallGeometry.boxes(p).filter{kotlin.math.abs(it.z+2f)<0.001f && kotlin.math.abs(it.x+2f)<0.001f}
        assertTrue(middle.any{kotlin.math.abs(it.height-1f)<0.001f})
        assertTrue(middle.any{kotlin.math.abs(it.height-0.8f)<0.001f})
    }
    @Test fun furnitureCannotBePlacedAcrossRoomBoundary() {
        val p=plan().copy(furniture=listOf(PlanFurniture("bed","r1",FurnitureKind.BED,-3.9f,0f)))
        assertFalse(PlanRules.errors(p).isEmpty())
    }
    @Test fun historyPreservesUndoAndRedoAndRejectsInvalidEdit() {
        val history=PlanHistory(plan())
        history.apply(plan().copy(wallFinish=WallFinish.SAND))
        history.undo();assertEquals(WallFinish.IVORY,history.current.wallFinish)
        history.redo();assertEquals(WallFinish.SAND,history.current.wallFinish)
        try {history.apply(plan().copy(plotWidth=Float.NaN));fail()}catch(_:IllegalArgumentException){}
        assertEquals(WallFinish.SAND,history.current.wallFinish)
    }
    @Test fun editingAfterUndoClearsRedo() {
        val history=PlanHistory(plan());history.apply(plan().copy(wallFinish=WallFinish.SAND));history.undo()
        history.apply(plan().copy(wallFinish=WallFinish.FOREST));assertFalse(history.canRedo)
    }
    @Test fun filenamesCannotEscapePrivateAssetDirectory() {
        assertFalse(PlanRules.safeAssetName("../secret.png"));assertFalse(PlanRules.safeAssetName("/tmp/x.jpg"))
        assertTrue(PlanRules.safeAssetName("abcd-123.jpg"))
    }
    @Test fun pointSnappingIsInMetres() {
        assertEquals(1.2f,PlanPoint(1.23f,0f).snapped().x,0.0001f)
    }
    @Test fun schemaRoundTripPreservesStableIdsAndOpenings() {
        val p=plan().copy(openings=listOf(PlanOpening("door","r1:E")))
        assertEquals(p,ProjectJson.decode<PlanDocument>(ProjectJson.encode(p)))
    }
    @Test fun sharedWallCannotHaveOverlappingOpenings() {
        val p=plan().copy(openings=listOf(PlanOpening("one","r1:E"),PlanOpening("two","r2:W")))
        assertTrue(PlanRules.errors(p).any{it.contains("overlap")})
    }
    @Test fun validNarrowBriefsAlwaysSeedEditableGeometry() {
        for(width in listOf(3.0,5.0,12.0,60.0,200.0))for(depth in listOf(3.0,5.0,12.0,60.0,200.0))for(floors in 1..6){
            val project=HouseProject("seed","Seed test",width,depth,minOf(width*depth*floors,128.0),floors,12,6,12,
                listOf(RoomRequirement(RoomType.LIVING,2)),0,0)
            if(ProjectValidator().validate(project).isEmpty())assertEquals(emptyList<String>(),PlanRules.errors(CreatePlanFromBrief()(project)))
        }
    }
}
