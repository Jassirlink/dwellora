package com.dwellora.app.feature.design.domain

import com.dwellora.app.feature.projects.domain.RoomType
import org.junit.Assert.*
import org.junit.Test

class PlanNavigationTest {
    private val plan=PlanDocument(plotWidth=12f,plotDepth=12f,floorCount=1,rooms=listOf(
        PlanRoom("left","Left",RoomType.BEDROOM,0,-2f,0f,4f,4f),
        PlanRoom("right","Right",RoomType.LIVING,0,2f,0f,4f,4f)))
    @Test fun wallsBlockMovement() {assertFalse(PlanNavigation.canMove(plan,0,PlanPoint(-0.3f,0f),PlanPoint(0.3f,0f)))}
    @Test fun doorwayAllowsMovementAcrossSharedWall() {
        val p=plan.copy(openings=listOf(PlanOpening("door","left:E",width=1f)))
        assertTrue(PlanNavigation.canMove(p,0,PlanPoint(-0.3f,0f),PlanPoint(0.3f,0f)))
    }
    @Test fun windowsCannotBeWalkedThrough() {
        val p=plan.copy(openings=listOf(PlanOpening("window","left:E",width=1f,kind=OpeningKind.WINDOW,sill=1f,height=1f)))
        assertFalse(PlanNavigation.canMove(p,0,PlanPoint(-0.3f,0f),PlanPoint(0.3f,0f)))
    }
    @Test fun largeStepsCannotTunnelThroughRooms() {assertFalse(PlanNavigation.canMove(plan,0,PlanPoint(-2f,0f),PlanPoint(2f,0f)))}
    @Test fun canApproachAndCrossDoorwayInShortSteps() {
        val p=plan.copy(openings=listOf(PlanOpening("door","left:E",width=1f)))
        assertTrue(PlanNavigation.canMove(p,0,PlanPoint(-0.3f,0f),PlanPoint(-0.02f,0f)))
        assertTrue(PlanNavigation.canMove(p,0,PlanPoint(-0.02f,0f),PlanPoint(0.26f,0f)))
    }
    @Test fun playerClearanceStopsApproachingSolidWall() {
        assertFalse(PlanNavigation.canMove(plan,0,PlanPoint(-0.3f,0f),PlanPoint(-0.02f,0f)))
    }
    @Test fun entryPointAvoidsFurnitureAndWallClearance() {
        val p=plan.copy(furniture=listOf(PlanFurniture("bed","left",FurnitureKind.BED,-2f,0f)))
        val spawn=PlanNavigation.spawn(p,"left")!!
        assertNotEquals(PlanPoint(-2f,0f),spawn)
        assertTrue(PlanNavigation.canMove(p,0,spawn,spawn))
    }
    @Test fun blockedRoomHasNoInventedEntryPoint() {
        val room=PlanRoom("tight","Tight",RoomType.BEDROOM,0,0f,0f,1.5f,2.1f)
        val p=plan.copy(rooms=listOf(room),furniture=listOf(PlanFurniture("bed","tight",FurnitureKind.BED,0f,0f)))
        assertNull(PlanNavigation.spawn(p,"tight"))
    }
}
