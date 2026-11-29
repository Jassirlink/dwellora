package com.dwellora.app.feature.transfer.domain

import com.dwellora.app.feature.build.domain.*
import java.time.LocalDate

object ConstructionCsv {
    /** Formula-neutralized user text and RFC-4180 quoting; money uses the project's currency. */
    private fun text(value:String):String {
        val trimmed=value.trimStart()
        val safe=if(trimmed.firstOrNull() in listOf('=','+','-','@','\t','\r') && !Regex("-?[0-9]+(\\.[0-9]+)?").matches(value))"'$value"else value
        return "\"${safe.replace("\"","\"\"")}\""
    }
    private fun money(value:Long)=value.toBigDecimal().movePointLeft(2).toPlainString()
    private fun row(vararg values:String)=values.joinToString(",",transform=::text)+"\r\n"
    fun budget(workspace:ProjectWorkspace):String=buildString {
        append(row("Project","Room","Item","Currency","Estimated","Spent","Variance (spent minus estimated)"))
        workspace.budget.forEach{line->
            append(row(workspace.project.name,workspace.plan.rooms.firstOrNull{it.id==line.roomId}?.name?:"Archived room",line.title,workspace.project.currencyCode,
                money(line.estimatedPaise),money(line.spentPaise),money(line.spentPaise-line.estimatedPaise)))
        }
        append(row(workspace.project.name,"","TOTAL",workspace.project.currencyCode,money(workspace.budget.sumOf{it.estimatedPaise}),money(workspace.budget.sumOf{it.spentPaise}),
            money(workspace.budget.sumOf{it.spentPaise-it.estimatedPaise})))
    }
    fun tasks(workspace:ProjectWorkspace):String=buildString {
        append(row("Project","Room","Task","Category","Complete","Effort weight","Start date","Due date","Notes","Prerequisites"))
        workspace.tasks.forEach{task->append(row(workspace.project.name,workspace.plan.rooms.firstOrNull{it.id==task.roomId}?.name?:"Archived room",task.title,
            task.category.label,task.done.toString(),task.weight.toString(),task.startEpochDay?.let{LocalDate.ofEpochDay(it).toString()}.orEmpty(),
            task.dueEpochDay?.let{LocalDate.ofEpochDay(it).toString()}.orEmpty(),task.notes,
            task.dependsOn.joinToString("; "){id->workspace.tasks.firstOrNull{it.id==id}?.title?:id}))}
    }
}
