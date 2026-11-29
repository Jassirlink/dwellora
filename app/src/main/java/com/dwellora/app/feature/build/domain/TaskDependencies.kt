package com.dwellora.app.feature.build.domain

object TaskDependencies {
    fun requireValid(tasks:List<ConstructionTask>){
        val byId=tasks.associateBy{it.id}
        require(byId.size==tasks.size){"Task identifiers must be unique."}
        tasks.forEach{task->
            require(task.dependsOn.size<=32 && task.dependsOn.distinct().size==task.dependsOn.size && task.id !in task.dependsOn && task.dependsOn.all{it in byId}){"Dependencies must refer to distinct other tasks in this project."}
            require(!task.done || task.dependsOn.all{byId.getValue(it).done}){"Complete prerequisite work before completing this task; reopen dependent tasks before reopening their prerequisite."}
        }
        val visiting=mutableSetOf<String>();val complete=mutableSetOf<String>()
        fun visit(id:String){if(id in complete)return;require(visiting.add(id)){"Task dependencies cannot form a cycle."}
            byId.getValue(id).dependsOn.forEach(::visit);visiting.remove(id);complete+=id}
        tasks.forEach{visit(it.id)}
    }
    fun blockedBy(task:ConstructionTask,tasks:List<ConstructionTask>)=task.dependsOn.filter{id->tasks.none{it.id==id && it.done}}
    /** Earliest feasible start from recorded dates and prerequisite finishes; no automatic rescheduling. */
    fun forecast(tasks:List<ConstructionTask>,today:Long):Map<String,LongRange>{
        requireValid(tasks)
        val byId=tasks.associateBy{it.id};val result=mutableMapOf<String,LongRange>()
        fun range(id:String):LongRange {
            result[id]?.let{return it};val task=byId.getValue(id)
            val preceding=task.dependsOn.maxOfOrNull{range(it).last+1}
            val start=if(task.done)task.startEpochDay?:task.dueEpochDay?:today
                else maxOf(task.startEpochDay?:today,today,preceding?:today)
            val duration=if(task.startEpochDay!=null && task.dueEpochDay!=null)task.dueEpochDay-task.startEpochDay else 0L
            return (start..start+duration).also{result[id]=it}
        }
        tasks.forEach{range(it.id)};return result
    }
}
