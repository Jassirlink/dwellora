package com.dwellora.app.feature.design.domain

import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.*

/** NOAA fractional-year approximation. No refraction, weather, terrain or energy assessment. */
@Serializable data class SolarStudy(val latitude:Double,val longitude:Double,val epochDay:Long,
    val utcOffsetMinutes:Int,val planUpAzimuthDegrees:Float=0f) {
    fun requireValid(){
        require(latitude.isFinite() && latitude in -90.0..90.0 && longitude.isFinite() && longitude in -180.0..180.0){"Enter a valid latitude and longitude."}
        require(epochDay in 0..47_846 && utcOffsetMinutes in -720..840 && planUpAzimuthDegrees.isFinite() && planUpAzimuthDegrees in 0f..360f){"Use a date from 1970–2100, a UTC offset of -12 to +14 hours, and a plan bearing from 0° to 360°."}
    }
    fun position(localMinutes:Float):SolarPosition {
        requireValid();require(localMinutes.isFinite() && localMinutes in 0f..1440f)
        val date=LocalDate.ofEpochDay(epochDay)
        val gamma=2*PI/date.lengthOfYear()*(date.dayOfYear-1+(localMinutes/60-12)/24)
        val equation=229.18*(.000075+.001868*cos(gamma)-.032077*sin(gamma)-.014615*cos(2*gamma)-.040849*sin(2*gamma))
        val declination=.006918-.399912*cos(gamma)+.070257*sin(gamma)-.006758*cos(2*gamma)+.000907*sin(2*gamma)-.002697*cos(3*gamma)+.00148*sin(3*gamma)
        val solar=((localMinutes+equation+4*longitude-utcOffsetMinutes)%1440+1440)%1440
        val hour=(solar/4-180)*PI/180;val lat=latitude*PI/180
        val elevation=asin((sin(lat)*sin(declination)+cos(lat)*cos(declination)*cos(hour)).coerceIn(-1.0,1.0))
        val azimuth=((atan2(sin(hour),cos(hour)*sin(lat)-tan(declination)*cos(lat))*180/PI+180)%360+360)%360
        return SolarPosition((elevation*180/PI).toFloat(),azimuth.toFloat(),planUpAzimuthDegrees)
    }
}
data class SolarPosition(val elevation:Float,val azimuth:Float,val planBearing:Float=0f) {
    val night get()=(-elevation/6f).coerceIn(0f,1f)
    val intensity get()=100_000f*sin(elevation*PI.toFloat()/180).coerceAtLeast(0f)
    fun ray():List<Float>{val a=(azimuth-planBearing)*PI.toFloat()/180;val e=elevation*PI.toFloat()/180
        return listOf(-sin(a)*cos(e),-sin(e),cos(a)*cos(e))}
}
