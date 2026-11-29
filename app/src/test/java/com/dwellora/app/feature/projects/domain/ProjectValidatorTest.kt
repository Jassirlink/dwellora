package com.dwellora.app.feature.projects.domain

import org.junit.Assert.*
import org.junit.Test

internal fun projectFixture() = HouseProject(
    "project-1", "Courtyard home", 12.0, 18.0, 120.0, 1, 3, 1, 2,
    listOf(RoomRequirement(RoomType.LIVING, 1)), 100, 200,
)

class ProjectValidatorTest {
    private val validator = ProjectValidator()
    @Test fun validBriefHasNoErrors() { assertTrue(validator.validate(projectFixture()).isEmpty()) }
    @Test fun nonFiniteDimensionsAreRejected() {
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach {
            assertTrue(validator.validate(projectFixture().copy(plotWidthMeters = it)).containsKey("width"))
            assertTrue(validator.validate(projectFixture().copy(plotLengthMeters = it)).containsKey("length"))
            assertTrue(validator.validate(projectFixture().copy(builtUpAreaSqm = it)).containsKey("area"))
        }
    }
    @Test fun floorFootprintMustFitPlot() {
        assertTrue(validator.validate(projectFixture().copy(builtUpAreaSqm = 217.0)).containsKey("area"))
        assertTrue(validator.validate(projectFixture().copy(builtUpAreaSqm = 300.0, floorCount = 2)).isEmpty())
    }
    @Test fun boundaryPlotAndAreaAreValid() {
        assertTrue(validator.validate(projectFixture().copy(plotWidthMeters = 3.0, plotLengthMeters = 20.0,
            builtUpAreaSqm = 60.0)).isEmpty())
    }
    @Test fun roomCountsAndFloorsHaveLimits() {
        assertTrue(validator.validate(projectFixture().copy(bedrooms = 0)).containsKey("bedrooms"))
        assertTrue(validator.validate(projectFixture().copy(kitchens = 7)).containsKey("kitchens"))
        assertTrue(validator.validate(projectFixture().copy(bathrooms = 13)).containsKey("bathrooms"))
        assertTrue(validator.validate(projectFixture().copy(floorCount = 0)).containsKey("floors"))
        assertTrue(validator.validate(projectFixture().copy(floorCount = 7)).containsKey("floors"))
    }
    @Test fun everyFloorNeedsAtLeastOneRoom() {
        assertTrue(validator.validate(projectFixture().copy(floorCount = 6, bedrooms = 1,
            bathrooms = 1, additionalRooms = emptyList())).containsKey("floors"))
    }
    @Test fun duplicateAdditionalRoomTypesAreRejected() {
        assertTrue(validator.validate(projectFixture().copy(additionalRooms = listOf(
            RoomRequirement(RoomType.STUDY, 1), RoomRequirement(RoomType.STUDY, 2)))).containsKey("rooms"))
    }
    @Test fun primaryRoomsCannotBeSmuggledIntoAdditionalRooms() {
        assertTrue(validator.validate(projectFixture().copy(additionalRooms =
            listOf(RoomRequirement(RoomType.BEDROOM, 1)))).containsKey("rooms"))
    }
    @Test fun zeroOrNegativeAdditionalCountsAreRejected() {
        assertTrue(validator.validate(projectFixture().copy(additionalRooms =
            listOf(RoomRequirement(RoomType.STUDY, 0)))).containsKey("rooms"))
    }
    @Test fun excessiveRoomTotalsAreRejected() {
        assertTrue(validator.validate(projectFixture().copy(bedrooms = 12, kitchens = 6, bathrooms = 12,
            additionalRooms = listOf(RoomRequirement(RoomType.LIVING, 3)))).containsKey("rooms"))
    }
    @Test fun crowdedRoomBriefIsRejected() {
        assertTrue(validator.validate(projectFixture().copy(builtUpAreaSqm = 20.0)).containsKey("area"))
    }
    @Test fun nameAndIdentifierAreValidated() {
        assertTrue(validator.validate(projectFixture().copy(name = "  ")).containsKey("name"))
        assertTrue(validator.validate(projectFixture().copy(name = "a".repeat(61))).containsKey("name"))
        assertTrue(validator.validate(projectFixture().copy(id = "")).containsKey("id"))
    }
    @Test fun totalAreaAndFootprintAreDifferentForMultipleFloors() {
        val p = projectFixture().copy(builtUpAreaSqm = 300.0, floorCount = 2)
        assertEquals(216.0, p.plotAreaSqm, 0.001)
        assertEquals(150.0, p.footprintSqm, 0.001)
        assertEquals(7, p.totalRooms)
    }
}
