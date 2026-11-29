package com.dwellora.app.feature.assistant.domain

import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.domain.RoomType
import org.junit.Assert.*
import org.junit.Test

class LocalPlanningAssistantTest{
    private fun plan()=PlanDocument(plotWidth=12f,plotDepth=12f,floorCount=1,
        rooms=listOf(PlanRoom("bed","Bedroom",RoomType.BEDROOM,0,-2f,0f,4f,5f),
            PlanRoom("living","Living",RoomType.LIVING,0,2f,0f,4f,5f)))
    private val assistant=LocalPlanningAssistant()
    @Test fun recognizesSupportedIntentsAndFallsBackForUnknownWords(){
        assertEquals(PlanningIntent.FURNISH,assistant.classify("add bed sofa furniture"))
        assertEquals(PlanningIntent.WARM,assistant.classify("cozy warm wood oak"))
        assertEquals(PlanningIntent.COOL,assistant.classify("cool stone sage"))
        assertEquals(PlanningIntent.LAYOUT,assistant.classify("rebalance rearrange floor layout"))
        assertEquals(PlanningIntent.REVIEW,assistant.classify("xyzzy"))
    }
    @Test fun furnitureSuggestionsFitAndAreIdempotent(){
        val original=plan();val proposal=assistant.suggest(original,"",PlanningIntent.FURNISH).proposed!!
        assertEquals(2,proposal.furniture.size);assertTrue(PlanRules.errors(proposal).isEmpty())
        assertTrue(original.furniture.isEmpty());assertNull(assistant.suggest(proposal,"",PlanningIntent.FURNISH).proposed)
    }
    @Test fun existingFurnitureIsPreservedWithoutOverlaps(){
        val original=plan().copy(furniture=listOf(PlanFurniture("existing","bed",FurnitureKind.TABLE,-2f,-1.5f)))
        val proposal=assistant.suggest(original,"",PlanningIntent.FURNISH).proposed!!
        assertTrue(proposal.furniture.contains(original.furniture.single()))
        assertTrue(PlanRules.errors(proposal).isEmpty())
    }
    @Test fun layoutPreservesStableRoomsAndAreaAndPassesBounds(){
        val original=plan().copy(openings=listOf(PlanOpening("door","bed:E")))
        val proposed=assistant.suggest(original,"",PlanningIntent.LAYOUT).proposed!!
        assertEquals(original.rooms.map{it.id}.toSet(),proposed.rooms.map{it.id}.toSet())
        assertEquals(original.totalArea,proposed.totalArea,0.001f)
        assertTrue(proposed.openings.isEmpty());assertTrue(PlanRules.errors(proposed).isEmpty())
    }
    @Test fun paletteChangesOnlyFinishes(){
        val original=plan()
        val proposed=assistant.suggest(original,"",PlanningIntent.COOL).proposed!!
        assertEquals(original.rooms.map{it.copy(finish=FloorFinish.STONE)},proposed.rooms)
        assertEquals(original.plotWidth,proposed.plotWidth)
    }
    @Test fun reviewNeverMutatesThePlan(){
        val original=plan();val result=assistant.suggest(original,"inspect my plan")
        assertNull(result.proposed);assertTrue(result.notes.any{it.contains("door")})
    }
}
