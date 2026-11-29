package com.dwellora.app.feature.design.domain

import kotlinx.serialization.Serializable
import kotlin.math.*

@Serializable
data class PlanStair(val id:String,val lowerRoomId:String,val upperRoomId:String,val x:Float,val z:Float,
    val width:Float=1f,val run:Float=3.8f,val rotation:Int=0) {
    fun world(localX:Float,localZ:Float):PlanPoint {
        val angle=rotation*PI.toFloat()/180
        return PlanPoint(x+localX*cos(angle)+localZ*sin(angle),z-localX*sin(angle)+localZ*cos(angle))
    }
    fun footprint()=listOf(world(-width/2,-run/2),world(width/2,-run/2),world(width/2,run/2),world(-width/2,run/2))
    fun landing(upper:Boolean)=world(0f,(if(upper)1 else -1)*(run/2+.32f))
}

object StairGeometry {
    const val STOREY=3f
    const val STEPS=16
    fun holes(plan:PlanDocument,roomId:String)=plan.staircases.filter{it.upperRoomId==roomId}.map{it.footprint()}
    fun errors(plan:PlanDocument):List<String> = buildList {
        if(plan.staircases.size>16){add("Use at most 16 stairs.");return@buildList}
        if(plan.staircases.size>16 || plan.staircases.map{it.id}.distinct().size!=plan.staircases.size)add("Use at most 16 uniquely identified stairs.")
        plan.staircases.forEach{s->
            val lower=plan.rooms.firstOrNull{it.id==s.lowerRoomId};val upper=plan.rooms.firstOrNull{it.id==s.upperRoomId}
            if(s.id.isBlank() || s.id.length>80 || listOf(s.x,s.z,s.width,s.run).any{!it.isFinite()} || s.width !in .8f..3f || s.run !in 3.6f..8f || s.rotation !in listOf(0,90,180,270)) {
                add("Stairs need a width of 0.8–3 m, a run of 3.6–8 m and a quarter-turn rotation.");return@forEach
            }
            if(lower==null || upper==null || upper.floor!=lower.floor+1){add("Connect rooms on consecutive floors.");return@forEach}
            val w=if(s.rotation%180==0)s.width else s.run;val d=if(s.rotation%180==0)s.run else s.width
            if(!PolygonGeometry.footprintFits(lower,s.x,s.z,w+.16f,d+.16f) || !PolygonGeometry.footprintFits(upper,s.x,s.z,w+.16f,d+.16f))add("The stair opening must fit inside both rooms with wall clearance.")
            listOf(lower to s.landing(false),upper to s.landing(true)).forEach{(room,p)->
                if(!PolygonGeometry.footprintFits(room,p.x,p.z,.3f,.3f))add("Leave clear floor space at both stair landings.")
                if(plan.furniture.any{item->item.roomId==room.id && abs(item.x-p.x)<(if(item.rotation%180==0)item.kind.width else item.kind.depth)/2+.18f && abs(item.z-p.z)<(if(item.rotation%180==0)item.kind.depth else item.kind.width)/2+.18f})add("Move furniture away from stair landings.")
                if(plan.extraWalls.any{it.floor==room.floor && WallGeometry.distanceTo(it,p)<it.thickness/2+.18f})add("Move partitions away from stair landings.")
                val shaft=s.footprint()
                if(plan.extraWalls.any{wall->wall.floor==room.floor && (shaft.any{WallGeometry.distanceTo(wall,it)<.15f} ||
                    PolygonGeometry.contains(shaft,wall.a) || PolygonGeometry.contains(shaft,wall.b) ||
                    shaft.indices.any{PolygonGeometry.segmentIntersection(wall.a,wall.b,shaft[it],shaft[(it+1)%shaft.size])!=null})})add("A partition crosses the stair opening.")
                if(plan.furniture.filter{it.roomId==room.id}.any{item->
                    val fw=if(item.rotation%180==0)item.kind.width else item.kind.depth
                    val fd=if(item.rotation%180==0)item.kind.depth else item.kind.width
                    PolygonGeometry.overlaps(shaft,listOf(PlanPoint(item.x-fw/2,item.z-fd/2),PlanPoint(item.x+fw/2,item.z-fd/2),PlanPoint(item.x+fw/2,item.z+fd/2),PlanPoint(item.x-fw/2,item.z+fd/2)))
                })add("Move furniture out of the stair opening.")
            }
        }
        for(i in plan.staircases.indices)for(j in i+1 until plan.staircases.size) {
            val a=plan.staircases[i];val b=plan.staircases[j]
            if(!PolygonGeometry.isSimple(a.footprint()) || !PolygonGeometry.isSimple(b.footprint()))continue
            if(setOf(a.lowerRoomId,a.upperRoomId).intersect(setOf(b.lowerRoomId,b.upperRoomId)).isNotEmpty() && PolygonGeometry.overlaps(a.footprint(),b.footprint()))add("Stair footprints on a shared floor must not overlap.")
            listOf(a to b,b to a).forEach{(stair,other)->
                listOf(stair.lowerRoomId to stair.landing(false),stair.upperRoomId to stair.landing(true)).forEach{(roomId,p)->
                    if(roomId==other.lowerRoomId || roomId==other.upperRoomId){
                        val margin=listOf(PlanPoint(p.x-.15f,p.z-.15f),PlanPoint(p.x+.15f,p.z-.15f),PlanPoint(p.x+.15f,p.z+.15f),PlanPoint(p.x-.15f,p.z+.15f))
                        if(PolygonGeometry.overlaps(margin,other.footprint()))add("Keep stair landings clear of other stair openings.")
                    }
                }
            }
        }
    }
    fun floorTriangles(plan:PlanDocument,room:PlanRoom):List<List<PlanPoint>> {
        val points=room.vertices()
        var polygons=PolygonGeometry.triangulate(points).chunked(3).map{it.map(points::get)}
        for(hole in holes(plan,room.id))polygons=polygons.flatMap{subtract(it,hole)}
        return polygons.flatMap{p->(1 until p.lastIndex).map{i->listOf(p[0],p[i],p[i+1])}}
    }
    private fun clip(polygon:List<PlanPoint>,a:PlanPoint,b:PlanPoint,inside:Boolean):List<PlanPoint> {
        if(polygon.isEmpty())return emptyList()
        val output=mutableListOf<PlanPoint>()
        var previous=polygon.last();var prev=PolygonGeometry.cross(a,b,previous)
        for(current in polygon){val next=PolygonGeometry.cross(a,b,current)
            val accept=if(inside)next>=0f else next<=0f;val prior=if(inside)prev>=0f else prev<=0f
            if(accept!=prior){val t=prev/(prev-next);output+=PlanPoint(previous.x+(current.x-previous.x)*t,previous.z+(current.z-previous.z)*t)}
            if(accept)output+=current
            previous=current;prev=next
        }
        return output.distinct().takeIf{it.size>=3 && PolygonGeometry.area(it)>.00001f}.orEmpty()
    }
    private fun subtract(polygon:List<PlanPoint>,hole:List<PlanPoint>):List<List<PlanPoint>> {
        val contour=if(PolygonGeometry.signedArea(hole)>0)hole else hole.reversed()
        var remaining=polygon;val outside=mutableListOf<List<PlanPoint>>()
        for(i in contour.indices){val a=contour[i];val b=contour[(i+1)%contour.size]
            clip(remaining,a,b,false).takeIf{it.isNotEmpty()}?.let{outside+=it}
            remaining=clip(remaining,a,b,true);if(remaining.isEmpty())break
        }
        return outside
    }
}
