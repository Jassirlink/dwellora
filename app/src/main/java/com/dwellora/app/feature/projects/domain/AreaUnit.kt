package com.dwellora.app.feature.projects.domain

/** Geometry remains SI. Only explicit input/display conversions use this unit. */
enum class AreaUnit(val symbol:String,val squareMetresPerUnit:Double) {
    SQUARE_METRES("m²",1.0),SQUARE_FEET("ft²",.09290304);
    fun toSquareMetres(value:Double)=value*squareMetresPerUnit
    fun fromSquareMetres(value:Double)=value/squareMetresPerUnit
}
