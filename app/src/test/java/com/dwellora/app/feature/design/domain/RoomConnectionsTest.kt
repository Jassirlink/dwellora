package com.dwellora.app.feature.design.domain

import com.dwellora.app.feature.projects.domain.RoomType
import org.junit.Assert.*
import org.junit.Test

class RoomConnectionsTest {
    private val left=PlanRoom("left","Left",RoomType.BEDROOM,0,-2f,0f,4f,4f)
    private val right=PlanRoom("right","Right",RoomType.LIVING,0,2f,0f,4f,4f)
    private val plan=PlanDocument(plotWidth=12f,plotDepth=12f,floorCount=1,rooms=listOf(left,right))
    @Test fun oneSharedDoorServesBothRoomsAndCanBeWalkedThrough(){
        val proposed=RoomConnections.suggestDoors(plan)
        PlanRules.requireValid(proposed)
        val door=proposed.openings.single()
        assertTrue(RoomConnections.doorServesRoom(proposed,door,"left"))
        assertTrue(RoomConnections.doorServesRoom(proposed,door,"right"))
        assertEquals(1,RoomConnections.connectedGroups(proposed,0).size)
        assertTrue(PlanNavigation.canMove(proposed,0,PlanPoint(-.2f,0f),PlanPoint(.2f,0f)))
    }
    @Test fun existingConnectionsAreNeverDuplicated(){
        val once=RoomConnections.suggestDoors(plan)
        assertEquals(once,RoomConnections.suggestDoors(once))
    }
    @Test fun disconnectedRoomsDoNotReceiveAnInventedDoorAcrossEmptySpace(){
        val apart=plan.copy(rooms=listOf(left.copy(x=-3f),right.copy(x=3f)))
        assertEquals(apart,RoomConnections.suggestDoors(apart))
        assertEquals(2,RoomConnections.connectedGroups(apart,0).size)
    }
    @Test fun fullyOccupiedSharedBoundaryDoesNotDestroyAWindow(){
        val window=PlanOpening("window","left:E",width=3.8f,height=1f,sill=.9f,kind=OpeningKind.WINDOW)
        val p=plan.copy(openings=listOf(window))
        assertEquals(p,RoomConnections.suggestDoors(p))
    }
    @Test fun polygonDiagonalCanReceiveARealDoorway(){
        val a=PolygonGeometry.fromWorldPoints("a","Triangle A",RoomType.LIVING,0,listOf(PlanPoint(-3f,-3f),PlanPoint(3f,-3f),PlanPoint(3f,3f)))
        val b=PolygonGeometry.fromWorldPoints("b","Triangle B",RoomType.LIVING,0,listOf(PlanPoint(-3f,-3f),PlanPoint(3f,3f),PlanPoint(-3f,3f)))
        val p=RoomConnections.suggestDoors(plan.copy(rooms=listOf(a,b)))
        assertEquals(1,p.openings.size);PlanRules.requireValid(p)
        assertEquals(1,RoomConnections.connectedGroups(p,0).size)
        assertTrue(PlanNavigation.canMove(p,0,PlanPoint(.2f,-.2f),PlanPoint(-.2f,.2f)))
    }
    @Test fun furniturePlacementLeavesTheDoorApproachClear(){
        val p=plan.copy(rooms=listOf(left),openings=listOf(PlanOpening("door","left:N",width=.9f)))
        val bed=FurniturePlacement.firstFit(p,"left",FurnitureKind.BED)!!
        assertFalse(FurniturePlacement.blocksDoor(p,bed,p.openings.single()))
        assertTrue(PolygonGeometry.footprintFits(left,bed.x,bed.z,if(bed.rotation==0)bed.kind.width else bed.kind.depth,if(bed.rotation==0)bed.kind.depth else bed.kind.width))
    }
}
