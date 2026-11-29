package com.dwellora.app.feature.build.domain

import kotlinx.serialization.Serializable
import kotlin.math.*

/** Transform of the reality image after both images have been centre-cropped to a 16:10 frame. */
@Serializable
data class PhotoAlignment(val referencePhotoId:String,val dx:Float=0f,val dy:Float=0f,val scale:Float=1f,val rotation:Float=0f) {
    fun requireValid(){
        require(referencePhotoId.isNotBlank() && referencePhotoId.length<=100 && listOf(dx,dy,scale,rotation).all{it.isFinite()} &&
            dx in -0.3f..0.3f && dy in -0.3f..0.3f && scale in .8f..1.5f && rotation in -15f..15f){"Photo alignment is outside the supported range."}
    }
}
data class RegistrationSuggestion(val alignment:PhotoAlignment,val correlation:Float)
interface PhotoAlignmentAnalyzer {
    suspend fun suggest(dream:SitePhoto,reality:SitePhoto):RegistrationSuggestion?
}

/** Bounded edge correlation for similar views. Never applies a suggestion or claims perspective recovery. */
object PhotoRegistration {
    const val WIDTH=80
    const val HEIGHT=50
    fun suggest(referenceId:String,reference:FloatArray,reality:FloatArray):RegistrationSuggestion? {
        require(reference.size==WIDTH*HEIGHT && reality.size==reference.size)
        require(reference.all{it.isFinite() && it in 0f..255f} && reality.all{it.isFinite() && it in 0f..255f})
        fun edges(pixels:FloatArray)=FloatArray(pixels.size).also{result->
            for(y in 1 until HEIGHT-1)for(x in 1 until WIDTH-1){val i=y*WIDTH+x;result[i]=hypot(pixels[i+1]-pixels[i-1],pixels[i+WIDTH]-pixels[i-WIDTH])}
        }
        val a=edges(reference);val b=edges(reality)
        val count=48*30
        val mean=(10 until 40).sumOf{y->(16 until 64).sumOf{x->a[y*WIDTH+x].toDouble()}}/count
        val energy=(10 until 40).sumOf{y->(16 until 64).sumOf{x->(a[y*WIDTH+x]-mean).pow(2)}}
        if(energy/count<25)return null
        fun score(dx:Int,dy:Int):Float {
            var sum=0.0;var square=0.0;var cross=0.0
            for(y in 10 until 40)for(x in 16 until 64){val value=b[(y-dy)*WIDTH+x-dx].toDouble();sum+=value;square+=value*value;cross+=(a[y*WIDTH+x]-mean)*value}
            val variance=square-sum*sum/count
            return if(variance<=0)-1f else (cross/sqrt(energy*variance)).toFloat().coerceIn(-1f,1f)
        }
        val scores=mutableListOf<Triple<Int,Int,Float>>()
        for(dy in -9..9)for(dx in -14..14)scores+=Triple(dx,dy,score(dx,dy))
        val best=scores.maxBy{it.third}
        val alternative=scores.filter{abs(it.first-best.first)>2 || abs(it.second-best.second)>2}.maxOf{it.third}
        if(best.third<.65f || best.third-alternative<.035f)return null
        return RegistrationSuggestion(PhotoAlignment(referenceId,best.first.toFloat()/WIDTH,best.second.toFloat()/HEIGHT),best.third)
    }
}
