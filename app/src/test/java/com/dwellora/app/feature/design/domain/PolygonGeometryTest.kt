package com.dwellora.app.feature.design.domain

import com.dwellora.app.feature.projects.domain.RoomType
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class PolygonGeometryTest{
    private val l=listOf(PlanPoint(-3f,-3f),PlanPoint(3f,-3f),PlanPoint(3f,-1f),PlanPoint(-1f,-1f),PlanPoint(-1f,3f),PlanPoint(-3f,3f))
    private fun room(points:List<PlanPoint> = l)=PolygonGeometry.fromWorldPoints("poly","L room",RoomType.LIVING,0,points)
    private fun plan(room:PlanRoom=room())=PlanDocument(plotWidth=20f,plotDepth=20f,floorCount=2,rooms=listOf(room))
    @Test fun concaveAreaAndContainmentRespectTheNotch(){
        val room=room();assertEquals(20f,room.area,0.001f)
        assertTrue(room.contains(PlanPoint(-2f,2f)));assertFalse(room.contains(PlanPoint(2f,2f)))
        assertTrue(PlanRules.errors(plan()).isEmpty())
    }
    @Test fun triangulationPreservesAreaAndWorksInBothDirections(){
        for(points in listOf(l,l.reversed())){
            val indices=PolygonGeometry.triangulate(points)
            assertEquals((points.size-2)*3,indices.size)
            val area=indices.chunked(3).sumOf{abs(PolygonGeometry.cross(points[it[0]],points[it[1]],points[it[2]])).toDouble()/2}
            assertEquals(20.0,area,0.001)
        }
    }
    @Test fun bowTieAndRepeatedCornersAreRejected(){
        assertFalse(PolygonGeometry.isSimple(listOf(PlanPoint(-2f,-2f),PlanPoint(2f,2f),PlanPoint(2f,-2f),PlanPoint(-2f,2f))))
        assertFalse(PolygonGeometry.isSimple(l+listOf(l[1])))
    }
    @Test fun sharedEdgesAreNotAreaOverlaps(){
        val a=listOf(PlanPoint(-2f,-2f),PlanPoint(0f,-2f),PlanPoint(0f,2f),PlanPoint(-2f,2f))
        val b=listOf(PlanPoint(0f,-2f),PlanPoint(2f,-2f),PlanPoint(2f,2f),PlanPoint(0f,2f))
        assertFalse(PolygonGeometry.overlaps(a,b));assertTrue(PolygonGeometry.overlaps(a,a))
    }
    @Test fun roomCanFitInsideConcaveNotchWithoutBoundingBoxFalsePositive(){
        val inNotch=PlanRoom("notch","Notch",RoomType.STUDY,0,1f,1f,4f,4f)
        assertTrue(PlanRules.errors(plan().copy(rooms=listOf(room(),inNotch))).isEmpty())
    }
    @Test fun furnitureMustFitTheActualPolygon(){
        assertFalse(PolygonGeometry.footprintFits(room(),1f,1f,1f,1f))
        assertTrue(PolygonGeometry.footprintFits(room(),-2f,1f,1f,1f))
    }
    @Test fun interiorPointAlwaysBelongsToConcaveRoom(){assertTrue(room().contains(room().interiorPoint()))}
    @Test fun normalizedOutlineMovesAndResizesWithRoomBounds(){
        val original=room();val moved=original.copy(x=2f,z=2f,width=12f)
        assertEquals(original.area*2,moved.area,0.001f)
        assertTrue(moved.contains(PlanPoint(-2f,4f)));assertFalse(moved.contains(PlanPoint(6f,4f)))
    }
    @Test fun angledWallsAndOpeningVoidHaveValidGeometry(){
        val r=room(listOf(PlanPoint(-3f,-2f),PlanPoint(3f,-2f),PlanPoint(1f,3f)))
        val p=plan(r).copy(openings=listOf(PlanOpening("door","poly:P1",width=0.9f)))
        assertTrue(PlanRules.errors(p).isEmpty())
        val boxes=WallGeometry.boxes(p)
        assertTrue(boxes.any{abs(it.yaw)>1f});assertTrue(boxes.all{it.width>0 && it.height>0 && it.depth>0})
    }
    @Test fun matchingDiagonalOpeningsAreRejectedAsOverlapping(){
        val p=plan().copy(extraWalls=listOf(PlanWall("diagonal",0,PlanPoint(4f,0f),PlanPoint(7f,3f))),
            openings=listOf(PlanOpening("a","diagonal"),PlanOpening("b","diagonal")))
        assertTrue(PlanRules.errors(p).any{it.contains("overlap")})
    }
    @Test fun roofChoicesRespectRoomTopology(){
        assertFalse(PlanRules.errors(plan(room().copy(roofStyle=RoofStyle.GABLE))).isEmpty())
        assertFalse(PlanRules.errors(plan(room().copy(roofStyle=RoofStyle.HIP))).isEmpty())
        val convex=room(listOf(PlanPoint(-3f,-2f),PlanPoint(3f,-2f),PlanPoint(0f,3f)))
        assertTrue(PlanRules.errors(plan(convex.copy(roofStyle=RoofStyle.HIP))).isEmpty())
    }
    @Test fun blueprintsRemainIndependentPerFloor(){
        val a=BlueprintReference("a.jpg",100,100,0.1f)
        val b=BlueprintReference("b.jpg",100,100,0.2f)
        val p=plan().withBlueprint(0,a).withBlueprint(1,b)
        assertEquals("a.jpg",p.blueprintFor(0)!!.fileName);assertEquals("b.jpg",p.blueprintFor(1)!!.fileName)
        assertEquals(2,p.allBlueprints().size);assertTrue(PlanRules.errors(p).isEmpty())
        assertNull(p.withBlueprint(0,null).blueprintFor(0))
    }
    @Test fun oldSingleBlueprintAndSchemaOneStillDecode(){
        val json="""{"schemaVersion":1,"plotWidth":12.0,"plotDepth":18.0,"floorCount":1,"rooms":[],"blueprint":{"fileName":"old.jpg","pixelWidth":100,"pixelHeight":100,"metresPerPixel":0.1}}"""
        val p=ProjectJson.decode<PlanDocument>(json)
        assertEquals("old.jpg",p.blueprintFor(0)!!.fileName);assertTrue(PlanRules.errors(p).isEmpty())
    }
    @Test fun furnitureBlocksWalkingAndCollisionSlidesAlongWalls(){
        val p=PlanDocument(plotWidth=12f,plotDepth=12f,floorCount=1,rooms=listOf(PlanRoom("r","Room",RoomType.LIVING,0,0f,0f,8f,8f)),
            furniture=listOf(PlanFurniture("bed","r",FurnitureKind.BED,0f,0f)))
        assertFalse(PlanNavigation.canMove(p,0,PlanPoint(-1.1f,0f),PlanPoint(-0.7f,0f)))
        assertEquals(PlanPoint(-1.1f,0.1f),PlanNavigation.move(p,0,PlanPoint(-1.1f,0f),0.4f,0.1f))
    }
    @Test fun normalizedOutlineCannotUnderstateItsActualDimensions(){
        val r=room()
        val malformed=r.copy(outline=r.outline.map{PlanPoint(it.x*.2f,it.z*.2f)})
        assertFalse(PlanRules.errors(plan(malformed)).isEmpty())
    }
    @Test fun legacyAndPerFloorReferencesCannotCompeteForTheSameFloor(){
        val image=BlueprintReference("a.jpg",100,100,.1f)
        val p=plan().copy(blueprint=image,blueprints=listOf(image.copy(fileName="b.jpg")))
        assertFalse(PlanRules.errors(p).isEmpty())
    }
}
