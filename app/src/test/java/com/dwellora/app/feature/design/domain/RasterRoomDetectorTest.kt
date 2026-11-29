package com.dwellora.app.feature.design.domain

import org.junit.Assert.*
import org.junit.Test

class RasterRoomDetectorTest {
    private val width=100;private val height=80
    private fun image()=IntArray(width*height){255}.also{p->
        for(x in 10..90){p[10*width+x]=0;p[70*width+x]=0}
        for(y in 10..70){p[y*width+10]=0;p[y*width+50]=0;p[y*width+90]=0}
    }
    @Test fun findsTwoEnclosedSpacesAndIgnoresOutside(){
        val rooms=RasterRoomDetector.detect(width,height,image(),bridgePixels=0)
        assertEquals(2,rooms.size);assertEquals(11,rooms[0].left);assertEquals(50,rooms[0].right)
        assertEquals(1f,rooms[0].boundaryFit,0f)
    }
    @Test fun controlledGapBridgingClosesADoorOpening(){
        val p=image();for(y in 35..39)p[y*width+50]=255
        assertEquals(1,RasterRoomDetector.detect(width,height,p,bridgePixels=0).size)
        assertEquals(2,RasterRoomDetector.detect(width,height,p,bridgePixels=5).size)
    }
    @Test fun openBoundaryIsNeverInventedAsARoom(){
        val p=image();for(y in 10..70)p[y*width+10]=255
        assertEquals(1,RasterRoomDetector.detect(width,height,p,bridgePixels=0).size)
    }
    @Test fun emptyAndDarkPagesYieldNoSuggestions(){
        assertTrue(RasterRoomDetector.detect(width,height,IntArray(width*height){255}).isEmpty())
        assertTrue(RasterRoomDetector.detect(width,height,IntArray(width*height)).isEmpty())
    }
    @Test fun rejectsUnboundedInputBeforeAllocation(){
        try{RasterRoomDetector.detect(513,10,IntArray(5130));fail()}catch(_:IllegalArgumentException){}
    }
    @Test fun calibratedImageRegistrationProducesWorldCoordinates(){
        val candidate=RasterRoomCandidate(10,10,50,70,1f)
        val reference=BlueprintReference("a.jpg",1000,800,.01f,PlanPoint(2f,3f),floor=1)
        val room=candidate.room("room","Living",reference,100,80)
        assertEquals(0f,room.x,.001f);assertEquals(3f,room.z,.001f)
        assertEquals(4f,room.width,.001f);assertEquals(6f,room.depth,.001f);assertEquals(1,room.floor)
    }
    @Test fun tinyTextBoxesDoNotBecomeRooms(){
        val p=image();for(x in 15..19){p[15*width+x]=0;p[19*width+x]=0};for(y in 15..19){p[y*width+15]=0;p[y*width+19]=0}
        assertEquals(2,RasterRoomDetector.detect(width,height,p,bridgePixels=0).size)
    }
    @Test fun registrationRotatesDetectedSpacesAroundTheImageCentre(){
        val candidate=RasterRoomCandidate(10,10,50,70,1f)
        val reference=BlueprintReference("a.jpg",1000,800,.01f,PlanPoint(2f,3f),floor=1,rotationDegrees=90f)
        val room=candidate.room("room","Living",reference,100,80)
        assertEquals(2f,room.x,.001f);assertEquals(1f,room.z,.001f)
        assertEquals(6f,room.width,.001f);assertEquals(4f,room.depth,.001f)
        assertTrue(room.outline.isEmpty())
        assertEquals(24f,candidate.room("r2","Living",reference.copy(rotationDegrees=45f),100,80).area,.01f)
    }
}
