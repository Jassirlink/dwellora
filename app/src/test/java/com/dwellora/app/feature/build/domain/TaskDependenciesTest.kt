package com.dwellora.app.feature.build.domain
import org.junit.Assert.*
import org.junit.Test
class TaskDependenciesTest {
    private val a=ConstructionTask("a","room","Foundation",BuildCategory.FOUNDATION,startEpochDay=10,dueEpochDay=12)
    private val b=a.copy(id="b",title="Walls",dependsOn=listOf("a"),startEpochDay=11,dueEpochDay=13)
    @Test fun cyclesAndMissingTasksAreRejected(){for(rows in listOf(listOf(a.copy(dependsOn=listOf("b")),b),listOf(b))){try{TaskDependencies.requireValid(rows);fail()}catch(_:IllegalArgumentException){}}}
    @Test fun prerequisiteCompletionIsRequired(){try{TaskDependencies.requireValid(listOf(a,b.copy(done=true)));fail()}catch(_:IllegalArgumentException){};TaskDependencies.requireValid(listOf(a.copy(done=true),b.copy(done=true)))}
    @Test fun forecastPreservesDurationAfterPredecessorFinish(){val value=TaskDependencies.forecast(listOf(a,b),0);assertEquals(10L..12L,value["a"]);assertEquals(13L..15L,value["b"])}
    @Test fun blockedTasksBecomeAvailableAfterPrerequisiteCompletion(){assertEquals(listOf("a"),TaskDependencies.blockedBy(b,listOf(a,b)));assertTrue(TaskDependencies.blockedBy(b,listOf(a.copy(done=true),b)).isEmpty())}
    @Test fun completedWorkKeepsItsHistoricalDates(){val value=TaskDependencies.forecast(listOf(a.copy(done=true),b),20);assertEquals(10L..12L,value["a"]);assertEquals(20L..22L,value["b"])}
}
