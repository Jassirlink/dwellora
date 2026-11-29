package com.dwellora.app.feature.build.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dwellora.app.core.media.rememberAssetBitmap
import com.dwellora.app.feature.build.domain.*
import kotlin.math.roundToInt

@Composable
fun PhotoComparison(dream:SitePhoto,reality:SitePhoto,busy:Boolean,proposal:PhotoProposal?,onSuggest:()->Unit,onSave:(PhotoAlignment)->Unit){
    val dreamImage=rememberAssetBitmap(dream.fileName);val realityImage=rememberAssetBitmap(reality.fileName)
    val saved=reality.alignment?.takeIf{it.referencePhotoId==dream.id}
    var fraction by rememberSaveable(dream.id,reality.id){mutableFloatStateOf(.5f)}
    var expanded by rememberSaveable(dream.id,reality.id){mutableStateOf(false)}
    var dx by rememberSaveable(dream.id,reality.id,saved){mutableFloatStateOf(saved?.dx?:0f)}
    var dy by rememberSaveable(dream.id,reality.id,saved){mutableFloatStateOf(saved?.dy?:0f)}
    var zoom by rememberSaveable(dream.id,reality.id,saved){mutableFloatStateOf(saved?.scale?:1f)}
    var rotation by rememberSaveable(dream.id,reality.id,saved){mutableFloatStateOf(saved?.rotation?:0f)}
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
        Surface(shape=RoundedCornerShape(20.dp)){
            Box(Modifier.fillMaxWidth().aspectRatio(1.6f).clipToBounds()){
                realityImage?.let{Image(it,"Aligned reality photograph",Modifier.fillMaxSize().graphicsLayer{
                    translationX=size.width*dx;translationY=size.height*dy;scaleX=zoom;scaleY=zoom;rotationZ=rotation
                },contentScale=ContentScale.Crop)}
                dreamImage?.let{Image(it,"Dream photograph",Modifier.fillMaxSize().drawWithContent{
                    clipRect(right=size.width*fraction){this@drawWithContent.drawContent()}
                },contentScale=ContentScale.Crop)}
                Row(Modifier.fillMaxWidth().padding(10.dp),horizontalArrangement=Arrangement.SpaceBetween){
                    Surface(shape=RoundedCornerShape(8.dp)){Text("Dream",Modifier.padding(6.dp))}
                    Surface(shape=RoundedCornerShape(8.dp)){Text("Reality",Modifier.padding(6.dp))}
                }
                if(dreamImage==null || realityImage==null)Text("Loading photographs…",Modifier.padding(top=55.dp,start=12.dp))
            }
        }
        Slider(fraction,{fraction=it},valueRange=0f..1f,modifier=Modifier.semantics{contentDescription="Dream and reality comparison"})
        Text("Slide to compare · 16:10 common frame",style=MaterialTheme.typography.bodySmall)
        TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Close alignment controls"else"Align photographs")}
        if(expanded){
            Text("Adjust the reality image. Saved alignment applies only to this dream/reality pair.",style=MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick=onSuggest,enabled=!busy && dreamImage!=null && realityImage!=null){Text("Suggest translation offline")}
            proposal?.takeIf{it.realityId==reality.id && it.suggestion.alignment.referencePhotoId==dream.id}?.let{p->
                Text("Edge correlation ${(p.suggestion.correlation*100).roundToInt()}% · review before saving",style=MaterialTheme.typography.bodySmall)
                TextButton(onClick={val a=p.suggestion.alignment;dx=a.dx;dy=a.dy;zoom=a.scale;rotation=a.rotation}){Text("Preview suggested alignment")}
            }
            AlignmentControl("Horizontal shift · ${(dx*100).roundToInt()}%",dx,-0.3f..0.3f){dx=it}
            AlignmentControl("Vertical shift · ${(dy*100).roundToInt()}%",dy,-0.3f..0.3f){dy=it}
            AlignmentControl("Scale · ${(zoom*100).roundToInt()}%",zoom,.8f..1.5f){zoom=it}
            AlignmentControl("Rotation · ${rotation.roundToInt()}°",rotation,-15f..15f){rotation=it}
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                TextButton(onClick={dx=0f;dy=0f;zoom=1f;rotation=0f},enabled=!busy){Text("Reset preview")}
                Button(onClick={onSave(PhotoAlignment(dream.id,dx,dy,zoom,rotation))},enabled=!busy){Text("Save alignment")}
            }
            Text("Suggestions compare edges and handle small translations between similar views. Different viewpoints, perspective, occlusion or repeated patterns may require manual adjustment.",style=MaterialTheme.typography.bodySmall)
        }
    }
}
@Composable
private fun AlignmentControl(label:String,value:Float,range:ClosedFloatingPointRange<Float>,onChange:(Float)->Unit){
    Text(label,style=MaterialTheme.typography.bodySmall)
    Slider(value,onChange,valueRange=range,modifier=Modifier.semantics{contentDescription=label})
}
