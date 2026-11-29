package com.dwellora.app.feature.design.domain

import kotlin.math.abs

object FurniturePlacement {
    fun blocksDoor(plan:PlanDocument,item:PlanFurniture,door:PlanOpening):Boolean {
        if(door.kind!=OpeningKind.DOOR)return false
        val room=plan.rooms.firstOrNull{it.id==item.roomId}?:return false
        val wall=plan.walls().firstOrNull{it.id==door.wallId && it.floor==room.floor}?:return false
        val width=if(item.rotation%180==0)item.kind.width else item.kind.depth
        val depth=if(item.rotation%180==0)item.kind.depth else item.kind.width
        val ux=(wall.b.x-wall.a.x)/wall.length;val uz=(wall.b.z-wall.a.z)/wall.length
        val centre=WallGeometry.point(wall,door.fraction)
        val along=abs((item.x-centre.x)*ux+(item.z-centre.z)*uz)
        val normal=abs((item.x-centre.x)*-uz+(item.z-centre.z)*ux)
        return along<door.width/2+(abs(ux)*width+abs(uz)*depth)/2+.1f &&
            normal<(abs(uz)*width+abs(ux)*depth)/2+.75f
    }
    fun firstFit(plan:PlanDocument,roomId:String,kind:FurnitureKind):PlanFurniture? {
        val room=plan.rooms.firstOrNull{it.id==roomId}?:return null
        for(rotation in listOf(0,90)){
            val width=if(rotation==0)kind.width else kind.depth
            val depth=if(rotation==0)kind.depth else kind.width
            if(width+.5f>room.width || depth+.5f>room.depth)continue
            for(iz in 0..12)for(ix in 0..12){
                val x=room.x-room.width/2+.25f+width/2+ix*(room.width-width-.5f)/12
                val z=room.z-room.depth/2+.25f+depth/2+iz*(room.depth-depth-.5f)/12
                if(!PolygonGeometry.footprintFits(room,x,z,width,depth))continue
                if(plan.furniture.filter{it.roomId==room.id}.any{other->
                    val w=if(other.rotation%180==0)other.kind.width else other.kind.depth
                    val d=if(other.rotation%180==0)other.kind.depth else other.kind.width
                    abs(other.x-x)<(width+w)/2+.15f && abs(other.z-z)<(depth+d)/2+.15f
                })continue
                val candidate=PlanFurniture("candidate",room.id,kind,x,z,rotation)
                if(plan.openings.any{blocksDoor(plan,candidate,it)})continue
                return candidate.copy(id=java.util.UUID.randomUUID().toString())
            }
        }
        return null
    }
}
