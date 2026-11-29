package com.dwellora.app.feature.design.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.feature.design.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*
import javax.inject.Inject

class BlueprintAnalyzer @Inject constructor(private val assets:UserAssets) {
    suspend fun analyze(image:BlueprintReference,threshold:Int,bridgeMetres:Float):BlueprintDetection=withContext(Dispatchers.Default) {
        val source=withContext(Dispatchers.IO){BitmapFactory.decodeFile(assets.file(image.fileName).path)}?:error("This blueprint cannot be read.")
        val factor=min(1f,512f/max(source.width,source.height))
        val scaled=Bitmap.createScaledBitmap(source,(source.width*factor).roundToInt().coerceAtLeast(8),(source.height*factor).roundToInt().coerceAtLeast(8),true)
        try {
            val pixels=IntArray(scaled.width*scaled.height);scaled.getPixels(pixels,0,scaled.width,0,0,scaled.width,scaled.height)
            val light=IntArray(pixels.size){i->val c=pixels[i];val alpha=(c ushr 24)/255f
                val grey=((c ushr 16 and 255)*.2126f+(c ushr 8 and 255)*.7152f+(c and 255)*.0722f)
                (grey*alpha+255*(1-alpha)).roundToInt()}
            val metresPerSample=image.width/scaled.width
            val candidates=RasterRoomDetector.detect(scaled.width,scaled.height,light,threshold,
                (bridgeMetres/metresPerSample).roundToInt().coerceIn(0,24),
                ceil(.8f/metresPerSample).toInt().coerceAtLeast(2),ceil(1.5f/(metresPerSample*metresPerSample)).toInt().coerceAtLeast(4))
            BlueprintDetection(image,candidates.mapIndexed{i,value->DetectedRoom(value.room(java.util.UUID.randomUUID().toString(),"Detected space ${i+1}",image,scaled.width,scaled.height),value.boundaryFit)})
        } finally {if(scaled!==source)scaled.recycle();source.recycle()}
    }
}
