package com.dwellora.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LocalContentColor
import io.github.zainkhalid91.motionicons.FreezeMotionIcons
import io.github.zainkhalid91.motionicons.MotionIconStyle
import io.github.zainkhalid91.motionicons.ProvideMotionIconStyle

enum class Glyph { HOME, PLAN, EXPLORE, BUILD, SETTINGS, ADD, BACK, ARROW, CHECK, CLOSE, EDIT, DELETE, RESET, CUBE, SUN, MINUS }

@Composable
fun DwelloraMotionIcon(content: @Composable () -> Unit) {
    val style = MotionIconStyle(color = LocalContentColor.current, strokeWidth = 1.7.dp)
    ProvideMotionIconStyle(style) {
        if (LocalMotion.current.reduced) {
            FreezeMotionIcons(content)
        } else {
            content()
        }
    }
}

@Composable
fun DwelloraIcon(glyph: Glyph, modifier: Modifier = Modifier, description: String? = null, tint: Color = LocalContentColor.current) {
    Canvas(modifier.size(24.dp).then(if (description == null) Modifier else Modifier.semantics { contentDescription = description })) {
        scale(size.width / 24f, size.height / 24f, Offset.Zero) {
            fun line(x: Float, y: Float, x2: Float, y2: Float) = drawLine(tint, Offset(x, y), Offset(x2, y2), 1.7f, StrokeCap.Round)
            fun path(vararg points: Pair<Float, Float>) {
                val p = Path().apply { moveTo(points[0].first, points[0].second); points.drop(1).forEach { lineTo(it.first, it.second) } }
                drawPath(p, tint, style = Stroke(1.7f, cap = StrokeCap.Round))
            }
            when (glyph) {
                Glyph.HOME -> { path(3f to 11f, 12f to 3f, 21f to 11f); path(5f to 10f, 5f to 21f, 19f to 21f, 19f to 10f); path(10f to 21f, 10f to 14f, 14f to 14f, 14f to 21f) }
                Glyph.PLAN -> { path(3f to 3f, 21f to 3f, 21f to 21f, 3f to 21f, 3f to 3f); line(13f,3f,13f,14f); line(3f,13f,8f,13f); line(13f,14f,21f,14f) }
                Glyph.EXPLORE -> { drawCircle(tint, 9f, Offset(12f,12f), style=Stroke(1.7f)); path(15f to 8f, 13f to 14f, 8f to 16f, 10f to 10f, 15f to 8f) }
                Glyph.BUILD -> { path(3f to 20f, 9f to 14f, 14f to 19f, 20f to 13f); path(5f to 4f, 8f to 2f, 22f to 16f, 19f to 19f, 5f to 4f) }
                Glyph.SETTINGS -> { drawCircle(tint, 7f, Offset(12f,12f), style=Stroke(1.7f)); drawCircle(tint, 2.5f, Offset(12f,12f), style=Stroke(1.7f)); line(12f,2f,12f,5f); line(12f,19f,12f,22f); line(2f,12f,5f,12f); line(19f,12f,22f,12f) }
                Glyph.ADD -> { line(5f,12f,19f,12f); line(12f,5f,12f,19f) }
                Glyph.MINUS -> line(5f,12f,19f,12f)
                Glyph.BACK -> { path(13f to 5f, 6f to 12f, 13f to 19f); line(6f,12f,21f,12f) }
                Glyph.ARROW -> { path(14f to 5f, 21f to 12f, 14f to 19f); line(3f,12f,21f,12f) }
                Glyph.CHECK -> path(4f to 12f, 9f to 17f, 20f to 6f)
                Glyph.CLOSE -> { line(6f,6f,18f,18f); line(18f,6f,6f,18f) }
                Glyph.EDIT -> { path(4f to 16f, 16f to 4f, 20f to 8f, 8f to 20f, 3f to 21f, 4f to 16f); line(13f,7f,17f,11f) }
                Glyph.DELETE -> { path(5f to 7f, 7f to 21f, 17f to 21f, 19f to 7f); line(3f,7f,21f,7f); path(8f to 7f, 8f to 3f, 16f to 3f, 16f to 7f) }
                Glyph.RESET -> { path(3f to 10f, 3f to 4f, 9f to 4f); drawArc(tint, 210f, 290f, false, Offset(4f,4f), androidx.compose.ui.geometry.Size(16f,16f), style=Stroke(1.7f)) }
                Glyph.CUBE -> { path(12f to 2f, 22f to 7f, 22f to 17f, 12f to 22f, 2f to 17f, 2f to 7f, 12f to 2f); path(2f to 7f, 12f to 12f, 22f to 7f); line(12f,12f,12f,22f) }
                Glyph.SUN -> { drawCircle(tint, 4f, Offset(12f,12f), style=Stroke(1.7f)); line(12f,2f,12f,5f); line(12f,19f,12f,22f); line(2f,12f,5f,12f); line(19f,12f,22f,12f) }
            }
        }
    }
}
