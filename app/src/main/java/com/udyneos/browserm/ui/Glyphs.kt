package com.udyneos.browserm.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class G { Back, Forward, Plus, Close, Tabs, Menu, Download, Shield, Reload, Stop, Star, StarFilled, Play, Share, Puzzle, Gear, Book, Mask, Check, Up, Down, Search, Lock, Tune, Reader }

/** Small line icons drawn on a 24-unit grid so every glyph shares one stroke weight. */
@Composable
fun Glyph(kind: G, tint: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val st = Stroke(width = 1.9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(a: Offset, b: Offset) = drawLine(tint, a, b, strokeWidth = st.width, cap = StrokeCap.Round)
        fun path(block: Path.() -> Unit, fill: Boolean = false) {
            val pa = Path().apply(block)
            if (fill) drawPath(pa, tint) else drawPath(pa, tint, style = st)
        }
        when (kind) {
            G.Back -> { line(p(15f, 5f), p(8f, 12f)); line(p(8f, 12f), p(15f, 19f)) }
            G.Forward -> { line(p(9f, 5f), p(16f, 12f)); line(p(16f, 12f), p(9f, 19f)) }
            G.Plus -> { line(p(12f, 5f), p(12f, 19f)); line(p(5f, 12f), p(19f, 12f)) }
            G.Close -> { line(p(6f, 6f), p(18f, 18f)); line(p(18f, 6f), p(6f, 18f)) }
            G.Tabs -> drawRoundRect(tint, p(4f, 6f), Size(16f * u, 13f * u), androidx.compose.ui.geometry.CornerRadius(3f * u), style = st)
            G.Menu -> { listOf(6f, 12f, 18f).forEach { drawCircle(tint, 1.7f * u, p(12f, it)) } }
            G.Download -> { line(p(12f, 4f), p(12f, 15f)); line(p(7f, 11f), p(12f, 16f)); line(p(17f, 11f), p(12f, 16f)); line(p(5f, 20f), p(19f, 20f)) }
            G.Shield -> path({
                moveTo(12f * u, 3f * u); lineTo(19f * u, 6f * u); lineTo(19f * u, 12f * u)
                cubicTo(19f * u, 16f * u, 16f * u, 19f * u, 12f * u, 21f * u)
                cubicTo(8f * u, 19f * u, 5f * u, 16f * u, 5f * u, 12f * u); lineTo(5f * u, 6f * u); close()
            })
            G.Reload -> {
                drawArc(tint, 40f, 290f, false, p(5f, 5f), Size(14f * u, 14f * u), style = st)
                line(p(17.5f, 3.5f), p(18.2f, 8f)); line(p(18.2f, 8f), p(13.8f, 8.6f))
            }
            G.Stop -> { line(p(6f, 6f), p(18f, 18f)); line(p(18f, 6f), p(6f, 18f)) }
            G.Star, G.StarFilled -> path({
                moveTo(12f * u, 3.5f * u); lineTo(14.6f * u, 9.2f * u); lineTo(20.8f * u, 9.8f * u); lineTo(16.1f * u, 14f * u)
                lineTo(17.5f * u, 20.2f * u); lineTo(12f * u, 17f * u); lineTo(6.5f * u, 20.2f * u); lineTo(7.9f * u, 14f * u)
                lineTo(3.2f * u, 9.8f * u); lineTo(9.4f * u, 9.2f * u); close()
            }, fill = kind == G.StarFilled)
            G.Play -> path({ moveTo(8f * u, 5f * u); lineTo(19f * u, 12f * u); lineTo(8f * u, 19f * u); close() })
            G.Share -> {
                drawCircle(tint, 2.4f * u, p(6f, 12f), style = st); drawCircle(tint, 2.4f * u, p(18f, 6f), style = st); drawCircle(tint, 2.4f * u, p(18f, 18f), style = st)
                line(p(8.2f, 11f), p(15.8f, 7f)); line(p(8.2f, 13f), p(15.8f, 17f))
            }
            G.Puzzle -> {
                drawRoundRect(tint, p(5f, 8f), Size(14f * u, 11f * u), androidx.compose.ui.geometry.CornerRadius(2f * u), style = st)
                drawCircle(tint, 2.2f * u, p(12f, 6f), style = st)
            }
            G.Gear -> {
                drawCircle(tint, 3f * u, p(12f, 12f), style = st)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    line(p(12f + 6.2f * Math.cos(a).toFloat(), 12f + 6.2f * Math.sin(a).toFloat()), p(12f + 8.6f * Math.cos(a).toFloat(), 12f + 8.6f * Math.sin(a).toFloat()))
                }
            }
            G.Book -> { line(p(6f, 4f), p(6f, 20f)); line(p(6f, 4f), p(18f, 4f)); line(p(18f, 4f), p(18f, 20f)); line(p(6f, 20f), p(18f, 20f)); line(p(9.5f, 9f), p(14.5f, 9f)) }
            G.Mask -> {
                drawArc(tint, 0f, 180f, false, p(4f, 4f), Size(16f * u, 16f * u), style = st)
                line(p(4f, 12f), p(20f, 12f)); drawCircle(tint, 1.3f * u, p(9f, 10f)); drawCircle(tint, 1.3f * u, p(15f, 10f))
            }
            G.Up -> { line(p(5f, 15f), p(12f, 8f)); line(p(12f, 8f), p(19f, 15f)) }
            G.Down -> { line(p(5f, 9f), p(12f, 16f)); line(p(12f, 16f), p(19f, 9f)) }
            G.Search -> { drawCircle(tint, 6f * u, p(10.5f, 10.5f), style = st); line(p(15f, 15f), p(20f, 20f)) }
            G.Lock -> {
                drawRoundRect(tint, p(6f, 10.5f), Size(12f * u, 9.5f * u), androidx.compose.ui.geometry.CornerRadius(2.2f * u), style = st)
                drawArc(tint, 180f, 180f, false, p(8.5f, 4.5f), Size(7f * u, 11f * u), style = st)
            }
            G.Tune -> {
                line(p(4f, 8f), p(20f, 8f)); line(p(4f, 16f), p(20f, 16f))
                drawCircle(tint, 2.4f * u, p(9f, 8f)); drawCircle(tint, 2.4f * u, p(15f, 16f))
            }
            G.Reader -> { line(p(5f, 6f), p(19f, 6f)); line(p(5f, 11f), p(19f, 11f)); line(p(5f, 16f), p(14f, 16f)) }
            G.Check -> { line(p(5f, 12.5f), p(10f, 17.5f)); line(p(10f, 17.5f), p(19f, 7f)) }
        }
    }
}
