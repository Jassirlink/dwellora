package com.dwellora.app.feature.build.data

import com.dwellora.app.feature.build.domain.*
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.data.ProjectWithRooms
import com.dwellora.app.feature.projects.data.toDomain
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

object WorkspaceCodec {
    val json=Json { encodeDefaults=true; ignoreUnknownKeys=false }
    inline fun <reified T> encode(value:T)=json.encodeToString(value)
    inline fun <reified T> decode(value:String):T {
        require(value.length<=2_000_000) { "This document is too large." }
        return json.decodeFromString(value)
    }
    fun fromRecord(record:WorkspaceAggregate):ProjectWorkspace {
        val project=ProjectWithRooms(record.project,record.requirements).toDomain()
        val plan=record.designs.singleOrNull()?.let { decode<PlanDocument>(it.payload) } ?: CreatePlanFromBrief()(project)
        return ProjectWorkspace(project,plan,
            record.tasks.map { decode<ConstructionTask>(it.payload) }.sortedWith(compareBy({it.category.ordinal},{it.title})),
            record.budget.map { decode<BudgetLine>(it.payload) }.sortedBy{it.title},
            record.snapshots.map { SiteSnapshot(it.id,it.title,it.recordedAt,decode(it.payload)) }.sortedBy{it.recordedAt},
            record.photos.map { decode<SitePhoto>(it.payload) }.sortedBy{it.createdAt},
            record.maintenance.map { decode<MaintenanceItem>(it.payload) }.sortedBy{it.dueEpochDay},
            record.arReferences.singleOrNull()?.let{decode<ARReferenceImage>(it.payload)})
    }
}
