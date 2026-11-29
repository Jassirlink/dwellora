package com.dwellora.app.feature.build.domain

import com.dwellora.app.feature.design.domain.ProjectJson
import org.junit.Assert.*
import org.junit.Test

class TaskScheduleTest {
    private val task=ConstructionTask("task","room","Build walls",BuildCategory.STRUCTURE)
    @Test fun progressReflectsEffortRatherThanTheNumberOfCheckboxes(){
        assertEquals(.25f,ConstructionRules.progress(listOf(task.copy(done=true,weight=1),task.copy(id="heavy",weight=3))),.0001f)
    }
    @Test fun roomProgressExcludesOtherRooms(){
        assertEquals(1f,ConstructionRules.progress(listOf(task.copy(done=true),task.copy(id="other",roomId="other",weight=100)),"room"),0f)
    }
    @Test fun reversedDatesCannotBeStored(){
        try{ConstructionRules.validateTask(task.copy(startEpochDay=100,dueEpochDay=99));fail()}catch(_:IllegalArgumentException){}
    }
    @Test fun zeroOrUnboundedWeightsAreRejected(){
        listOf(0,101).forEach{weight->try{ConstructionRules.validateTask(task.copy(weight=weight));fail()}catch(_:IllegalArgumentException){}}
    }
    @Test fun olderBackupsReceiveEqualEffortWeightsAndNoInventedDates(){
        val old="""{"id":"old","roomId":"room","title":"Old task","category":"STRUCTURE","done":true,"notes":""}"""
        val decoded=ProjectJson.decode<ConstructionTask>(old)
        assertEquals(1,decoded.weight);assertNull(decoded.startEpochDay);assertNull(decoded.dueEpochDay)
    }
}
