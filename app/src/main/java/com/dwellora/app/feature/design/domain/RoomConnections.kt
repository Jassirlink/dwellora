package com.dwellora.app.feature.design.domain

import kotlin.math.*

data class SharedRoomBoundary(val a:PlanWall,val b:PlanWall,val from:PlanPoint,val to:PlanPoint) {
    val length get()=from.distance(to)
}

/** Adjacency is derived from actual collinear boundary spans, including polygon rooms. */
object RoomConnections {
    fun boundaries(plan:PlanDocument):List<SharedRoomBoundary> {
        val walls=plan.walls().filter{it.roomId!=null}
        val result=mutableListOf<SharedRoomBoundary>()
        for(i in walls.indices)for(j in i+1 until walls.size){
            val a=walls[i];val b=walls[j]
            if(a.floor!=b.floor || a.roomId==b.roomId)continue
            if(abs(PolygonGeometry.cross(a.a,a.b,b.a))/a.length>.002f || abs(PolygonGeometry.cross(a.a,a.b,b.b))/a.length>.002f)continue
            val dx=(a.b.x-a.a.x)/a.length;val dz=(a.b.z-a.a.z)/a.length
            val u=(b.a.x-a.a.x)*dx+(b.a.z-a.a.z)*dz;val v=(b.b.x-a.a.x)*dx+(b.b.z-a.a.z)*dz
            val low=max(0f,min(u,v));val high=min(a.length,max(u,v))
            if(high-low>=.95f)result+=SharedRoomBoundary(a,b,WallGeometry.point(a,low/a.length),WallGeometry.point(a,high/a.length))
        }
        return result.sortedWith(compareByDescending<SharedRoomBoundary>{it.length}.thenBy{it.a.id}.thenBy{it.b.id})
    }
    private fun serves(boundary:SharedRoomBoundary,opening:PlanOpening):Boolean {
        if(opening.kind!=OpeningKind.DOOR || opening.sill>.05f || opening.height<1.9f)return false
        val wall=when(opening.wallId){boundary.a.id->boundary.a;boundary.b.id->boundary.b;else->return false}
        val centre=WallGeometry.point(wall,opening.fraction)
        val along=centre.distance(boundary.from)
        return abs(along+centre.distance(boundary.to)-boundary.length)<.01f && along>=opening.width/2+.04f && along<=boundary.length-opening.width/2-.04f
    }
    fun connectedGroups(plan:PlanDocument,floor:Int)=groups(plan,floor,boundaries(plan))
    private fun groups(plan:PlanDocument,floor:Int,boundaries:List<SharedRoomBoundary>):List<Set<String>> {
        val groups=plan.rooms.filter{it.floor==floor}.map{mutableSetOf(it.id)}.toMutableList()
        boundaries.filter{it.a.floor==floor && plan.openings.any{o->serves(it,o)}}.forEach{boundary->
            val a=groups.first{boundary.a.roomId in it};val b=groups.first{boundary.b.roomId in it}
            if(a!==b){a+=b;groups.remove(b)}
        }
        return groups
    }
    fun suggestDoors(plan:PlanDocument):PlanDocument {
        var candidate=plan
        val boundaries=boundaries(plan)
        for(boundary in boundaries) {
            val groups=groups(candidate,boundary.a.floor,boundaries)
            if(groups.any{boundary.a.roomId in it && boundary.b.roomId in it})continue
            if(candidate.openings.size>=128)break
            val width=min(.9f,boundary.length-.15f)
            for(fraction in listOf(.5f,.3f,.7f)) {
                val point=PlanPoint(boundary.from.x+(boundary.to.x-boundary.from.x)*fraction,boundary.from.z+(boundary.to.z-boundary.from.z)*fraction)
                val opening=PlanOpening(java.util.UUID.randomUUID().toString(),boundary.a.id,WallGeometry.fraction(boundary.a,point),width)
                if(!serves(boundary,opening) || candidate.furniture.any{FurniturePlacement.blocksDoor(candidate,it,opening)})continue
                val updated=candidate.copy(openings=candidate.openings+opening)
                if(PlanRules.errors(updated).isEmpty()){candidate=updated;break}
            }
        }
        return candidate
    }
    fun doorServesRoom(plan:PlanDocument,door:PlanOpening,roomId:String):Boolean {
        if(door.kind!=OpeningKind.DOOR || door.sill>.05f || door.height<1.9f)return false
        val walls=plan.walls()
        val own=walls.firstOrNull{it.id==door.wallId}?:return false
        val centre=WallGeometry.point(own,door.fraction)
        return walls.any{wall->
            if(wall.roomId!=roomId || wall.floor!=own.floor)return@any false
            val t=WallGeometry.fraction(wall,centre)
            centre.distance(WallGeometry.point(wall,t))<.01f && t*wall.length>=door.width/2+.04f && t*wall.length<=wall.length-door.width/2-.04f
        }
    }
}
