package com.dwellora.app.feature.design.domain

import com.dwellora.app.feature.projects.domain.RoomType
import org.junit.Assert.*
import org.junit.Test

class StairGeometryTest {
    private val lower=PlanRoom("low","Lower",RoomType.LIVING,0,0f,0f,8f,8f)
    private val upper=lower.copy(id="up",name="Upper",floor=1)
    private val stair=PlanStair("stairs","low","up",0f,0f)
    private val plan=PlanDocument(plotWidth=12f,plotDepth=12f,floorCount=2,rooms=listOf(lower,upper),staircases=listOf(stair))
    @Test fun realOpeningRemovesExactlyTheStairAreaFromTheSlab(){
        PlanRules.requireValid(plan)
        val area=StairGeometry.floorTriangles(plan,upper).sumOf{PolygonGeometry.area(it).toDouble()}
        assertEquals(64.0-3.8,area,.001)
        assertEquals(64.0,StairGeometry.floorTriangles(plan,lower).sumOf{PolygonGeometry.area(it).toDouble()},.001)
    }
    @Test fun holesAndTreadsBlockHorizontalWalkingButLandingsAreReachable(){
        assertFalse(PlanNavigation.canMove(plan,1,PlanPoint(.1f,0f),PlanPoint(0f,0f)))
        assertFalse(PlanNavigation.canMove(plan,0,PlanPoint(.1f,0f),PlanPoint(0f,0f)))
        val a=stair.landing(false);val b=stair.landing(true)
        assertTrue(PlanNavigation.canMove(plan,0,a,a));assertTrue(PlanNavigation.canMove(plan,1,b,b))
    }
    @Test fun rotationsPreserveOpeningAreaAndLandings(){
        val rotated=stair.copy(rotation=90)
        PlanRules.requireValid(plan.copy(staircases=listOf(rotated)))
        assertEquals(stair.width*stair.run,PolygonGeometry.area(rotated.footprint()),.001f)
        assertTrue(rotated.landing(true).x>2f);assertEquals(0f,rotated.landing(true).z,.001f)
    }
    @Test fun disconnectedFloorsOrOverlappingStairsAreRejected(){
        assertTrue(StairGeometry.errors(plan.copy(staircases=listOf(stair.copy(upperRoomId="missing")))) .isNotEmpty())
        assertTrue(StairGeometry.errors(plan.copy(staircases=listOf(stair,stair.copy(id="other")))).isNotEmpty())
    }
    @Test fun clippedTrianglesNeverCoverTheOpeningCentre(){
        assertTrue(StairGeometry.floorTriangles(plan,upper).none{PolygonGeometry.contains(it,PlanPoint(0f,0f),false)})
        assertEquals(plan,ProjectJson.decode<PlanDocument>(ProjectJson.encode(plan)))
    }
    @Test fun partitionsAndFurnitureCannotOccupyTheShaft(){
        val wall=PlanWall("crossing",0,PlanPoint(-3f,0f),PlanPoint(3f,0f))
        assertTrue(StairGeometry.errors(plan.copy(extraWalls=listOf(wall))).isNotEmpty())
        val item=PlanFurniture("obstruction",lower.id,FurnitureKind.TABLE,0f,0f)
        assertTrue(StairGeometry.errors(plan.copy(furniture=listOf(item))).isNotEmpty())
    }
    @Test fun narrowOpeningsCannotBeJumpedOrApproachedInsideTheWalkingRadius(){
        val narrow=plan.copy(staircases=listOf(stair.copy(width=.8f)))
        assertFalse(PlanNavigation.canMove(narrow,1,PlanPoint(-.53f,0f),PlanPoint(.53f,0f)))
        assertFalse(PlanNavigation.canMove(plan,1,PlanPoint(-.6f,0f),PlanPoint(-.57f,0f)))
        val landingWall=PlanWall("landing",1,PlanPoint(-3f,2.3f),PlanPoint(3f,2.3f))
        assertTrue(StairGeometry.errors(plan.copy(extraWalls=listOf(landingWall))).isNotEmpty())
    }
    @Test(timeout=1000) fun oversizedImportedArraysAreRejectedBeforeGeometryExpansion(){
        assertTrue(PlanRules.errors(plan.copy(rooms=List(100_000){lower})).isNotEmpty())
        assertTrue(StairGeometry.errors(plan.copy(staircases=List(100_000){stair})).isNotEmpty())
        assertTrue(PlanRules.errors(plan.copy(rooms=listOf(lower.copy(outline=List(100_000){PlanPoint(0f,0f)})))).isNotEmpty())
    }
}
