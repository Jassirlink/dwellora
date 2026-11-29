package com.dwellora.app.feature.build.domain

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ConstructionRulesTest {
    @Test fun moneyUsesExactPaise() {
        assertEquals(12345L,ConstructionRules.moneyToPaise("123.45"))
        assertNull(ConstructionRules.moneyToPaise("1.001"));assertNull(ConstructionRules.moneyToPaise("-1"))
        assertNull(ConstructionRules.moneyToPaise("NaN"));assertNull(ConstructionRules.moneyToPaise("999999999999999999"))
    }
    @Test fun unrecordedWorkHasNoInventedProgress() {assertEquals(0f,ConstructionRules.progress(emptyList()))}
    @Test fun progressComesOnlyFromMatchingCompletedTasks() {
        val tasks=listOf(ConstructionTask("1","room","Walls",BuildCategory.STRUCTURE,true),
            ConstructionTask("2","room","Paint",BuildCategory.FINISHES),
            ConstructionTask("3","other","Wiring",BuildCategory.ELECTRICAL,true))
        assertEquals(0.5f,ConstructionRules.progress(tasks,"room"),0.001f)
    }
    @Test fun recurringReminderHandlesMonthEnds() {
        val item=MaintenanceItem("id","room","Check drains",LocalDate.of(2026,1,31).toEpochDay(),1)
        val next=ConstructionRules.nextMaintenance(item,LocalDate.of(2026,1,31))!!
        assertEquals(LocalDate.of(2026,2,28).toEpochDay(),next.dueEpochDay)
        assertNull(next.completedEpochDay);assertNotEquals(item.id,next.id)
    }
    @Test fun overdueRecurrenceStartsFromCompletionDate() {
        val item=MaintenanceItem("id","room","Service AC",LocalDate.of(2025,1,1).toEpochDay(),6)
        assertEquals(LocalDate.of(2027,5,29).toEpochDay(),ConstructionRules.nextMaintenance(item,LocalDate.of(2026,11,29))!!.dueEpochDay)
    }
}
