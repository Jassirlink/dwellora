package com.dwellora.app.feature.design.domain
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
class SolarStudyTest {
    private fun site(lat:Double,date:String)=SolarStudy(lat,0.0,LocalDate.parse(date).toEpochDay(),0)
    @Test fun equinoxNoonAtEquatorIsNearZenith(){assertTrue(site(0.0,"2026-03-20").position(720f).elevation>87f)}
    @Test fun polarDayAndNightAreDistinct(){assertTrue(site(90.0,"2026-06-21").position(720f).elevation>20f);assertTrue(site(90.0,"2026-12-21").position(720f).elevation< -20f)}
    @Test fun midnightSunlightIsZeroAtEquator(){val p=site(0.0,"2026-03-20").position(0f);assertEquals(0f,p.intensity,0f);assertEquals(1f,p.night,0f)}
    @Test fun planOrientationRotatesTheDirectionWithoutChangingElevation(){val s=site(30.0,"2026-06-21");val a=s.position(600f);val b=s.copy(planUpAzimuthDegrees=90f).position(600f);assertEquals(a.elevation,b.elevation,0f);assertEquals(-a.ray()[0],b.ray()[2],.0001f)}
    @Test fun invalidCoordinatesAndOffsetsCannotBeSaved(){try{site(Double.NaN,"2026-01-01").requireValid();fail()}catch(_:IllegalArgumentException){};try{site(10.0,"2026-01-01").copy(utcOffsetMinutes=1000).requireValid();fail()}catch(_:IllegalArgumentException){}}
}
