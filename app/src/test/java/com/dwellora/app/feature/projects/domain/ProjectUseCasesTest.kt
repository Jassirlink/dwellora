package com.dwellora.app.feature.projects.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ProjectUseCasesTest {
    private class FakeRepository : ProjectRepository {
        val values = MutableStateFlow<List<HouseProject>>(emptyList())
        var writes = 0
        var failWrites = false
        override fun observeProjects(): Flow<List<HouseProject>> = values
        override fun observeProject(id: String) = values.map { it.firstOrNull { p -> p.id == id } }
        override suspend fun getProject(id: String) = values.value.firstOrNull { it.id == id }
        override suspend fun save(project: HouseProject) {
            if (failWrites) throw java.io.IOException("disk")
            writes++
            values.value = values.value.filterNot { it.id == project.id } + project
        }
        override suspend fun delete(id: String) { values.value = values.value.filterNot { it.id == id } }
    }
    @Test fun saveNormalizesNameBeforePersistence() = runBlocking {
        val repository = FakeRepository()
        SaveProject(repository)(projectFixture().copy(name = "  Our home  "))
        assertEquals("Our home", repository.values.value.single().name)
        assertEquals(1, repository.writes)
    }
    @Test fun invalidBriefNeverReachesStorage() = runBlocking {
        val repository = FakeRepository()
        try {
            SaveProject(repository)(projectFixture().copy(builtUpAreaSqm = Double.NaN))
            fail("Expected InvalidProjectException")
        } catch (error: InvalidProjectException) { assertTrue(error.errors.containsKey("area")) }
        assertEquals(0, repository.writes)
    }
    @Test fun editingPreservesIdentityAndDoesNotDuplicate() = runBlocking {
        val repository = FakeRepository()
        val save = SaveProject(repository)
        save(projectFixture())
        save(projectFixture().copy(name = "Revised home", bedrooms = 4))
        assertEquals(1, ObserveProjects(repository)().first().size)
        assertEquals("Revised home", GetProject(repository)("project-1")!!.name)
    }
    @Test fun deletionUpdatesObservedProjects() = runBlocking {
        val repository = FakeRepository()
        SaveProject(repository)(projectFixture())
        DeleteProject(repository)("project-1")
        assertTrue(ObserveProjects(repository)().first().isEmpty())
        assertNull(ObserveProject(repository)("project-1").first())
    }
    @Test fun writeFailureIsPropagatedAndPreviousDataIsPreserved() = runBlocking {
        val repository = FakeRepository()
        SaveProject(repository)(projectFixture())
        repository.failWrites = true
        try {
            SaveProject(repository)(projectFixture().copy(name = "New name"))
            fail("Expected storage error")
        } catch (_: java.io.IOException) { }
        assertEquals("Courtyard home", repository.values.value.single().name)
    }
    @Test fun savedCurrencyCannotRelabelExistingAmounts()=runBlocking {
        val repository=FakeRepository();val save=SaveProject(repository)
        save(projectFixture().copy(currencyCode="AED"))
        try{save(projectFixture().copy(currencyCode="USD"));fail()}catch(error:InvalidProjectException){assertTrue(error.errors.containsKey("currency"))}
        assertEquals("AED",repository.values.value.single().currencyCode);assertEquals(1,repository.writes)
    }
    @Test fun unsupportedPrecisionCurrenciesAreRejected()=runBlocking {
        val repository=FakeRepository()
        try{SaveProject(repository)(projectFixture().copy(currencyCode="JPY"));fail()}catch(_:InvalidProjectException){}
        assertEquals(0,repository.writes)
    }
}
