package com.dwellora.app.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.dwellora.app.feature.projects.domain.AreaUnit

val LocalAreaUnit=staticCompositionLocalOf{AreaUnit.SQUARE_METRES}
@Composable fun areaLabel(squareMetres:Double):String {
    val unit=LocalAreaUnit.current
    return "${unit.fromSquareMetres(squareMetres).areaText()} ${unit.symbol}"
}
