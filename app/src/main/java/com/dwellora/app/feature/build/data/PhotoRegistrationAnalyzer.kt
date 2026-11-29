package com.dwellora.app.feature.build.data

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import com.dwellora.app.core.media.UserAssets
import com.dwellora.app.feature.build.domain.PhotoRegistration
import com.dwellora.app.feature.build.domain.SitePhoto
import com.dwellora.app.feature.build.domain.PhotoAlignmentAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.max

class PhotoRegistrationAnalyzer @Inject constructor(private val assets:UserAssets):PhotoAlignmentAnalyzer {
    override suspend fun suggest(dream:SitePhoto,reality:SitePhoto)=withContext(Dispatchers.Default){
        PhotoRegistration.suggest(dream.id,sample(dream.fileName),sample(reality.fileName))
    }
    private fun sample(name:String):FloatArray {
        val file=assets.file(name)
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeFile(file.path,bounds)
        require(bounds.outWidth in 1..2048 && bounds.outHeight in 1..2048){"This photograph cannot be analysed."}
        var sample=1;while(max(bounds.outWidth,bounds.outHeight)/sample>256)sample*=2
        val source=BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply{inSampleSize=sample})?:error("This photograph is unavailable.")
        val frame=createBitmap(PhotoRegistration.WIDTH,PhotoRegistration.HEIGHT)
        try {
            val scale=max(frame.width.toFloat()/source.width,frame.height.toFloat()/source.height)
            val left=(frame.width-source.width*scale)/2;val top=(frame.height-source.height*scale)/2
            Canvas(frame).drawBitmap(source,null,RectF(left,top,left+source.width*scale,top+source.height*scale),Paint(Paint.FILTER_BITMAP_FLAG))
            val pixels=IntArray(frame.width*frame.height);frame.getPixels(pixels,0,frame.width,0,0,frame.width,frame.height)
            return FloatArray(pixels.size){i->val p=pixels[i];.2126f*((p shr 16)and 255)+.7152f*((p shr 8)and 255)+.0722f*(p and 255)}
        } finally {source.recycle();frame.recycle()}
    }
}
