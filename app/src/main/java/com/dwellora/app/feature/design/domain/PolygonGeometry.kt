package com.dwellora.app.feature.design.domain

import kotlin.math.*

/** Robust bounded planar operations. Coordinates are metres in the X/Z plane. */
object PolygonGeometry {
    private const val EPS=0.0001f
    fun cross(a:PlanPoint,b:PlanPoint,c:PlanPoint):Float=(b.x-a.x)*(c.z-a.z)-(b.z-a.z)*(c.x-a.x)
    fun signedArea(points:List<PlanPoint>):Float = points.indices.sumOf{i->
        val a=points[i];val b=points[(i+1)%points.size];(a.x.toDouble()*b.z-b.x.toDouble()*a.z)
    }.toFloat()/2
    fun area(points:List<PlanPoint>)=abs(signedArea(points))
    fun onSegment(p:PlanPoint,a:PlanPoint,b:PlanPoint):Boolean=
        abs(cross(a,b,p))<=EPS*max(1f,a.distance(b)) && p.x>=min(a.x,b.x)-EPS && p.x<=max(a.x,b.x)+EPS &&
            p.z>=min(a.z,b.z)-EPS && p.z<=max(a.z,b.z)+EPS
    fun contains(points:List<PlanPoint>,point:PlanPoint,boundary:Boolean=true):Boolean{
        if(points.size<3)return false
        var inside=false
        for(i in points.indices){
            val a=points[i];val b=points[(i+1)%points.size]
            if(onSegment(point,a,b))return boundary
            if((a.z>point.z)!=(b.z>point.z) &&
                point.x<(b.x-a.x)*(point.z-a.z)/(b.z-a.z)+a.x)inside=!inside
        }
        return inside
    }
    fun properIntersection(a:PlanPoint,b:PlanPoint,c:PlanPoint,d:PlanPoint):Boolean{
        val abC=cross(a,b,c);val abD=cross(a,b,d);val cdA=cross(c,d,a);val cdB=cross(c,d,b)
        return ((abC>EPS && abD< -EPS)||(abC< -EPS && abD>EPS)) &&
            ((cdA>EPS && cdB< -EPS)||(cdA< -EPS && cdB>EPS))
    }
    fun segmentIntersection(a:PlanPoint,b:PlanPoint,c:PlanPoint,d:PlanPoint):PlanPoint?{
        val rx=b.x-a.x;val rz=b.z-a.z;val sx=d.x-c.x;val sz=d.z-c.z
        val denominator=rx*sz-rz*sx
        if(abs(denominator)<EPS)return null
        val t=((c.x-a.x)*sz-(c.z-a.z)*sx)/denominator
        val u=((c.x-a.x)*rz-(c.z-a.z)*rx)/denominator
        return if(t in -EPS..1f+EPS && u in -EPS..1f+EPS)PlanPoint(a.x+t*rx,a.z+t*rz)else null
    }
    fun isSimple(points:List<PlanPoint>):Boolean{
        if(points.size !in 3..32 || points.any{!it.x.isFinite() || !it.z.isFinite()} || area(points)<0.01f)return false
        for(i in points.indices){
            val a=points[i];val b=points[(i+1)%points.size]
            if(a.distance(b)<0.05f)return false
            for(j in i+1 until points.size){
                if(j==i+1 || (i==0 && j==points.lastIndex))continue
                val c=points[j];val d=points[(j+1)%points.size]
                if(properIntersection(a,b,c,d) || onSegment(a,c,d)||onSegment(b,c,d)||onSegment(c,a,b)||onSegment(d,a,b))return false
            }
        }
        return true
    }
    fun isConvex(points:List<PlanPoint>):Boolean{
        var sign=0
        for(i in points.indices){
            val value=cross(points[i],points[(i+1)%points.size],points[(i+2)%points.size])
            if(abs(value)>EPS){
                val current=if(value>0)1 else -1
                if(sign!=0 && sign!=current)return false
                sign=current
            }
        }
        return sign!=0
    }
    /** Ear clipping returns counter-clockwise triangles in the X/Z plane. */
    fun triangulate(points:List<PlanPoint>):List<Int>{
        require(isSimple(points)){"A room outline must be a simple polygon."}
        val remaining=(if(signedArea(points)>0)points.indices.toList()else points.indices.reversed().toList()).toMutableList()
        val result=mutableListOf<Int>()
        var guard=0
        fun inTriangle(p:PlanPoint,a:PlanPoint,b:PlanPoint,c:PlanPoint)=
            cross(a,b,p)>= -EPS && cross(b,c,p)>= -EPS && cross(c,a,p)>= -EPS
        while(remaining.size>3){
            var clipped=false
            for(i in remaining.indices){
                val a=remaining[(i+remaining.size-1)%remaining.size];val b=remaining[i];val c=remaining[(i+1)%remaining.size]
                if(cross(points[a],points[b],points[c])<=EPS)continue
                if(remaining.any{it!=a && it!=b && it!=c && inTriangle(points[it],points[a],points[b],points[c])})continue
                result+=listOf(a,b,c);remaining.removeAt(i);clipped=true;break
            }
            require(clipped && ++guard<100){"This outline cannot be triangulated. Remove duplicate or collinear corners."}
        }
        result+=remaining
        return result
    }
    fun interiorPoint(points:List<PlanPoint>):PlanPoint{
        val triangles=triangulate(points)
        var best=PlanPoint(0f,0f);var largest= -1f
        for(i in triangles.indices step 3){
            val a=points[triangles[i]];val b=points[triangles[i+1]];val c=points[triangles[i+2]]
            val area=abs(cross(a,b,c))
            if(area>largest){largest=area;best=PlanPoint((a.x+b.x+c.x)/3,(a.z+b.z+c.z)/3)}
        }
        return best
    }
    fun overlaps(a:List<PlanPoint>,b:List<PlanPoint>):Boolean{
        if(a.any{contains(b,it,false)} || b.any{contains(a,it,false)})return true
        for(i in a.indices)for(j in b.indices)if(properIntersection(a[i],a[(i+1)%a.size],b[j],b[(j+1)%b.size]))return true
        return contains(a,interiorPoint(b),false) || contains(b,interiorPoint(a),false)
    }
    fun footprintFits(room:PlanRoom,x:Float,z:Float,width:Float,depth:Float):Boolean{
        val corners=listOf(PlanPoint(x-width/2,z-depth/2),PlanPoint(x+width/2,z-depth/2),
            PlanPoint(x+width/2,z+depth/2),PlanPoint(x-width/2,z+depth/2))
        val polygon=room.vertices()
        return corners.all{contains(polygon,it)} && corners.indices.none{i->
            polygon.indices.any{j->properIntersection(corners[i],corners[(i+1)%4],polygon[j],polygon[(j+1)%polygon.size])}}
    }
    fun fromWorldPoints(id:String,name:String,type:com.dwellora.app.feature.projects.domain.RoomType,floor:Int,points:List<PlanPoint>):PlanRoom{
        val clean=points.toMutableList()
        if(clean.size>1 && clean.first().distance(clean.last())<0.001f)clean.removeAt(clean.lastIndex)
        var changed=true
        while(changed && clean.size>3){
            changed=false
            for(i in clean.indices)if(abs(cross(clean[(i+clean.size-1)%clean.size],clean[i],clean[(i+1)%clean.size]))<EPS){
                clean.removeAt(i);changed=true;break
            }
        }
        require(isSimple(clean)){"Use 3–32 distinct corners without crossing edges."}
        val minX=clean.minOf{it.x};val maxX=clean.maxOf{it.x};val minZ=clean.minOf{it.z};val maxZ=clean.maxOf{it.z}
        val width=maxX-minX;val depth=maxZ-minZ;val x=(minX+maxX)/2;val z=(minZ+maxZ)/2
        require(width>=0.8f && depth>=0.8f){"A room needs a bounding width and depth of at least 0.8 m."}
        return PlanRoom(id,name,type,floor,x,z,width,depth,outline=clean.map{PlanPoint((it.x-x)/width,(it.z-z)/depth)})
    }
}
