package com.dwellora.app.feature.build.domain

data class MaintenanceDueRecord(val projectId:String,val item:MaintenanceItem)
data class MaintenanceDigest(val count:Int,val projectCount:Int,val projectId:String?)

object MaintenanceReminderPolicy {
    fun digest(records:List<MaintenanceDueRecord>,today:Long,lastNotifiedDay:Long?):MaintenanceDigest? {
        if(lastNotifiedDay==today)return null
        val due=records.filter{it.item.completedEpochDay==null && it.item.dueEpochDay<=today}
        if(due.isEmpty())return null
        val projects=due.map{it.projectId}.distinct()
        return MaintenanceDigest(due.size,projects.size,projects.singleOrNull())
    }
}
