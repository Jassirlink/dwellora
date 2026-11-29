package com.dwellora.app.feature.design.domain

import kotlin.math.*

data class BlueprintDetection(val image:BlueprintReference,val rooms:List<DetectedRoom>)
data class DetectedRoom(val room:PlanRoom,val boundaryFit:Float)

fun PlanDocument.withDetectedRooms(floor:Int,detected:List<PlanRoom>,replace:Boolean):PlanDocument {
    if(!replace)return copy(rooms=rooms+detected)
    val ids=rooms.filter{it.floor==floor}.map{it.id}.toSet()
    val walls=walls().filter{it.floor==floor}.map{it.id}.toSet()
    return copy(rooms=rooms.filter{it.floor!=floor}+detected,extraWalls=extraWalls.filter{it.floor!=floor},
        openings=openings.filterNot{it.wallId in walls},furniture=furniture.filterNot{it.roomId in ids},services=services.filter{it.floor!=floor})
}

data class RasterRoomCandidate(val left:Int,val top:Int,val right:Int,val bottom:Int,val boundaryFit:Float) {
    fun room(id:String,name:String,image:BlueprintReference,sampleWidth:Int,sampleHeight:Int):PlanRoom {
        val angle=image.rotationDegrees*PI.toFloat()/180
        val points=listOf(PlanPoint(left.toFloat(),top.toFloat()),PlanPoint(right.toFloat(),top.toFloat()),
            PlanPoint(right.toFloat(),bottom.toFloat()),PlanPoint(left.toFloat(),bottom.toFloat())).map{p->
            val x=(p.x/sampleWidth-.5f)*image.width;val z=(p.z/sampleHeight-.5f)*image.depth
            PlanPoint(image.center.x+x*cos(angle)-z*sin(angle),image.center.z+x*sin(angle)+z*cos(angle))
        }
        val room=PolygonGeometry.fromWorldPoints(id,name,com.dwellora.app.feature.projects.domain.RoomType.LIVING,image.floor,points)
        return if(abs(sin(angle))<.0001f || abs(cos(angle))<.0001f)room.copy(outline=emptyList())else room
    }
}

/** Bounded, deterministic image processing for enclosed rectangular spaces. No OCR/model inference. */
object RasterRoomDetector {
    fun detect(width:Int,height:Int,luminance:IntArray,threshold:Int=125,bridgePixels:Int=8,
        minSidePixels:Int=8,minAreaPixels:Int=120):List<RasterRoomCandidate> {
        require(width in 8..512 && height in 8..512 && luminance.size==width*height)
        require(threshold in 20..230 && bridgePixels in 0..24 && minSidePixels>=2 && minAreaPixels>=4)
        val dark=BooleanArray(luminance.size){luminance[it]<threshold}
        val wall=dark.copyOf()
        // Bridge short white gaps only between dark segments on the same axis (e.g. door symbols).
        if(bridgePixels>0) {
            for(y in 0 until height){var last=-1
                for(x in 0 until width)if(dark[y*width+x]){
                    if(last>=0 && x-last-1<=bridgePixels)for(v in last+1 until x)wall[y*width+v]=true
                    last=x
                }
            }
            for(x in 0 until width){var last=-1
                for(y in 0 until height)if(dark[y*width+x]){
                    if(last>=0 && y-last-1<=bridgePixels)for(v in last+1 until y)wall[v*width+x]=true
                    last=y
                }
            }
        }
        val visited=BooleanArray(wall.size)
        val queue=IntArray(wall.size)
        val result=mutableListOf<RasterRoomCandidate>()
        for(start in wall.indices)if(!wall[start] && !visited[start]) {
            var head=0;var tail=1;queue[0]=start;visited[start]=true
            var minX=width;var maxX=0;var minY=height;var maxY=0;var outside=false
            fun add(index:Int){if(!wall[index] && !visited[index]){visited[index]=true;queue[tail++]=index}}
            while(head<tail) {
                val index=queue[head++];val x=index%width;val y=index/width
                minX=min(minX,x);maxX=max(maxX,x);minY=min(minY,y);maxY=max(maxY,y)
                if(x==0 || y==0 || x==width-1 || y==height-1)outside=true
                if(x>0)add(index-1);if(x+1<width)add(index+1)
                if(y>0)add(index-width);if(y+1<height)add(index+width)
            }
            val w=maxX-minX+1;val h=maxY-minY+1
            val fit=tail.toFloat()/(w*h)
            if(!outside && w>=minSidePixels && h>=minSidePixels && tail>=minAreaPixels && fit>=.78f)
                result+=RasterRoomCandidate(minX,minY,maxX+1,maxY+1,fit)
        }
        return result.sortedByDescending{(it.right-it.left)*(it.bottom-it.top)}.take(48)
            .sortedWith(compareBy({it.top},{it.left}))
    }
}
