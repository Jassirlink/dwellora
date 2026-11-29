package com.dwellora.app.feature.assistant.domain

import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.projects.domain.RoomType
import kotlin.math.*

enum class PlanningIntent(val label:String){
    REVIEW("Review the plan"),FURNISH("Furnish rooms"),WARM("Warm materials"),COOL("Cool materials"),CIRCULATION("Connect rooms"),LAYOUT("Rebalance layout")
}
data class PlanningAdvice(val intent:PlanningIntent,val explanation:String,val notes:List<String>,val proposed:PlanDocument?)

/** A small bundled multinomial Naive Bayes intent model. Suggestions use explicit geometric
 * constraints; this is not a conversational or generative language model. No user data is trained. */
class LocalPlanningAssistant{
    private val examples=mapOf(
        PlanningIntent.REVIEW to listOf("review check inspect my floor plan","find issues missing openings room sizes","analyse dimensions design problems circulation"),
        PlanningIntent.FURNISH to listOf("furnish rooms add furniture","place bed sofa table counter","decorate layout with furniture and seating"),
        PlanningIntent.WARM to listOf("warm wood oak ivory natural earthy palette","cozy timber cream materials warm colours","change floors to warm wooden finish"),
        PlanningIntent.COOL to listOf("cool stone sage green modern palette","minimal grey stone materials cool colours","change floors to cool stone finish"),
        PlanningIntent.CIRCULATION to listOf("connect rooms add doors doorways", "improve circulation accessible passage between adjacent rooms", "create doorway connections walk from room to room"),
        PlanningIntent.LAYOUT to listOf("rebalance rearrange redistribute room layout","generate alternative floor plan optimize area","replan rooms compact balanced arrangement")
    )
    private fun tokens(s:String)=Regex("[a-z]+").findAll(s.lowercase()).map{it.value}.toList()
    private val counts=examples.mapValues{(_,sentences)->sentences.flatMap(::tokens).groupingBy{it}.eachCount()}
    private val vocabulary=counts.values.flatMap{it.keys}.toSet()
    fun classify(request:String):PlanningIntent{
        val words=tokens(request).filter{it in vocabulary}
        if(words.isEmpty())return PlanningIntent.REVIEW
        return PlanningIntent.entries.maxBy{intent->
            val frequencies=counts.getValue(intent)
            val total=frequencies.values.sum()+vocabulary.size
            words.sumOf{ln(((frequencies[it]?:0)+1).toDouble()/total)}
        }
    }
    fun suggest(plan:PlanDocument,request:String,intent:PlanningIntent?=null):PlanningAdvice{
        val selected=intent?:classify(request)
        val review=review(plan)
        return when(selected){
            PlanningIntent.REVIEW->PlanningAdvice(selected,"A local check of the geometry you saved.",review,null)
            PlanningIntent.WARM,PlanningIntent.COOL->{
                val warm=selected==PlanningIntent.WARM
                val candidate=plan.copy(wallFinish=if(warm)WallFinish.IVORY else WallFinish.SAGE,
                    rooms=plan.rooms.map{it.copy(finish=if(it.type==RoomType.BATHROOM || !warm)FloorFinish.STONE else FloorFinish.OAK)})
                PlanningAdvice(selected,"A coordinated palette applied to the saved rooms.",
                    listOf("Changes floor finishes and the shared wall finish. Furniture, dimensions and construction records are preserved."),candidate.takeIf{it!=plan})
            }
            PlanningIntent.FURNISH->{
                val placed=plan.furniture.toMutableList()
                plan.rooms.forEach{room->
                    val kind=when(room.type){
                        RoomType.BEDROOM->FurnitureKind.BED
                        RoomType.KITCHEN->FurnitureKind.COUNTER
                        RoomType.LIVING->FurnitureKind.SOFA
                        RoomType.DINING,RoomType.STUDY->FurnitureKind.TABLE
                        else->null
                    }
                    if(kind!=null && placed.none{it.roomId==room.id && it.kind==kind} && placed.size<128){
                        FurniturePlacement.firstFit(plan.copy(furniture=placed),room.id,kind)?.let{placed+=it}
                    }
                }
                val added=placed.size-plan.furniture.size
                val candidate=plan.copy(furniture=placed)
                PlanningAdvice(selected,"Constraint checked furniture placement, room by room.",
                    listOf("$added item(s) can be added with wall clearance and without overlapping existing furniture or blocking door approaches.",
                        "Check door swings, accessibility and circulation in 3D before accepting."),
                    candidate.takeIf{added>0 && PlanRules.errors(it).isEmpty()})
            }
            PlanningIntent.CIRCULATION->{
                val candidate=RoomConnections.suggestDoors(plan)
                val added=candidate.openings.size-plan.openings.size
                val groups=(0 until plan.floorCount).sumOf{RoomConnections.connectedGroups(candidate,it).size}
                PlanningAdvice(selected,"Doorways proposed along real shared boundaries.",
                    listOf("$added doorway(s) can connect adjacent rooms without overlapping existing openings or furniture clearances.",
                        "$groups connected room group(s) remain across ${plan.floorCount} floor(s). Separate groups may need a corridor or a manually designed connection.",
                        "This does not add external exits or verify accessibility, structure or building regulations. Review each doorway and use the walkthrough."),
                    candidate.takeIf{added>0})
            }
            PlanningIntent.LAYOUT->{
                val candidate=rebalance(plan)
                PlanningAdvice(selected,"A deterministic area-balanced rectangular layout alternative.",
                    listOf("Preserves room IDs, names, floor assignments and floor area. Resets furniture, openings, extra walls and service annotations for a fresh layout.",
                        "Your original stays unchanged until you apply. Review circulation and add doorways in the designer.",
                        if(candidate==null)"No valid alternative fits the current plot and minimum room dimensions."else"All proposed rooms pass plot bounds, minimum dimensions and overlap checks."),
                    candidate)
            }
        }
    }
    fun review(plan:PlanDocument):List<String> = buildList{
        addAll(PlanRules.errors(plan))
        if(plan.rooms.isEmpty())add("The plan is empty. Trace or add rooms in the 2D designer.")
        val small=plan.rooms.filter{min(it.width,it.depth)<2f}
        if(small.isNotEmpty())add("${small.size} room(s) have a side under 2 m. Review their intended use and clearances.")
        val without=plan.rooms.count{room->plan.openings.none{RoomConnections.doorServesRoom(plan,it,room.id)}}
        if(without>0)add("$without room(s) have no usable doorway along their boundary. Shared-wall doorways serve both neighbours.")
        val blocked=plan.openings.count{door->plan.furniture.any{FurniturePlacement.blocksDoor(plan,it,door)}}
        if(blocked>0)add("$blocked doorway(s) have furniture within the suggested approach clearance. Review and move the furniture.")
        if(plan.floorCount>1 && plan.furniture.none{it.kind==FurnitureKind.STAIRS})add("Multiple floors have no stair study. Vertical access needs professional design.")
        add("This check does not verify structure, building codes, fire escape, ventilation or setbacks.")
    }
    private fun rebalance(plan:PlanDocument):PlanDocument?{
        val rooms=mutableListOf<PlanRoom>()
        for(floor in 0 until plan.floorCount){
            val original=plan.rooms.filter{it.floor==floor}.sortedWith(compareByDescending<PlanRoom>{it.area}.thenBy{it.id})
            if(original.isEmpty())continue
            val area=original.sumOf{it.area.toDouble()}.toFloat()
            if(area>plan.plotWidth*plan.plotDepth+0.01f)return null
            val width=sqrt(area*plan.plotWidth/plan.plotDepth).coerceIn(area/plan.plotDepth,plan.plotWidth)
            val depth=area/width
            fun split(items:List<PlanRoom>,x:Float,z:Float,w:Float,d:Float){
                if(items.size==1){rooms+=items.first().copy(x=x,z=z,width=w,depth=d,outline=emptyList());return}
                val total=items.sumOf{it.area.toDouble()}.toFloat()
                var sum=0f;var cut=1
                for(i in 1 until items.size){sum+=items[i-1].area;cut=i;if(sum>=total/2)break}
                val first=items.take(cut);val second=items.drop(cut)
                val fraction=first.sumOf{it.area.toDouble()}.toFloat()/total
                if(w>=d){
                    val a=w*fraction;split(first,x-w/2+a/2,z,a,d);split(second,x+a/2,z,w-a,d)
                }else{
                    val a=d*fraction;split(first,x,z-d/2+a/2,w,a);split(second,x,z+a/2,w,d-a)
                }
            }
            split(original,0f,0f,width,depth)
        }
        return plan.copy(rooms=rooms,extraWalls=emptyList(),openings=emptyList(),furniture=emptyList(),services=emptyList())
            .takeIf{PlanRules.errors(it).isEmpty() && it!=plan}
    }
}
