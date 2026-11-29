package com.dwellora.app.feature.design.domain

import kotlin.math.*

data class WallBox(val id:String,val floor:Int,val x:Float,val y:Float,val z:Float,
    val width:Float,val height:Float,val depth:Float,val roomId:String?,val yaw:Float=0f)

/** Union collinear spans of any orientation, then subtract all applicable door/window voids. */
object WallGeometry {
    private data class LineKey(val floor:Int,val angle:Int,val offset:Int)
    private data class Basis(val ux:Float,val uz:Float,val nx:Float,val nz:Float,val offset:Float)
    private fun basis(wall:PlanWall):Basis{
        var ux=(wall.b.x-wall.a.x)/wall.length;var uz=(wall.b.z-wall.a.z)/wall.length
        if(ux< -0.00001f || (abs(ux)<0.00001f && uz<0)){ux=-ux;uz=-uz}
        val nx=-uz;val nz=ux
        return Basis(ux,uz,nx,nz,nx*wall.a.x+nz*wall.a.z)
    }
    fun boxes(plan:PlanDocument):List<WallBox>{
        val walls=plan.walls();val result=mutableListOf<WallBox>()
        walls.filter{it.length>0.001f}.groupBy{wall->
            val b=basis(wall);LineKey(wall.floor,(atan2(b.uz,b.ux)*10000).roundToInt(),(b.offset*1000).roundToInt())
        }.forEach{(key,group)->
            val axis=basis(group.first())
            fun projection(p:PlanPoint)=p.x*axis.ux+p.z*axis.uz
            val spans=group.map{min(projection(it.a),projection(it.b)) to max(projection(it.a),projection(it.b))}
            val sorted=spans.sortedBy{it.first};val merged=mutableListOf<Pair<Float,Float>>()
            sorted.forEach{span->
                if(merged.isNotEmpty() && span.first<=merged.last().second+0.001f)
                    merged[merged.lastIndex]=merged.last().first to max(merged.last().second,span.second)
                else merged+=span
            }
            val voids=plan.openings.mapNotNull{o->
                val wall=walls.firstOrNull{it.id==o.wallId}?:return@mapNotNull null
                if(wall !in group)return@mapNotNull null
                val center=projection(wall.a)+(projection(wall.b)-projection(wall.a))*o.fraction
                Void(center-o.width/2,center+o.width/2,o.sill,o.sill+o.height)
            }
            merged.forEach{(start,end)->
                val cuts=(listOf(start,end)+spans.flatMap{listOf(it.first,it.second)}+
                    voids.flatMap{listOf(it.start,it.end)}).map{it.coerceIn(start,end)}.distinct().sorted()
                cuts.zipWithNext().filter{it.second-it.first>0.001f}.forEach{(a,b)->
                    val mid=(a+b)/2
                    val owners=group.filter{mid in min(projection(it.a),projection(it.b))-0.001f..max(projection(it.a),projection(it.b))+0.001f}
                    val height=owners.maxOfOrNull{it.height}?:2.8f;val thickness=owners.maxOfOrNull{it.thickness}?:0.12f
                    val gaps=voids.filter{mid>it.start && mid<it.end}.sortedBy{it.bottom}
                    var y=0f
                    fun add(low:Float,high:Float){
                        if(high-low<=0.001f)return
                        val vertical=abs(axis.ux)<0.00001f;val horizontal=abs(axis.uz)<0.00001f
                        result+=WallBox("wall:${result.size}",key.floor,axis.ux*mid+axis.nx*axis.offset,(low+high)/2,
                            axis.uz*mid+axis.nz*axis.offset,if(vertical)thickness else b-a,high-low,
                            if(vertical)b-a else thickness,owners.firstOrNull()?.roomId,
                            if(vertical || horizontal)0f else (-atan2(axis.uz,axis.ux)*180/PI).toFloat())
                    }
                    gaps.forEach{gap->add(y,gap.bottom.coerceAtMost(height));y=max(y,gap.top)}
                    add(y,height)
                }
            }
        }
        return result
    }
    private data class Void(val start:Float,val end:Float,val bottom:Float,val top:Float)
    fun nearestWall(plan:PlanDocument,floor:Int,point:PlanPoint,tolerance:Float):PlanWall?=
        plan.walls().filter{it.floor==floor}.minByOrNull{distanceTo(it,point)}?.takeIf{distanceTo(it,point)<=tolerance}
    fun fraction(wall:PlanWall,point:PlanPoint):Float{
        val dx=wall.b.x-wall.a.x;val dz=wall.b.z-wall.a.z
        return (((point.x-wall.a.x)*dx+(point.z-wall.a.z)*dz)/(dx*dx+dz*dz)).coerceIn(0f,1f)
    }
    fun point(wall:PlanWall,fraction:Float)=PlanPoint(wall.a.x+(wall.b.x-wall.a.x)*fraction,wall.a.z+(wall.b.z-wall.a.z)*fraction)
    fun distanceTo(wall:PlanWall,point:PlanPoint)=point.distance(WallGeometry.point(wall,fraction(wall,point)))
}
