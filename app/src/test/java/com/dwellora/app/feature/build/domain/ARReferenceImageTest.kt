package com.dwellora.app.feature.build.domain

import com.dwellora.app.feature.design.domain.ProjectJson
import org.junit.Assert.*
import org.junit.Test

class ARReferenceImageTest {
    @Test fun keepsOnlyLocalImageRegistrationAndModelAlignment(){
        val reference=ARReferenceImage("reference.jpg",.3f,1f,90f)
        reference.requireValid()
        val json=ProjectJson.encode(reference)
        assertEquals(reference,ProjectJson.decode<ARReferenceImage>(json))
        assertFalse(json.contains("anchor"));assertFalse(json.contains("latitude"))
    }
    @Test fun invalidScalesPhysicalSizesAndPathsAreRejected(){
        val reference=ARReferenceImage("reference.jpg",.3f)
        listOf(reference.copy(fileName="../outside.jpg"),reference.copy(widthMetres=Float.NaN),reference.copy(widthMetres=0f),reference.copy(modelScale=2f),reference.copy(rotationDegrees=Float.POSITIVE_INFINITY)).forEach{
            try{it.requireValid();fail()}catch(_:IllegalArgumentException){}
        }
    }
}
