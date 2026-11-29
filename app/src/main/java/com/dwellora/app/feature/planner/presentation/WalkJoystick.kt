package com.dwellora.app.feature.planner.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable
fun WalkJoystick(value:Offset,onChange:(Offset)->Unit) {
    val update by rememberUpdatedState(onChange)
    val track=MaterialTheme.colorScheme.primary.copy(alpha=.13f)
    val knob=MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(112.dp).testTag("walk-joystick").semantics{contentDescription="Drag the movement stick. Step buttons also provide accessible movement."}
        .pointerInput(Unit){
            fun move(point:Offset){
                val radius=min(size.width,size.height)*.4f
                val delta=(point-Offset(size.width/2f,size.height/2f))/radius
                val length=hypot(delta.x,delta.y)
                update(if(length>1f)delta/length else delta)
            }
            detectDragGestures(onDragStart={move(it)},onDragEnd={update(Offset.Zero)},onDragCancel={update(Offset.Zero)}){change,_->
                change.consume();move(change.position)
            }
        }) {
        val radius=size.minDimension*.4f
        drawCircle(track,radius)
        drawLine(knob.copy(alpha=.2f),center-Offset(radius*.6f,0f),center+Offset(radius*.6f,0f),1.dp.toPx())
        drawLine(knob.copy(alpha=.2f),center-Offset(0f,radius*.6f),center+Offset(0f,radius*.6f),1.dp.toPx())
        drawCircle(knob,20.dp.toPx(),center+value*radius*.65f)
    }
}
