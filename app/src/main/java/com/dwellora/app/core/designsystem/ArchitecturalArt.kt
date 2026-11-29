package com.dwellora.app.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale

/** Original vector architectural illustration, used only in branding and onboarding. */
@Composable
fun ArchitecturalArt(modifier: Modifier = Modifier, progress: Float = 1f, color: Color = DwelloraColors.Sage) {
    Canvas(modifier) {
        scale(size.width / 300f, size.height / 240f, Offset.Zero) {
            fun line(a: Offset, b: Offset, alpha: Float = 1f, stroke: Float = 1.4f) {
                drawLine(color.copy(alpha = alpha), a, a + (b - a) * progress.coerceIn(0f,1f), stroke, StrokeCap.Round)
            }
            fun iso(x: Float, z: Float, y: Float = 0f) = Offset(150f + (x - z) * 15f, 144f + (x + z) * 7.5f - y * 18f)
            for (i in -8..8) {
                line(iso(i.toFloat(),-8f), iso(i.toFloat(),8f), 0.13f, 0.7f)
                line(iso(-8f,i.toFloat()), iso(8f,i.toFloat()), 0.13f, 0.7f)
            }
            val base = listOf(iso(-4f,-3f), iso(4f,-3f), iso(4f,3f), iso(-4f,3f), iso(-4f,-3f))
            val roof = base.map { it - Offset(0f,72f) }
            drawPath(Path().apply { moveTo(base[0].x,base[0].y); base.drop(1).forEach { lineTo(it.x,it.y) } },
                color.copy(alpha=0.08f))
            base.zipWithNext().forEach { (a,b) -> line(a,b,0.7f) }
            roof.zipWithNext().forEach { (a,b) -> line(a,b,0.9f) }
            base.take(4).forEach { line(it,it-Offset(0f,72f),0.6f) }
            line(iso(0f,-3f),iso(0f,3f),0.8f)
            line(iso(0f,0f),iso(4f,0f),0.8f)
            line(iso(-4f,1f),iso(0f,1f),0.8f)
            line(iso(-4f,-3f,4f),iso(0f,-3f,6f),1f,2f)
            line(iso(0f,-3f,6f),iso(4f,-3f,4f),1f,2f)
            line(iso(0f,-3f,6f),iso(0f,3f,6f),0.7f)
            line(iso(-5f,4f),iso(5f,4f),0.5f,0.7f)
            line(iso(-5f,3.6f),iso(-5f,4.4f),0.5f,0.7f)
            line(iso(5f,3.6f),iso(5f,4.4f),0.5f,0.7f)
        }
    }
}
