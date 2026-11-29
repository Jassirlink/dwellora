package com.dwellora.app.feature.transfer.data

import android.graphics.*
import android.graphics.pdf.PdfDocument
import com.dwellora.app.feature.build.domain.ProjectWorkspace
import com.dwellora.app.feature.design.domain.*
import java.io.OutputStream
import java.util.Locale
import kotlin.math.*

/** Vector PDF drawn directly from saved geometry. Every page remains useful without images. */
object PlanPdf {
    fun write(workspace:ProjectWorkspace,output:OutputStream) {
        PlanRules.requireValid(workspace.plan)
        val document=PdfDocument()
        try {
            val plan=workspace.plan
            val pages=(0 until plan.floorCount).flatMap{floor->plan.rooms.filter{it.floor==floor}.chunked(16).ifEmpty{listOf(emptyList())}.map{floor to it}}
            pages.forEachIndexed{pageIndex,(floor,legend)->
                val page=document.startPage(PdfDocument.PageInfo.Builder(842,595,pageIndex+1).create())
                val canvas=page.canvas;canvas.drawColor(Color.WHITE)
                val ink=Color.rgb(23,43,38)
                val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=ink}
                fun label(text:String,x:Float,y:Float,size:Float=10f,bold:Boolean=false,maxWidth:Float=810f-x){
                    paint.style=Paint.Style.FILL;paint.color=ink;paint.textSize=size
                    paint.typeface=if(bold)Typeface.create("sans-serif",Typeface.BOLD)else Typeface.create("sans-serif",Typeface.NORMAL)
                    val clean=text.replace(Regex("[\\r\\n\\t]")," ")
                    val value=if(paint.measureText(clean)<=maxWidth)clean else clean.take(paint.breakText(clean,true,(maxWidth-paint.measureText("…")).coerceAtLeast(1f),null))+"…"
                    canvas.drawText(value,x,y,paint)
                }
                label("DWELLORA",32f,34f,12f,true)
                label(workspace.project.name,32f,61f,20f,true,560f)
                label(if(floor==0)"Ground floor"else"Floor $floor",620f,34f,14f,true)
                label("Vector plan · dimensions in metres",620f,53f,9f)
                val box=RectF(32f,85f,584f,510f)
                val scale=min(box.width()/plan.plotWidth,box.height()/plan.plotDepth)
                fun x(value:Float)=box.centerX()+value*scale
                fun z(value:Float)=box.centerY()+value*scale
                paint.color=Color.rgb(245,242,233);canvas.drawRect(x(-plan.plotWidth/2),z(-plan.plotDepth/2),x(plan.plotWidth/2),z(plan.plotDepth/2),paint)
                plan.rooms.filter{it.floor==floor}.forEach{room->
                    val path=Path().apply{room.vertices().forEachIndexed{i,p->if(i==0)moveTo(x(p.x),z(p.z))else lineTo(x(p.x),z(p.z))};close()}
                    paint.style=Paint.Style.FILL;paint.color=room.finish.argb.toInt();canvas.drawPath(path,paint)
                }
                plan.staircases.forEach{stair->
                    val lower=plan.rooms.first{it.id==stair.lowerRoomId}
                    if(floor==lower.floor || floor==lower.floor+1){
                        val path=Path().apply{stair.footprint().forEachIndexed{i,p->if(i==0)moveTo(x(p.x),z(p.z))else lineTo(x(p.x),z(p.z))};close()}
                        paint.style=Paint.Style.FILL;paint.color=if(floor==lower.floor)Color.rgb(195,164,123)else Color.WHITE;canvas.drawPath(path,paint)
                        paint.style=Paint.Style.STROKE;paint.color=ink;paint.strokeWidth=1f;canvas.drawPath(path,paint)
                        repeat(StairGeometry.STEPS){i->val a=stair.world(-stair.width/2,-stair.run/2+i*stair.run/StairGeometry.STEPS);val b=stair.world(stair.width/2,-stair.run/2+i*stair.run/StairGeometry.STEPS)
                            canvas.drawLine(x(a.x),z(a.z),x(b.x),z(b.z),paint)}
                    }
                }
                paint.style=Paint.Style.STROKE;paint.strokeCap=Paint.Cap.BUTT;paint.color=ink
                plan.walls().filter{it.floor==floor}.forEach{wall->paint.strokeWidth=max(1f,wall.thickness*scale);canvas.drawLine(x(wall.a.x),z(wall.a.z),x(wall.b.x),z(wall.b.z),paint)}
                plan.openings.forEach{opening->plan.walls().firstOrNull{it.id==opening.wallId && it.floor==floor}?.let{wall->
                    val half=opening.width/2/wall.length
                    val a=WallGeometry.point(wall,opening.fraction-half);val b=WallGeometry.point(wall,opening.fraction+half)
                    paint.color=Color.WHITE;paint.strokeWidth=max(2f,wall.thickness*scale+1);canvas.drawLine(x(a.x),z(a.z),x(b.x),z(b.z),paint)
                    if(opening.kind==OpeningKind.WINDOW){paint.color=Color.rgb(50,122,146);paint.strokeWidth=1f;canvas.drawLine(x(a.x),z(a.z),x(b.x),z(b.z),paint)}
                }}
                val rooms=plan.rooms.filter{it.floor==floor}
                rooms.forEachIndexed{i,room->val point=room.interiorPoint();label((i+1).toString(),x(point.x)-3,z(point.z)+3,10f,true)}
                label("ROOM SCHEDULE",615f,92f,11f,true)
                legend.forEach{room->
                    val i=rooms.indexOf(room)
                    val y=113f+legend.indexOf(room)*23
                    label("${i+1}. ${room.name.take(25)}",615f,y,10f,true)
                    label(String.format(Locale.US,"%.2f × %.2f m · %.2f m²",room.width,room.depth,room.area),615f,y+11,8f)
                }
                label("${String.format(Locale.US,"%.2f",rooms.sumOf{it.area.toDouble()})} m² total on this floor",615f,495f,10f,true)
                val barMetres=when{plan.plotWidth>50->10f;plan.plotWidth>20->5f;else->2f}
                paint.color=ink;paint.style=Paint.Style.STROKE;paint.strokeWidth=2f
                canvas.drawLine(32f,539f,32f+barMetres*scale,539f,paint)
                label("${barMetres.toInt()} m",32f,553f,9f)
                label("Concept plan · verify measurements and engineering before construction.",235f,541f,9f)
                label("Saved design revision ${plan.revision} · Page ${pageIndex+1} of ${pages.size}",235f,555f,9f)
                document.finishPage(page)
            }
            document.writeTo(output)
        } finally {document.close()}
    }
}
