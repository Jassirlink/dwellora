package com.dwellora.app.feature.projects.domain

/** Every write path uses these rules, independently of form validation. */
class ProjectValidator {
    fun validate(project: HouseProject): Map<String, String> = buildMap {
        if(project.currencyCode !in ProjectCurrencies.supported)put("currency","Choose a supported currency with two decimal places.")
        if (project.name.trim().length !in 2..60) put("name", "Use 2–60 characters.")
        if (!project.plotWidthMeters.isFinite() || project.plotWidthMeters !in 3.0..200.0)
            put("width", "Enter a width between 3 and 200 m.")
        if (!project.plotLengthMeters.isFinite() || project.plotLengthMeters !in 3.0..200.0)
            put("length", "Enter a length between 3 and 200 m.")
        if (project.floorCount !in 1..6) put("floors", "Choose 1–6 floors.")
        if (!project.builtUpAreaSqm.isFinite() || project.builtUpAreaSqm !in 20.0..20_000.0)
            put("area", "Enter a total built-up area between 20 and 20,000 m².")
        else if (project.builtUpAreaSqm > project.plotAreaSqm * project.floorCount)
            put("area", "The floor footprint must fit inside your plot.")
        if (project.bedrooms !in 1..12) put("bedrooms", "Choose 1–12 bedrooms.")
        if (project.kitchens !in 1..6) put("kitchens", "Choose 1–6 kitchens.")
        if (project.bathrooms !in 1..12) put("bathrooms", "Choose 1–12 bathrooms.")
        if (project.additionalRooms.any { it.type !in RoomType.additional || it.count !in 1..6 } ||
            project.additionalRooms.map { it.type }.distinct().size != project.additionalRooms.size)
            put("rooms", "Additional room types must be unique, with 1–6 of each.")
        if (project.totalRooms > 32) put("rooms", "This foundation supports up to 32 rooms.")
        if (project.totalRooms < project.floorCount) put("floors", "Include at least one room for each floor.")
        if (project.builtUpAreaSqm.isFinite() && project.totalRooms > 0 &&
            project.builtUpAreaSqm / project.totalRooms < 4.0)
            put("area", "Allow at least 4 m² per room for this concept model.")
        if (project.id.isBlank()) put("id", "The project identifier is missing.")
    }
}
class InvalidProjectException(val errors: Map<String, String>) : IllegalArgumentException("Check the project details.")
class ProjectNotFoundException : IllegalStateException("This project no longer exists.")
