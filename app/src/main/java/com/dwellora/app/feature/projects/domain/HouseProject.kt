package com.dwellora.app.feature.projects.domain

import kotlinx.serialization.Serializable

/** Dimensions are metres; built-up area is the total across every floor. */
@Serializable
data class HouseProject(
    val id: String,
    val name: String,
    val plotWidthMeters: Double,
    val plotLengthMeters: Double,
    val builtUpAreaSqm: Double,
    val floorCount: Int,
    val bedrooms: Int,
    val kitchens: Int,
    val bathrooms: Int,
    val additionalRooms: List<RoomRequirement>,
    val createdAt: Long,
    val updatedAt: Long,
    val currencyCode:String="INR",
) {
    val plotAreaSqm: Double get() = plotWidthMeters * plotLengthMeters
    val footprintSqm: Double get() = builtUpAreaSqm / floorCount
    val totalRooms: Int get() = bedrooms + kitchens + bathrooms + additionalRooms.sumOf { it.count }
}

object ProjectCurrencies {val supported=listOf("INR","USD","EUR","GBP","AED","SAR")}

@Serializable
enum class RoomType(val label: String, val areaWeight: Double) {
    BEDROOM("Bedroom", 1.2), KITCHEN("Kitchen", 1.0), BATHROOM("Bathroom", 0.55),
    LIVING("Living room", 1.5), DINING("Dining room", 1.0), STUDY("Study", 0.8),
    UTILITY("Utility", 0.5), PRAYER("Prayer room", 0.4), GARAGE("Garage", 1.4);

    companion object {
        val additional = entries.filter { it !in listOf(BEDROOM, KITCHEN, BATHROOM) }
    }
}
@Serializable
data class RoomRequirement(val type: RoomType, val count: Int)
