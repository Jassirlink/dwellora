package com.dwellora.app.feature.projects.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.ColumnInfo
import com.dwellora.app.feature.projects.domain.HouseProject
import com.dwellora.app.feature.projects.domain.RoomRequirement
import com.dwellora.app.feature.projects.domain.RoomType

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val plotWidthMeters: Double,
    val plotLengthMeters: Double,
    val builtUpAreaSqm: Double,
    val floorCount: Int,
    val bedrooms: Int,
    val kitchens: Int,
    val bathrooms: Int,
    val createdAt: Long,
    val updatedAt: Long,
    @ColumnInfo(defaultValue="'INR'") val currencyCode:String="INR",
)

@Entity(
    tableName = "room_requirements",
    primaryKeys = ["projectId", "type"],
    foreignKeys = [ForeignKey(
        entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("projectId")],
)
data class RoomRequirementEntity(val projectId: String, val type: String, val count: Int)

data class ProjectWithRooms(
    @Embedded val project: ProjectEntity,
    @Relation(parentColumn = "id", entityColumn = "projectId") val rooms: List<RoomRequirementEntity>,
)

fun ProjectWithRooms.toDomain() = HouseProject(
    id = project.id, name = project.name, plotWidthMeters = project.plotWidthMeters,
    plotLengthMeters = project.plotLengthMeters, builtUpAreaSqm = project.builtUpAreaSqm,
    floorCount = project.floorCount, bedrooms = project.bedrooms, kitchens = project.kitchens,
    bathrooms = project.bathrooms,
    additionalRooms = rooms.map { RoomRequirement(RoomType.valueOf(it.type), it.count) }.sortedBy { it.type.ordinal },
    createdAt = project.createdAt, updatedAt = project.updatedAt,currencyCode=project.currencyCode,
)
fun HouseProject.toEntity() = ProjectEntity(
    id, name, plotWidthMeters, plotLengthMeters, builtUpAreaSqm, floorCount, bedrooms,
    kitchens, bathrooms, createdAt, updatedAt,currencyCode,
)
