package com.dwellora.app.core.media

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.dwellora.app.feature.design.domain.PlanRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun rememberAssetBitmap(name:String?):ImageBitmap? {
    val context=LocalContext.current
    val image by produceState<ImageBitmap?>(null,name) {
        value=null
        if(name!=null && PlanRules.safeAssetName(name)) value=withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(File(File(context.filesDir,"workspace_assets"),name).path)?.asImageBitmap()
        }
    }
    return image
}
@Composable
fun AssetImage(name:String,description:String,modifier:Modifier=Modifier,scale:ContentScale=ContentScale.Fit) {
    val image=rememberAssetBitmap(name)
    if(image!=null)Image(image,description,modifier,contentScale=scale) else Text("Image unavailable",modifier)
}
