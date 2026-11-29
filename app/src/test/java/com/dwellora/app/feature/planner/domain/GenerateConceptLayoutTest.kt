package com.dwellora.app.feature.planner.domain

import com.dwellora.app.feature.projects.domain.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class GenerateConceptLayoutTest {
    private val generate = GenerateConceptLayout()
    @Test fun preservesEveryRoomExactlyOnce() {
        val p = projectFixture()
        val layout = generate(p)
        assertEquals(p.totalRooms, layout.rooms.size)
        assertEquals(layout.rooms.size, layout.rooms.map { it.id }.distinct().size)
        assertEquals(3, layout.rooms.count { it.type == RoomType.BEDROOM })
    }
    @Test fun areaIsConservedOnEveryOccupiedFloor() {
        val p = projectFixture().copy(floorCount = 3, builtUpAreaSqm = 300.0)
        val layout = generate(p)
        repeat(p.floorCount) { floor ->
            assertEquals(p.footprintSqm, layout.rooms.filter { it.floor == floor }.sumOf { it.areaSqm.toDouble() }, 0.01)
        }
        assertEquals(p.builtUpAreaSqm, layout.rooms.sumOf { it.areaSqm.toDouble() }, 0.01)
    }
    @Test fun roomsStayInsideTheFootprint() {
        val layout = generate(projectFixture())
        layout.rooms.forEach { room ->
            assertTrue(room.width > 0 && room.depth > 0)
            assertTrue(abs(room.x) + room.width / 2 <= layout.width / 2 + 0.001f)
            assertTrue(abs(room.z) + room.depth / 2 <= layout.depth / 2 + 0.001f)
        }
    }
    @Test fun roomsDoNotOverlapWithinAFloor() {
        val rooms = generate(projectFixture()).rooms
        rooms.forEachIndexed { index, a ->
            rooms.drop(index + 1).filter { it.floor == a.floor }.forEach { b ->
                val xOverlap = (a.width + b.width) / 2 - abs(a.x - b.x)
                val zOverlap = (a.depth + b.depth) / 2 - abs(a.z - b.z)
                assertTrue("Overlap: ${a.id} and ${b.id}", xOverlap < 0.001f || zOverlap < 0.001f)
            }
        }
    }
    @Test fun generatorIsDeterministic() { assertEquals(generate(projectFixture()), generate(projectFixture())) }
    @Test fun stableRoomIdentifiersSurviveFloorChanges() {
        val a = generate(projectFixture()).rooms.map { it.id }.toSet()
        val b = generate(projectFixture().copy(floorCount = 2)).rooms.map { it.id }.toSet()
        assertEquals(a, b)
    }
    @Test fun respectsPlotAspectRatio() {
        val layout = generate(projectFixture())
        assertEquals(12.0 / 18.0, (layout.width / layout.depth).toDouble(), 0.0001)
    }
    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidDimensionsBeforeGeometryAllocation() { generate(projectFixture().copy(plotWidthMeters = Double.NaN)) }
    @Test(expected = IllegalArgumentException::class)
    fun rejectsMoreThan32Rooms() { generate(projectFixture().copy(bedrooms = 40)) }
}
