package com.dwellora.app.feature.build.domain

import com.dwellora.app.feature.design.domain.ProjectJson
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class PhotoRegistrationTest {
    private val w=PhotoRegistration.WIDTH
    private val h=PhotoRegistration.HEIGHT
    private fun texture(seed:Int):FloatArray {val random=Random(seed);return FloatArray(w*h){random.nextInt(256).toFloat()}}
    @Test fun findsKnownTranslationAndCorrectSign(){
        val reference=texture(42)
        val reality=FloatArray(w*h){i->val x=i%w-5;val y=i/w+3;if(x in 0 until w && y in 0 until h)reference[y*w+x]else 0f}
        val result=PhotoRegistration.suggest("dream",reference,reality)!!
        assertEquals(-5f/w,result.alignment.dx,.0001f);assertEquals(3f/h,result.alignment.dy,.0001f)
        assertTrue(result.correlation>.99f)
    }
    @Test fun identicalViewsProduceIdentityAlignment(){val pixels=texture(7);val result=PhotoRegistration.suggest("dream",pixels,pixels)!!;assertEquals(0f,result.alignment.dx,0f);assertEquals(0f,result.alignment.dy,0f)}
    @Test fun blankOrUnrelatedViewsProduceNoSuggestion(){assertNull(PhotoRegistration.suggest("dream",FloatArray(w*h){100f},FloatArray(w*h){50f}));assertNull(PhotoRegistration.suggest("dream",texture(1),texture(2)))}
    @Test fun transformationIsBoundedAndSerializable(){val a=PhotoAlignment("dream",-.1f,.2f,1.2f,7f);a.requireValid();assertEquals(a,ProjectJson.decode<PhotoAlignment>(ProjectJson.encode(a)));for(b in listOf(a.copy(dx=Float.NaN),a.copy(scale=10f),a.copy(rotation=90f))){try{b.requireValid();fail()}catch(_:IllegalArgumentException){}}}
    @Test fun alignmentCannotReferenceAnotherRoomOrRealityImage(){
        val dream=SitePhoto("dream","room",PhotoKind.DREAM,"dream.jpg","",0)
        val reality=dream.copy(id="reality",kind=PhotoKind.REALITY,alignment=PhotoAlignment("dream"))
        ConstructionRules.requireValidPhotos(listOf(dream,reality))
        try{ConstructionRules.requireValidPhotos(listOf(dream.copy(roomId="elsewhere"),reality));fail()}catch(_:IllegalArgumentException){}
    }
}
