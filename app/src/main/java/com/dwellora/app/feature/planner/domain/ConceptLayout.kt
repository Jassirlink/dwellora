package com.dwellora.app.feature.planner.domain

import com.dwellora.app.feature.projects.domain.HouseProject
import com.dwellora.app.feature.projects.domain.RoomType
import kotlin.math.sqrt

/** Renderer-independent metres, origin at the centre of the building. Not a construction drawing. */
data class ConceptRoom(
    val id: String, val type: RoomType, val number: Int, val floor: Int,
    val x: Float, val z: Float, val width: Float, val depth: Float,
) {
    val areaSqm: Float get() = width * depth
    val label: String get() = type.label + if (number > 1) " $number" else ""
}

data class ConceptLayout(val width: Float, val depth: Float, val floors: Int, val rooms: List<ConceptRoom>)

/**
 * Deterministic area-weighted bands, distributed across floors. Kept separate from SceneView so a
 * future authored wall/door graph can replace this concept generator without changing persistence.
 */
class GenerateConceptLayout {
    operator fun invoke(project: HouseProject): ConceptLayout {
        require(project.bedrooms in 1..12 && project.kitchens in 1..6 && project.bathrooms in 1..12)
        require(project.additionalRooms.size <= RoomType.additional.size)
        require(project.additionalRooms.all { it.type in RoomType.additional && it.count in 1..6 })
        require(project.totalRooms in project.floorCount..32)
        require(project.floorCount in 1..6)
        require(project.builtUpAreaSqm.isFinite() && project.builtUpAreaSqm > 0)
        require(project.plotWidthMeters.isFinite() && project.plotWidthMeters > 0)
        require(project.plotLengthMeters.isFinite() && project.plotLengthMeters > 0)
        val footprint = project.builtUpAreaSqm / project.floorCount
        val aspect = project.plotWidthMeters / project.plotLengthMeters
        val width = sqrt(footprint * aspect).toFloat()
        val depth = sqrt(footprint / aspect).toFloat()
        val requirements = buildList {
            repeat(project.bedrooms) { add(RoomType.BEDROOM to (it + 1)) }
            repeat(project.kitchens) { add(RoomType.KITCHEN to (it + 1)) }
            repeat(project.bathrooms) { add(RoomType.BATHROOM to (it + 1)) }
            project.additionalRooms.sortedBy { it.type.ordinal }.forEach { requirement ->
                repeat(requirement.count) { add(requirement.type to (it + 1)) }
            }
        }
        require(requirements.size in 1..32)
        val rooms = buildList {
            repeat(project.floorCount) { floor ->
                val floorRooms = requirements.filterIndexed { index, _ -> index % project.floorCount == floor }
                if (floorRooms.isEmpty()) return@repeat
                val rows = if (floorRooms.size >= 4) floorRooms.chunked((floorRooms.size + 1) / 2) else listOf(floorRooms)
                val totalWeight = floorRooms.sumOf { it.first.areaWeight }
                var z = -depth / 2
                rows.forEach { row ->
                    val rowWeight = row.sumOf { it.first.areaWeight }
                    val rowDepth = (depth * rowWeight / totalWeight).toFloat()
                    var x = -width / 2
                    row.forEach { (type, number) ->
                        val roomWidth = (width * type.areaWeight / rowWeight).toFloat()
                        add(ConceptRoom(
                            id = "${type.name}_$number", type = type, number = number, floor = floor,
                            x = x + roomWidth / 2, z = z + rowDepth / 2, width = roomWidth, depth = rowDepth,
                        ))
                        x += roomWidth
                    }
                    z += rowDepth
                }
            }
        }
        return ConceptLayout(width, depth, project.floorCount, rooms)
    }
}
