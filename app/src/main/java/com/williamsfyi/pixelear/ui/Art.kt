/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

/**
 * A simple, original drawing of a pair of stem earbuds and their case, in the theme's colours. [left], [right] and
 * [case] fade the parts that aren't in range.
 */
@Composable
fun BudsArt(modifier: Modifier, body: Color, accent: Color, outline: Color, left: Boolean = true, right: Boolean = true, case: Boolean = true) {
    Canvas(modifier) {
        val u = size.minDimension / 100f
        val cx = size.width / 2
        if (case) drawCase(Offset(cx, size.height - 30 * u), u, body, outline)
        drawBud(Offset(cx - 22 * u, 34 * u), u, -14f, body.copy(alpha = if (left) 1f else 0.35f), accent, outline, mirror = false)
        drawBud(Offset(cx + 22 * u, 34 * u), u, 14f, body.copy(alpha = if (right) 1f else 0.35f), accent, outline, mirror = true)
    }
}

private fun DrawScope.drawBud(at: Offset, u: Float, angle: Float, body: Color, accent: Color, outline: Color, mirror: Boolean) {
    rotate(angle, at) {
        val s = if (mirror) -1f else 1f
        // The stem: a long rounded bar with a clear window at the top.
        val stem = Size(11 * u, 40 * u)
        val stemTop = Offset(at.x - stem.width / 2, at.y)
        drawRoundRect(body, stemTop, stem, CornerRadius(5.5f * u))
        drawRoundRect(outline, stemTop, stem, CornerRadius(5.5f * u), style = Stroke(1.2f * u))
        drawRoundRect(accent.copy(alpha = 0.55f), Offset(stemTop.x + 2.5f * u, stemTop.y + 4 * u), Size(6 * u, 14 * u), CornerRadius(3 * u))
        // The head and the ear tip.
        val head = Offset(at.x + s * 2 * u, at.y - 4 * u)
        drawCircle(body, 12 * u, head)
        drawCircle(outline, 12 * u, head, style = Stroke(1.2f * u))
        val tip = Path().apply {
            moveTo(head.x + s * 6 * u, head.y - 9 * u)
            quadraticTo(head.x + s * 18 * u, head.y - 10 * u, head.x + s * 16 * u, head.y + 2 * u)
            quadraticTo(head.x + s * 12 * u, head.y + 5 * u, head.x + s * 8 * u, head.y + 2 * u)
            close()
        }
        drawPath(tip, accent)
        drawCircle(accent, 2.2f * u, Offset(at.x, at.y + 36 * u))
    }
}

private fun DrawScope.drawCase(at: Offset, u: Float, body: Color, outline: Color) {
    val w = 58 * u; val h = 26 * u
    val tl = Offset(at.x - w / 2, at.y - h / 2)
    drawRoundRect(body.copy(alpha = 0.6f), tl, Size(w, h), CornerRadius(10 * u))
    drawRoundRect(outline, tl, Size(w, h), CornerRadius(10 * u), style = Stroke(1.2f * u))
    drawLine(outline.copy(alpha = 0.5f), Offset(tl.x + 6 * u, at.y - 3 * u), Offset(tl.x + w - 6 * u, at.y - 3 * u), 1f * u)
}
