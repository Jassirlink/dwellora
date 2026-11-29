package com.dwellora.app.feature.planner.presentation

import androidx.compose.runtime.*
import com.google.android.filament.MaterialInstance
import com.dwellora.app.feature.design.domain.*
import io.github.sceneview.SceneScope
import io.github.sceneview.math.*
import kotlin.math.*

/** Procedural slab and roof surfaces; ShapeNode owns triangulation buffers and cleanup. */
@Composable
fun SceneScope.RoomEnvelope(room:PlanRoom,baseY:Float,floorMaterial:MaterialInstance,roofMaterial:MaterialInstance,removal:Float,holes:List<List<PlanPoint>> = emptyList()){
    val tag="room:${room.id}"
    if(room.outline.isEmpty() && holes.isEmpty()){
        CubeNode(size=Size(room.width,0.12f,room.depth),position=Position(room.x,baseY-0.06f,room.z),
            materialInstance=floorMaterial,apply={name=tag})
    }else{
        val path=remember(room){
            room.vertices().map{Position2(it.x-room.x,-(it.z-room.z))}
        }
        val holePoints=holes.flatten().map{Position2(it.x-room.x,-(it.z-room.z))}
        val starts=holes.indices.map{i->path.size+holes.take(i).sumOf{it.size}}
        ShapeNode(polygonPath=path+holePoints,polygonHoles=starts,rotation=Rotation(x=-90f),position=Position(room.x,baseY,room.z),
            materialInstance=floorMaterial,apply={name=tag})
        ShapeNode(polygonPath=path+holePoints,polygonHoles=starts,rotation=Rotation(x=-90f),position=Position(room.x,baseY-0.12f,room.z),
            materialInstance=floorMaterial,apply={name=tag})
        (listOf(room.vertices())+holes).forEach{points->
        points.indices.forEach{i->
            val a=points[i];val b=points[(i+1)%points.size]
            CubeNode(size=Size(a.distance(b),0.12f,0.025f),position=Position((a.x+b.x)/2,baseY-0.06f,(a.z+b.z)/2),
                rotation=Rotation(y=(-atan2(b.z-a.z,b.x-a.x)*180/PI).toFloat()),materialInstance=floorMaterial,apply={name=tag})
        }}
    }
    if(removal<0.999f){
        val roofY=baseY+2.82f+removal*6f
        when(room.roofStyle){
            RoofStyle.FLAT->{
                if(room.outline.isEmpty())CubeNode(size=Size(room.width+0.12f,0.15f,room.depth+0.12f),
                    position=Position(room.x,roofY,room.z),materialInstance=roofMaterial,apply={name=tag})
                else{
                    val path=remember(room.outline,room.width,room.depth){room.outline.map{Position2(it.x*room.width,-it.z*room.depth)}}
                    ShapeNode(polygonPath=path,rotation=Rotation(x=-90f),position=Position(room.x,roofY,room.z),
                        materialInstance=roofMaterial,apply={name=tag})
                }
            }
            RoofStyle.GABLE->{
                val width=min(room.width,room.depth)+0.24f;val depth=max(room.width,room.depth)+0.24f
                val rise=(width*0.23f).coerceIn(0.5f,1.8f)
                val pitch=(atan2(rise,width/2)*180/PI).toFloat()
                Node(position=Position(room.x,roofY,room.z),rotation=Rotation(y=if(room.width<=room.depth)0f else 90f)){
                    listOf(-1,1).forEach{sign->
                        CubeNode(size=Size(hypot(width/2,rise),0.12f,depth),position=Position(sign*width/4,rise/2,0f),
                            rotation=Rotation(z=-sign*pitch),materialInstance=roofMaterial,apply={name=tag})
                    }
                    listOf(-1,1).forEach{sign->
                        ShapeNode(polygonPath=listOf(Position2(-width/2,0f),Position2(width/2,0f),Position2(0f,rise)),
                            position=Position(0f,0f,sign*depth/2),materialInstance=roofMaterial,apply={name=tag})
                    }
                }
            }
            RoofStyle.HIP->{
                val points=room.vertices()
                val peak=PlanPoint(points.map{it.x}.average().toFloat(),points.map{it.z}.average().toFloat())
                val rise=(min(room.width,room.depth)*0.25f).coerceIn(0.5f,1.8f)
                points.indices.forEach{i->
                    val a=points[i];val b=points[(i+1)%points.size];val length=a.distance(b)
                    val ux=(b.x-a.x)/length;val uz=(b.z-a.z)/length
                    val along=(peak.x-a.x)*ux+(peak.z-a.z)*uz
                    val perpendicular=(peak.x-a.x)*-uz+(peak.z-a.z)*ux
                    Node(position=Position(a.x,roofY,a.z),rotation=Rotation(y=(-atan2(uz,ux)*180/PI).toFloat())){
                        ShapeNode(polygonPath=listOf(Position2(0f,0f),Position2(length,0f),Position2(along,hypot(perpendicular,rise))),
                            rotation=Rotation(x=(atan2(perpendicular,rise)*180/PI).toFloat()),
                            materialInstance=roofMaterial,apply={name=tag})
                    }
                }
            }
        }
    }
}
