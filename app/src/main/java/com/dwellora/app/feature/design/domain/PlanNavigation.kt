package com.dwellora.app.feature.design.domain

import kotlin.math.*

/** Bounded continuous steps, wall/door clearance and furniture collision at eye height. */
object PlanNavigation {
    const val PLAYER_RADIUS=0.12f
    fun canMove(plan:PlanDocument,floor:Int,from:PlanPoint,to:PlanPoint):Boolean{
        if(!from.x.isFinite() || !from.z.isFinite() || from.distance(to)>1.1f || !PlanRules.inside(plan,to))return false
        if(plan.rooms.none{it.floor==floor && it.contains(to)})return false
        if(plan.staircases.any{s->
            val lower=plan.rooms.firstOrNull{it.id==s.lowerRoomId}
            lower!=null && (lower.floor==floor || lower.floor+1==floor) && blocks(s.footprint(),from,to)
        })return false
        val walls=plan.walls().filter{it.floor==floor}
        fun doorway(wall:PlanWall,point:PlanPoint):Boolean=plan.openings.any{o->
            if(o.kind!=OpeningKind.DOOR || o.sill>0.05f || o.height<1.9f)return@any false
            val own=walls.firstOrNull{it.id==o.wallId}?:return@any false
            if(abs(PolygonGeometry.cross(wall.a,wall.b,own.a))>0.001f ||
                abs(PolygonGeometry.cross(wall.a,wall.b,own.b))>0.001f)return@any false
            val center=WallGeometry.point(own,o.fraction)
            val along=WallGeometry.point(wall,WallGeometry.fraction(wall,point))
            center.distance(along)<o.width/2-PLAYER_RADIUS
        }
        for(wall in walls){
            if(WallGeometry.distanceTo(wall,to)<PLAYER_RADIUS && !doorway(wall,to))return false
            val crossed=PolygonGeometry.segmentIntersection(from,to,wall.a,wall.b)
            if(crossed!=null && !doorway(wall,crossed))return false
        }
        for(item in plan.furniture){
            if(item.kind==FurnitureKind.STAIRS || plan.rooms.firstOrNull{it.id==item.roomId}?.floor!=floor)continue
            val w=if(item.rotation%180==0)item.kind.width else item.kind.depth
            val d=if(item.rotation%180==0)item.kind.depth else item.kind.width
            if(abs(to.x-item.x)<w/2+PLAYER_RADIUS && abs(to.z-item.z)<d/2+PLAYER_RADIUS)return false
        }
        return true
    }
    private fun blocks(polygon:List<PlanPoint>,from:PlanPoint,to:PlanPoint):Boolean {
        if(PolygonGeometry.contains(polygon,to))return true
        return polygon.indices.any{i->
            val a=polygon[i];val b=polygon[(i+1)%polygon.size]
            val dx=b.x-a.x;val dz=b.z-a.z
            val t=(((to.x-a.x)*dx+(to.z-a.z)*dz)/(dx*dx+dz*dz)).coerceIn(0f,1f)
            to.distance(PlanPoint(a.x+dx*t,a.z+dz*t))<PLAYER_RADIUS || PolygonGeometry.segmentIntersection(from,to,a,b)!=null
        }
    }
    fun move(plan:PlanDocument,floor:Int,from:PlanPoint,dx:Float,dz:Float):PlanPoint{
        val desired=PlanPoint(from.x+dx,from.z+dz)
        if(canMove(plan,floor,from,desired))return desired
        val xOnly=PlanPoint(from.x+dx,from.z)
        if(canMove(plan,floor,from,xOnly))return xOnly
        val zOnly=PlanPoint(from.x,from.z+dz)
        return if(canMove(plan,floor,from,zOnly))zOnly else from
    }
    fun spawn(plan:PlanDocument,roomId:String):PlanPoint? {
        val room=plan.rooms.firstOrNull{it.id==roomId}?:return null
        val centre=room.interiorPoint()
        if(canMove(plan,room.floor,centre,centre))return centre
        val step=max(.2f,max(room.width,room.depth)/60)
        val candidates=buildList {
            var z=room.z-room.depth/2+PLAYER_RADIUS+.02f
            while(z<room.z+room.depth/2-PLAYER_RADIUS){
                var x=room.x-room.width/2+PLAYER_RADIUS+.02f
                while(x<room.x+room.width/2-PLAYER_RADIUS){add(PlanPoint(x,z));x+=step}
                z+=step
            }
        }.sortedBy{it.distance(centre)}
        return candidates.firstOrNull{room.contains(it) && canMove(plan,room.floor,it,it)}
    }
}
