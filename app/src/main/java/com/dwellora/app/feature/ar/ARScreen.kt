package com.dwellora.app.feature.ar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dwellora.app.core.designsystem.*
import com.dwellora.app.core.media.AssetImage
import com.dwellora.app.feature.build.domain.ARReferenceImage
import com.dwellora.app.feature.design.domain.*
import com.dwellora.app.feature.design.presentation.DimensionField
import com.dwellora.app.feature.planner.presentation.*
import com.google.ar.core.*
import io.github.sceneview.*
import io.github.sceneview.ar.ARCoreAvailability
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.rememberARCameraStream
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ARScreen(viewModel:ARViewModel,onBack:()->Unit,onStudio:()->Unit){
    val state by viewModel.state.collectAsStateWithLifecycle()
    var started by rememberSaveable{mutableStateOf(false)}
    var useReference by rememberSaveable{mutableStateOf(false)}
    var realWidth by rememberSaveable{mutableStateOf("0.3")}
    val reference=state.workspace?.arReference
    val uri=LocalUriHandler.current
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){source->
        val width=realWidth.toFloatOrNull()
        if(source!=null && width!=null)viewModel.importReference(source,width)
    }
    LaunchedEffect(reference?.fileName){if(!started && reference!=null){useReference=true;realWidth=reference.widthMetres.toString()}}
    Scaffold(topBar={TopAppBar(title={Text("Your home, in your space")},navigationIcon={
        IconButton(onClick=onBack){DwelloraIcon(Glyph.BACK,description="Go back")}
    },actions={TextButton(onClick=onStudio){Text("3D studio")}})}){padding->
        val plan=state.workspace?.plan
        when{
            state.loading->Box(Modifier.padding(padding)){LoadingPanel()}
            plan==null->Box(Modifier.padding(padding)){StatePanel("Design unavailable",state.error?:"Please retry.","Retry",viewModel::retry)}
            !started->Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
                Eyebrow("A REAL-TIME ARCHITECTURAL MODEL")
                Text("Bring the plan off the page.",style=MaterialTheme.typography.displaySmall)
                ArchitecturalArt(Modifier.fillMaxWidth().height(150.dp))
                Text("Place your saved design on a horizontal surface, or recognise a printed reference image. Explore a miniature or use the real metre scale. Depth occlusion is enabled only on supporting devices.")
                Text("AR uses the camera and Google's ARCore functionality through Google Play Services for AR. Its use is subject to the current Google Terms of Service and Google Privacy Policy. Camera images are processed for tracking; Dwellora does not record or save them. AR requires a supported device and may need a Google service install or update.")
                TextButton(onClick={uri.openUri("https://policies.google.com/privacy")}){Text("Google privacy information")}
                TextButton(onClick={uri.openUri("https://policies.google.com/terms")}){Text("Google Terms of Service")}
                state.error?.let{InfoCard("Please review",it);TextButton(onClick=viewModel::dismiss){Text("Dismiss")}}
                state.notice?.let{Text(it,style=MaterialTheme.typography.bodySmall)}
                HorizontalDivider()
                Text("Find your placement again",style=MaterialTheme.typography.titleLarge)
                Text("Choose a detailed, textured image and measure its printed width. In a later session, the same image at that size re-establishes the model’s origin. Scale and rotation can be saved. This uses local image recognition; cloud anchors and location are disabled.",style=MaterialTheme.typography.bodySmall)
                DimensionField("Printed image width · metres",realWidth,{realWidth=it})
                OutlinedButton(onClick={picker.launch(arrayOf("image/*"))},enabled=!state.busy && realWidth.toFloatOrNull()?.let{it in .05f..3f}==true,modifier=Modifier.fillMaxWidth()){
                    Text(if(state.busy)"Saving reference…"else if(reference==null)"Choose reference image"else"Replace reference image")
                }
                reference?.let{image->
                    AssetImage(image.fileName,"Local AR reference image",Modifier.fillMaxWidth().height(120.dp))
                    Row(verticalAlignment=Alignment.CenterVertically){Switch(useReference,{useReference=it});Spacer(Modifier.width(12.dp));Text("Recognise this reference image",Modifier.weight(1f))}
                    Text("Measured width: ${image.widthMetres} m · saved scale ${(image.modelScale*100).roundToInt()}%",style=MaterialTheme.typography.bodySmall)
                    TextButton(onClick={useReference=false;viewModel.removeReference()},enabled=!state.busy){Text("Remove saved reference")}
                }
                Text(if(useReference && reference!=null)"Point the camera at the reference image to place the model."else"Move slowly to find a horizontal surface, then tap to place the model.",style=MaterialTheme.typography.bodySmall)
                PrimaryButton("Start AR and enable camera",{started=true},Modifier.fillMaxWidth(),enabled=!state.busy)
                OutlinedButton(onClick=onStudio,modifier=Modifier.fillMaxWidth()){Text("Explore without the camera")}
            }
            else->ARReferenceViewport(plan,if(useReference)reference else null,Modifier.fillMaxSize().padding(padding),onStudio,{started=false},viewModel::saveAlignment)
        }
    }
}

private data class ReferencePixels(val loading:Boolean=true,val bitmap:Bitmap?=null,val error:String?=null)
@Composable
private fun ARReferenceViewport(plan:PlanDocument,reference:ARReferenceImage?,modifier:Modifier,onStudio:()->Unit,onSetup:()->Unit,onSave:(Float,Float)->Unit){
    val context=LocalContext.current
    val pixels by produceState(ReferencePixels(loading=reference!=null),reference?.fileName){
        value=if(reference==null)ReferencePixels(false)else try{
            val bitmap=withContext(Dispatchers.IO){
                require(PlanRules.safeAssetName(reference.fileName))
                BitmapFactory.decodeFile(File(File(context.filesDir,"workspace_assets"),reference.fileName).path)
                    ?:error("The saved reference image is missing. Choose it again in AR setup.")
            }
            ReferencePixels(false,bitmap)
        }catch(cancelled:CancellationException){throw cancelled}catch(error:Exception){ReferencePixels(false,error=error.message?:"The reference image could not be read.")}
    }
    when{
        pixels.loading->Box(modifier){LoadingPanel("Preparing your local reference…")}
        pixels.error!=null->Box(modifier){StatePanel("Reference unavailable",pixels.error!!,"AR setup",onSetup)}
        else->key(reference?.fileName,reference?.widthMetres){ARViewport(plan,reference,pixels.bitmap,modifier,onStudio,onSetup,onSave)}
    }
}

/** Native nodes/engines/anchors are composition-owned. Camera frames are cleared on pause. */
@Composable
private fun ARViewport(plan:PlanDocument,reference:ARReferenceImage?,referenceBitmap:Bitmap?,modifier:Modifier,
    onStudio:()->Unit,onSetup:()->Unit,onSave:(Float,Float)->Unit){
    var generation by remember{mutableIntStateOf(0)}
    var anchor by remember(generation){mutableStateOf<Anchor?>(null)}
    var trackedImage by remember(generation){mutableStateOf<AugmentedImage?>(null)}
    var scale by rememberSaveable{mutableFloatStateOf(reference?.modelScale?:.05f)}
    var rotation by rememberSaveable{mutableFloatStateOf(reference?.rotationDegrees?:0f)}
    var availability by remember(generation){mutableStateOf<ARCoreAvailability?>(null)}
    var permissionDenied by remember(generation){mutableStateOf(false)}
    var tracking by remember(generation){mutableStateOf(false)}
    var depth by remember(generation){mutableStateOf<Boolean?>(null)}
    var imageTracking by remember(generation){mutableStateOf(false)}
    var failure by remember(generation){mutableStateOf<String?>(null)}
    var selected by remember{mutableStateOf<String?>(null)}
    var cutaway by rememberSaveable{mutableStateOf(true)}
    var roof by rememberSaveable{mutableStateOf(true)}
    var controls by remember{mutableStateOf(false)}
    val latest=remember(generation){AtomicReference<Frame?>(null)}
    val haptic=rememberHaptic()
    DisposableEffect(latest){onDispose{latest.set(null)}}
    Box(modifier){
        key(generation){
            val engine=rememberEngine()
            val materialsLoader=rememberMaterialLoader(engine)
            val materials=rememberPlanMaterials(materialsLoader)
            val stream=rememberARCameraStream(materialsLoader)
            SideEffect{stream.isDepthOcclusionEnabled=depth==true}
            ARSceneView(modifier=Modifier.fillMaxSize(),engine=engine,materialLoader=materialsLoader,cameraStream=stream,
                planeFindingMode=if(reference==null)Config.PlaneFindingMode.HORIZONTAL else Config.PlaneFindingMode.DISABLED,
                planeRenderer=reference==null && anchor==null,
                sessionConfiguration={session,config->
                    config.cloudAnchorMode=Config.CloudAnchorMode.DISABLED
                    config.geospatialMode=Config.GeospatialMode.DISABLED
                    config.lightEstimationMode=Config.LightEstimationMode.ENVIRONMENTAL_HDR
                    val supported=session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
                    config.depthMode=if(supported)Config.DepthMode.AUTOMATIC else Config.DepthMode.DISABLED
                    depth=supported
                    if(reference!=null && referenceBitmap!=null){
                        config.augmentedImageDatabase=AugmentedImageDatabase(session).apply{addImage("dwellora-reference",referenceBitmap,reference.widthMetres)}
                    }
                },
                onARCoreAvailability={availability=it},
                onCameraPermissionStateChanged={permissionDenied=it!=null},
                onSessionPaused={latest.set(null);tracking=false},
                onSessionResumed={session->depth=session.config.depthMode!=Config.DepthMode.DISABLED},
                onSessionUpdated={_,frame->
                    latest.set(frame)
                    val next=frame.camera.trackingState==TrackingState.TRACKING
                    if(tracking!=next)tracking=next
                    if(reference!=null){
                        frame.getUpdatedTrackables(AugmentedImage::class.java).forEach{image->
                            val active=image.trackingState==TrackingState.TRACKING && image.trackingMethod==AugmentedImage.TrackingMethod.FULL_TRACKING
                            if(imageTracking!=active)imageTracking=active
                            if(active && trackedImage?.index!=image.index){trackedImage=image;failure=null;haptic()}
                            if(image.trackingState==TrackingState.STOPPED && trackedImage?.index==image.index)trackedImage=null
                        }
                    }
                },
                onSessionFailure={failure="AR could not start. Check camera access and ARCore. For image placement, choose a detailed reference with a measured printed width."},
                onGestureListener=rememberOnGestureListener(onSingleTapConfirmed={event,node->
                    val room=node?.name?.takeIf{it.startsWith("room:")}?.removePrefix("room:")
                    if(room!=null){selected=room;haptic()}
                    else if(reference==null && anchor==null){
                        try{
                            val frame=latest.get()
                            if(frame?.camera?.trackingState==TrackingState.TRACKING){
                                val hit=frame.hitTest(event.x,event.y).firstOrNull{hit->
                                    val plane=hit.trackable as? Plane
                                    plane?.trackingState==TrackingState.TRACKING && plane.type==Plane.Type.HORIZONTAL_UPWARD_FACING && plane.isPoseInPolygon(hit.hitPose)
                                }
                                if(hit!=null){anchor=hit.createAnchor();haptic();failure=null}
                            }
                        }catch(_:Exception){failure="That surface could not be anchored. Move slowly and try again."}
                    }
                })
            ){
                val settings=SceneSettings(allFloors=true,cutaway=cutaway,roofRemoval=if(roof)1f else 0f)
                anchor?.let{placed->AnchorNode(anchor=placed){
                    Node(scale=Scale(scale,scale,scale),rotation=Rotation(y=rotation)){DesignGeometry(plan,0,selected,settings,materials)}
                }}
                trackedImage?.let{image->AugmentedImageNode(augmentedImage=image,applyImageScale=false){
                    Node(scale=Scale(scale,scale,scale),rotation=Rotation(y=rotation)){DesignGeometry(plan,0,selected,settings,materials)}
                }}
            }
        }
        if(availability==null && !permissionDenied){
            Surface(Modifier.align(Alignment.TopCenter).padding(16.dp),shape=RoundedCornerShape(20.dp)){
                Text(when{
                    !tracking->"Move slowly in a well-lit space to improve tracking."
                    reference!=null && trackedImage==null->"Point at your printed reference image at its measured size."
                    reference!=null && !imageTracking->"Last known reference pose · point at the image to realign."
                    reference==null && anchor==null->"Tap a detected horizontal surface to place your home."
                    else->plan.rooms.firstOrNull{it.id==selected}?.let{"${it.name} · ${it.area.toDouble().areaText()} m²"}?:"Model placed · tap a room to select"
                },Modifier.padding(14.dp),style=MaterialTheme.typography.bodyMedium)
            }
            Surface(Modifier.align(Alignment.BottomCenter).padding(16.dp),shape=RoundedCornerShape(22.dp)){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    failure?.let{Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)}
                    Text("Scale ${(scale*100).roundToInt()}% · depth ${when(depth){true->"enabled";false->"unsupported";null->"checking"}}",style=MaterialTheme.typography.bodySmall)
                    Row{TextButton(onClick={controls=true}){Text("Model controls")}
                        if(reference==null)TextButton(onClick={anchor=null;selected=null}){Text("Reposition")}
                        TextButton(onClick=onSetup){Text("Setup")}}
                }
            }
        }
        if(availability!=null || permissionDenied)TextButton(onClick=onStudio,modifier=Modifier.align(Alignment.BottomCenter).navigationBarsPadding()){
            Text("Return to the 3D studio")
        }
    }
    if(controls)DwelloraSheet({controls=false}){
        Column(Modifier.heightIn(max=440.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Your model, to scale",style=MaterialTheme.typography.headlineMedium)
            Row{TextButton(onClick={scale=.05f}){Text("Miniature")};TextButton(onClick={scale=.1f}){Text("1:10")};TextButton(onClick={scale=1f}){Text("Full size · 1:1")}}
            Text("Model scale · ${(scale*100).roundToInt()}%");Slider(scale,{scale=it},valueRange=.02f..1f)
            Text("Real plot extent: ${(plan.plotWidth*scale).toDouble().areaText()} × ${(plan.plotDepth*scale).toDouble().areaText()} m. Full scale uses metres; tracking can drift over large spaces.",style=MaterialTheme.typography.bodySmall)
            Text("Rotate · ${rotation.roundToInt()}°");Slider(rotation,{rotation=it},valueRange=0f..360f)
            Row(verticalAlignment=Alignment.CenterVertically){Switch(cutaway,{cutaway=it});Text("Low wall cutaway")}
            Row(verticalAlignment=Alignment.CenterVertically){Switch(roof,{roof=it});Text("Remove roofs")}
            if(reference!=null)PrimaryButton("Save scale & rotation to reference",{onSave(scale,rotation);controls=false},Modifier.fillMaxWidth())
            TextButton(onClick={generation++;controls=false}){Text("Restart tracking")}
        }
    }
}
