package com.dwellora.app.feature.design.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.dwellora.app.core.media.rememberAssetBitmap
import com.dwellora.app.feature.design.domain.*
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.*

data class PlanViewport(val width:Float,val height:Float,val plotWidth:Float,val plotDepth:Float,
    val zoom:Float=1f,val panX:Float=0f,val panY:Float=0f) {
    val scale:Float get()=min((width-40).coerceAtLeast(1f)/plotWidth,(height-40).coerceAtLeast(1f)/plotDepth)*zoom
    fun screen(point:PlanPoint)=Offset(width/2+panX+point.x*scale,height/2+panY+point.z*scale)
    fun world(point:Offset)=PlanPoint((point.x-width/2-panX)/scale,(point.y-height/2-panY)/scale)
}

@Composable
fun PlanCanvas(plan:PlanDocument,floor:Int,tool:DesignTool,selectedRoom:String?,selectedWall:String?,selectedFurniture:String?,
    zoom:Float,onZoom:(Float)->Unit,onTap:(PlanPoint)->Unit,onDrag:(PlanPoint,PlanPoint)->Unit,modifier:Modifier=Modifier,interactive:Boolean=true,polygonDraft:List<PlanPoint> = emptyList()) {
    var canvasSize by remember{mutableStateOf(IntSize(1,1))}
    var pan by remember{mutableStateOf(Offset.Zero)}
    var ghost by remember{mutableStateOf<Pair<PlanPoint,PlanPoint>?>(null)}
    val blueprint=plan.blueprintFor(floor)
    val bitmap=rememberAssetBitmap(blueprint?.fileName)
    val measure=rememberTextMeasurer()
    val viewport=PlanViewport(canvasSize.width.toFloat(),canvasSize.height.toFloat(),plan.plotWidth,plan.plotDepth,zoom,pan.x,pan.y)
    val currentViewport by rememberUpdatedState(viewport)
    val tap by rememberUpdatedState(onTap);val drag by rememberUpdatedState(onDrag);val zoomCallback by rememberUpdatedState(onZoom)
    Canvas(modifier.fillMaxSize().onSizeChanged{canvasSize=it}.testTag("plan-canvas").semantics {
        contentDescription=if(interactive)"Editable floor plan. Use the room list and details controls for precise accessible edits."else"Floor plan preview. Pinch with two fingers to zoom and pan."
    }.pointerInput(tool,floor,interactive) {
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            val start=down.position
            var last=start;var moved=false;var multiple=false
            do {
                val event=awaitPointerEvent()
                if(event.changes.size>1) {
                    multiple=true
                    val factor=event.calculateZoom()
                    zoomCallback((currentViewport.zoom*factor).coerceIn(0.6f,5f))
                    pan+=event.calculatePan()
                    event.changes.forEach{it.consume()}
                } else {
                    val pointer=event.changes.firstOrNull{it.id==down.id}
                    if(pointer!=null) {
                        last=pointer.position
                        if((last-start).getDistance()>viewConfiguration.touchSlop)moved=true
                        if(moved && !multiple && interactive)ghost=currentViewport.world(start) to currentViewport.world(last)
                        if(moved)pointer.consume()
                    }
                }
            } while(event.changes.any{it.pressed})
            if(!multiple && interactive) {
                if(moved)drag(currentViewport.world(start),currentViewport.world(last)) else tap(currentViewport.world(last))
            }
            ghost=null
        }
    }) {
        drawRect(Color(0xFFF5F2E9))
        val v=viewport
        val leftTop=v.screen(PlanPoint(-plan.plotWidth/2,-plan.plotDepth/2))
        val plotSize=Size(plan.plotWidth*v.scale,plan.plotDepth*v.scale)
        drawRect(Color(0xFFEBEADF),leftTop,plotSize)
        blueprint?.let { image -> bitmap?.let { pixels ->
            val start=v.screen(PlanPoint(image.center.x-image.width/2,image.center.z-image.depth/2))
            withTransform({rotate(image.rotationDegrees,v.screen(image.center))}){drawImage(pixels,dstOffset=IntOffset(start.x.roundToInt(),start.y.roundToInt()),
                dstSize=IntSize((image.width*v.scale).roundToInt().coerceAtLeast(1),(image.depth*v.scale).roundToInt().coerceAtLeast(1)),alpha=image.opacity)
            }
        }}
        val gridStep=if(v.scale<15)5 else 1
        for(x in ceil(-plan.plotWidth/2).toInt()..kotlin.math.floor(plan.plotWidth/2).toInt() step gridStep) {
            drawLine(Color(0x229BAF9B),v.screen(PlanPoint(x.toFloat(),-plan.plotDepth/2)),v.screen(PlanPoint(x.toFloat(),plan.plotDepth/2)),1f)
        }
        for(z in ceil(-plan.plotDepth/2).toInt()..kotlin.math.floor(plan.plotDepth/2).toInt() step gridStep) {
            drawLine(Color(0x229BAF9B),v.screen(PlanPoint(-plan.plotWidth/2,z.toFloat())),v.screen(PlanPoint(plan.plotWidth/2,z.toFloat())),1f)
        }
        plan.rooms.filter{it.floor==floor}.forEach { room ->
            val start=v.screen(PlanPoint(room.x-room.width/2,room.z-room.depth/2))
            val bounds=Size(room.width*v.scale,room.depth*v.scale)
            val path=Path().apply{room.vertices().forEachIndexed{i,p->val s=v.screen(p);if(i==0)moveTo(s.x,s.y)else lineTo(s.x,s.y)};close()}
            drawPath(path,Color(room.finish.argb.toInt()).copy(alpha=if(blueprint==null)0.9f else 0.6f))
            if(room.id==selectedRoom)drawPath(path,Color(0xFFC3A47B),style=Stroke(4.dp.toPx()))
            if(bounds.width>40.dp.toPx() && bounds.height>32.dp.toPx()) {
                val label=measure.measure(room.name,TextStyle(color=Color(0xFF172B26),fontSize=11.sp),
                    maxLines=1,overflow=TextOverflow.Ellipsis,constraints=Constraints(maxWidth=(bounds.width-12).toInt().coerceAtLeast(1)))
                drawText(label,topLeft=start+Offset((bounds.width-label.size.width)/2,(bounds.height-label.size.height)/2))
                val dimensions=measure.measure(String.format(java.util.Locale.ROOT,"%.1f × %.1f m",room.width,room.depth),
                    TextStyle(color=Color(0xFF43544B),fontSize=9.sp),maxLines=1,
                    constraints=Constraints(maxWidth=(bounds.width-8).toInt().coerceAtLeast(1)))
                drawText(dimensions,topLeft=start+Offset(4.dp.toPx(),bounds.height-dimensions.size.height-4.dp.toPx()))
            }
        }
        plan.walls().filter{it.floor==floor}.forEach { wall ->
            drawLine(if(wall.id==selectedWall)Color(0xFFC38D47)else Color(0xFF263E32),v.screen(wall.a),v.screen(wall.b),
                max(2f,wall.thickness*v.scale))
        }
        plan.openings.forEach { opening ->
            val wall=plan.walls().firstOrNull{it.id==opening.wallId && it.floor==floor}?:return@forEach
            val x=wall.a.x+(wall.b.x-wall.a.x)*opening.fraction
            val z=wall.a.z+(wall.b.z-wall.a.z)*opening.fraction
            val ux=(wall.b.x-wall.a.x)/wall.length;val uz=(wall.b.z-wall.a.z)/wall.length
            val a=PlanPoint(x-ux*opening.width/2,z-uz*opening.width/2)
            val b=PlanPoint(x+ux*opening.width/2,z+uz*opening.width/2)
            drawLine(Color(0xFFF5F2E9),v.screen(a),v.screen(b),max(6f,wall.thickness*v.scale+3f))
            drawLine(if(opening.kind==OpeningKind.DOOR)Color(0xFFB3803C)else Color(0xFF559EB1),v.screen(a),v.screen(b),2.dp.toPx())
        }
        plan.furniture.forEach { item ->
            if(plan.rooms.firstOrNull{it.id==item.roomId}?.floor!=floor)return@forEach
            val w=if(item.rotation%180==0)item.kind.width else item.kind.depth
            val d=if(item.rotation%180==0)item.kind.depth else item.kind.width
            val top=v.screen(PlanPoint(item.x-w/2,item.z-d/2))
            val size=Size(w*v.scale,d*v.scale)
            drawRect(if(item.id==selectedFurniture)Color(0xFFD0A366)else Color(0xFF9E8768),top,size)
            drawRect(Color(0xFF4D4D39),top,size,style=Stroke(1.dp.toPx()))
        }
        plan.staircases.forEach{s->val lower=plan.rooms.firstOrNull{it.id==s.lowerRoomId}
            if(lower!=null && (lower.floor==floor || lower.floor+1==floor)){
                val points=s.footprint().map(v::screen)
                val path=Path().apply{points.forEachIndexed{i,p->if(i==0)moveTo(p.x,p.y)else lineTo(p.x,p.y)};close()}
                drawPath(path,if(lower.floor==floor)Color(0xFFD3B78E)else Color.White)
                drawPath(path,Color(0xFF172B26),style=Stroke(2.dp.toPx()))
                for(step in 1..15){val z=-s.run/2+step*s.run/16
                    drawLine(Color(0xFF526C58),v.screen(s.world(-s.width/2,z)),v.screen(s.world(s.width/2,z)),1.dp.toPx())}
            }
        }
        plan.services.filter{it.floor==floor}.forEach {
            drawLine(if(it.kind==ServiceKind.ELECTRICAL)Color(0xFFD89D24)else Color(0xFF3897C0),v.screen(it.a),v.screen(it.b),
                3.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(9f,6f)))
            drawCircle(Color(0xFF172B26),3.dp.toPx(),v.screen(it.a));drawCircle(Color(0xFF172B26),3.dp.toPx(),v.screen(it.b))
        }
        drawRect(Color(0xFF889A87),leftTop,plotSize,style=Stroke(1.dp.toPx()))
        if(polygonDraft.isNotEmpty()){
            polygonDraft.zipWithNext().forEach{(a,b)->drawLine(Color(0xFFC38D47),v.screen(a),v.screen(b),3.dp.toPx())}
            polygonDraft.forEachIndexed{i,p->drawCircle(if(i==0)Color(0xFF2A765E)else Color(0xFFC38D47),5.dp.toPx(),v.screen(p))}
        }
        ghost?.let { (a,b) ->
            if(tool==DesignTool.ROOM)drawRect(Color(0x883A7561),v.screen(PlanPoint(min(a.x,b.x),min(a.z,b.z))),
                Size(abs(a.x-b.x)*v.scale,abs(a.z-b.z)*v.scale),style=Stroke(2.dp.toPx()))
            else drawLine(Color(0xFFB28142),v.screen(a),v.screen(b),3.dp.toPx())
        }
    }
}

/** Read-only projection of the authored document, also used to review assistant proposals. */
@Composable
fun PlanPreview(plan:PlanDocument,floor:Int,modifier:Modifier=Modifier){
    var zoom by remember(plan.plotWidth,plan.plotDepth,floor){mutableFloatStateOf(1f)}
    PlanCanvas(plan,floor,DesignTool.SELECT,null,null,null,zoom,{zoom=it},{},{_,_->},modifier,interactive=false)
}
