package com.dwellora.app.feature.transfer.domain

import com.dwellora.app.feature.design.domain.*
import kotlin.math.*

data class StructureModel(val obj:String,val mtl:String)

/** Wavefront structure in metres, Y up. Uses the editor's footprints and wall/opening solver. */
object StructureModelExport {
    private data class V(val x:Float,val y:Float,val z:Float)
    fun generate(plan:PlanDocument):StructureModel {
        PlanRules.requireValid(plan)
        val output=StringBuilder("# Dwellora structure · metres · Y up\n# Schematic slabs, walls/openings and roofs; no furniture/services.\nmtllib dwellora.mtl\ns off\n")
        var count=0
        fun mesh(name:String,material:String,vertices:List<V>,faces:List<List<Int>>) {
            output.append("o ").append(name.replace(Regex("[^a-zA-Z0-9_-]"),"_").take(100)).append('\n')
            output.append("usemtl $material\n")
            vertices.forEach{output.append("v ${it.x} ${it.y} ${it.z}\n")}
            faces.forEach{face->output.append("f ").append(face.joinToString(" "){(count+it+1).toString()}).append('\n')}
            count+=vertices.size
        }
        fun box(name:String,material:String,x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,yaw:Float=0f) {
            val angle=yaw*PI.toFloat()/180
            val vertices=listOf(V(-w/2,-h/2,-d/2),V(w/2,-h/2,-d/2),V(w/2,h/2,-d/2),V(-w/2,h/2,-d/2),
                V(-w/2,-h/2,d/2),V(w/2,-h/2,d/2),V(w/2,h/2,d/2),V(-w/2,h/2,d/2)).map{v->
                V(x+v.x*cos(angle)+v.z*sin(angle),y+v.y,z-v.x*sin(angle)+v.z*cos(angle))}
            mesh(name,material,vertices,listOf(listOf(0,3,2,1),listOf(4,5,6,7),listOf(0,1,5,4),listOf(3,7,6,2),listOf(0,4,7,3),listOf(1,2,6,5)))
        }
        plan.rooms.forEach{room->
            val points=room.vertices();val n=points.size;val base=room.floor*3f
            val triangles=StairGeometry.floorTriangles(plan,room)
            val vertices=triangles.flatMap{triangle->triangle.map{V(it.x,base,it.z)}+triangle.map{V(it.x,base-.12f,it.z)}}
            val faces=triangles.indices.flatMap{i->val o=i*6;listOf(listOf(0,2,1),listOf(3,4,5),listOf(0,1,4,3),listOf(1,2,5,4),listOf(2,0,3,5)).map{it.map{v->v+o}}}
            mesh("floor_${room.id}","floor_${room.finish.name}",vertices,faces)
            val y=base+2.82f
            if(plan.staircases.none{it.lowerRoomId==room.id})when(room.roofStyle) {
                RoofStyle.FLAT->{
                    if(room.outline.isEmpty())box("roof_${room.id}","roof",room.x,y,room.z,room.width+.12f,.15f,room.depth+.12f)
                    else mesh("roof_${room.id}","roof",points.map{V(it.x,y,it.z)},PolygonGeometry.triangulate(points).chunked(3).map{it.reversed()})
                }
                RoofStyle.HIP->{
                    val peak=V(points.map{it.x}.average().toFloat(),y+(min(room.width,room.depth)*.25f).coerceIn(.5f,1.8f),points.map{it.z}.average().toFloat())
                    val faces=points.indices.map{i->val j=(i+1)%n;if(PolygonGeometry.signedArea(points)>0)listOf(j,i,n)else listOf(i,j,n)}
                    mesh("roof_${room.id}","roof",points.map{V(it.x,y,it.z)}+peak,faces)
                }
                RoofStyle.GABLE->{
                    val width=min(room.width,room.depth)+.24f;val depth=max(room.width,room.depth)+.24f
                    val rise=(width*.23f).coerceIn(.5f,1.8f)
                    val angle=if(room.width<=room.depth)0f else PI.toFloat()/2
                    val local=listOf(V(-width/2,0f,-depth/2),V(width/2,0f,-depth/2),V(0f,rise,-depth/2),
                        V(-width/2,0f,depth/2),V(width/2,0f,depth/2),V(0f,rise,depth/2))
                    val vertices=local.map{v->V(room.x+v.x*cos(angle)+v.z*sin(angle),y+v.y,room.z-v.x*sin(angle)+v.z*cos(angle))}
                    mesh("roof_${room.id}","roof",vertices,listOf(listOf(0,3,5,2),listOf(2,5,4,1),listOf(0,2,1),listOf(3,4,5)))
                }
            }
        }
        plan.staircases.forEach{s->val floor=plan.rooms.first{it.id==s.lowerRoomId}.floor
            repeat(StairGeometry.STEPS){i->val h=(i+1)*3f/StairGeometry.STEPS;val point=s.world(0f,-s.run/2+(i+.5f)*s.run/StairGeometry.STEPS)
                box("stair_${s.id}_$i","timber",point.x,floor*3f+h/2,point.z,s.width,h,s.run/StairGeometry.STEPS,s.rotation.toFloat())}
        }
        WallGeometry.boxes(plan).forEachIndexed{i,wall->box("wall_$i","wall",wall.x,wall.floor*3f+wall.y,wall.z,wall.width,wall.height,wall.depth,wall.yaw)}
        fun material(name:String,argb:Long)=buildString {
            val r=((argb shr 16)and 255)/255f;val g=((argb shr 8)and 255)/255f;val b=(argb and 255)/255f
            append("newmtl $name\nKd $r $g $b\nKa 0.05 0.05 0.05\nKs 0.05 0.05 0.05\nNs 12\nd 1\nillum 2\n\n")
        }
        val mtl=material("wall",plan.wallFinish.argb)+material("roof",0xFF526C58)+material("timber",0xFF947C5D)+FloorFinish.entries.joinToString(""){material("floor_${it.name}",it.argb)}
        return StructureModel(output.toString(),mtl)
    }
}
