package com.dwellora.app.feature.build.domain

import org.junit.Assert.*
import org.junit.Test

class MaintenanceReminderPolicyTest {
    private fun due(project:String,id:String,day:Long,completed:Long?=null)=MaintenanceDueRecord(project,MaintenanceItem(id,"room","Check seals",day,completedEpochDay=completed))
    @Test fun includesOverdueAndTodayButOmitsFutureAndCompleted(){
        val value=MaintenanceReminderPolicy.digest(listOf(due("a","1",9),due("a","2",10),due("a","3",11),due("a","4",8,9)),10,null)!!
        assertEquals(2,value.count);assertEquals("a",value.projectId)
    }
    @Test fun multipleProjectsOpenTheBuildList(){
        val value=MaintenanceReminderPolicy.digest(listOf(due("a","1",10),due("b","2",10)),10,9)!!
        assertEquals(2,value.projectCount);assertNull(value.projectId)
    }
    @Test fun neverRepeatsOnTheSameLocalDay(){assertNull(MaintenanceReminderPolicy.digest(listOf(due("a","1",10)),10,10))}
    @Test fun noDueItemsProducesNoNotification(){assertNull(MaintenanceReminderPolicy.digest(listOf(due("a","1",11)),10,null))}
    @Test fun clockOrTimezoneChangeCanRecoverOnAnotherDay(){assertNotNull(MaintenanceReminderPolicy.digest(listOf(due("a","1",8)),9,10))}
}
