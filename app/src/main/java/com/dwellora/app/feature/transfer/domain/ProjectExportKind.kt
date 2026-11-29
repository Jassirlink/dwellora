package com.dwellora.app.feature.transfer.domain

enum class ProjectExportKind(title:String,extension:String,mime:String) {
    PLAN_PDF("Floor plans · PDF","pdf","application/pdf"),
    BUDGET_CSV("Budget report · CSV","csv","text/csv"),
    TASKS_CSV("Tasks and schedule · CSV","csv","text/csv"),
    STRUCTURE_OBJ("3D structure · OBJ + MTL ZIP","zip","application/zip");
    // Body properties avoid a Kotlin FIR/UAST constructor-property analysis crash in lint.
    val title:String=title
    val extension:String=extension
    val mime:String=mime
}
