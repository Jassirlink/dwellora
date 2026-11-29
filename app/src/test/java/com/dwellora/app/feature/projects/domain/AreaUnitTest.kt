package com.dwellora.app.feature.projects.domain

import org.junit.Assert.*
import org.junit.Test

class AreaUnitTest {
    @Test fun oneSquareFootIsExactlyTheInternationalFootSquared(){
        assertEquals(.09290304,AreaUnit.SQUARE_FEET.toSquareMetres(1.0),0.0)
    }
    @Test fun conversionsDoNotChangeStoredGeometry(){
        val metres=120.0
        assertEquals(1291.6692500051667,AreaUnit.SQUARE_FEET.fromSquareMetres(metres),.000001)
        assertEquals(metres,AreaUnit.SQUARE_FEET.toSquareMetres(AreaUnit.SQUARE_FEET.fromSquareMetres(metres)),.00000001)
        assertEquals(metres,AreaUnit.SQUARE_METRES.toSquareMetres(metres),0.0)
    }
}
