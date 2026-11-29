package com.dwellora.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dwellora.app.core.database.DwelloraDatabase
import com.dwellora.app.feature.projects.data.*
import com.dwellora.app.feature.projects.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProjectPersistenceTest {
    private lateinit var database: DwelloraDatabase
    private lateinit var repository: OfflineProjectRepository
    @Before fun setup() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), DwelloraDatabase::class.java).build()
        repository = OfflineProjectRepository(database.projectDao())
    }
    @After fun close() { database.close() }
    private fun fixture() = HouseProject("p1", "Our home", 12.0, 18.0, 120.0, 1, 3, 1, 2,
        listOf(RoomRequirement(RoomType.LIVING, 1), RoomRequirement(RoomType.STUDY, 1)), 10, 20)

    @Test fun createEditAndDeleteAreReflectedInQueries() = runBlocking {
        repository.save(fixture())
        assertEquals(fixture(), repository.getProject("p1"))
        repository.save(fixture().copy(name = "New name", additionalRooms = listOf(RoomRequirement(RoomType.LIVING, 2))))
        val projects = repository.observeProjects().first()
        assertEquals(1, projects.size)
        assertEquals(2, projects.single().additionalRooms.single().count)
        repository.delete("p1")
        assertTrue(repository.observeProjects().first().isEmpty())
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM room_requirements").use {
            assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0))
        }
    }

    @Test fun failedChildWriteRollsBackTheEntireEdit() = runBlocking {
        repository.save(fixture())
        try {
            database.projectDao().save(fixture().copy(name = "Must roll back").toEntity(),
                listOf(RoomRequirementEntity("missing-parent", "LIVING", 1)))
            fail("Expected a foreign-key failure")
        } catch (_: android.database.sqlite.SQLiteConstraintException) { }
        assertEquals(fixture(), repository.getProject("p1"))
    }

    @Test fun projectsSurviveDatabaseCloseAndReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "persistence-test-${java.util.UUID.randomUUID()}.db"
        var fileDatabase = Room.databaseBuilder(context, DwelloraDatabase::class.java, name).build()
        try {
            OfflineProjectRepository(fileDatabase.projectDao()).save(fixture())
            fileDatabase.close()
            fileDatabase = Room.databaseBuilder(context, DwelloraDatabase::class.java, name).build()
            assertEquals(fixture(), OfflineProjectRepository(fileDatabase.projectDao()).getProject("p1"))
        } finally {
            fileDatabase.close()
            context.deleteDatabase(name)
        }
    }
}
