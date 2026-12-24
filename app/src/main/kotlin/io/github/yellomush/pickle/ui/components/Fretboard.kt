package io.github.yellomush.pickle.ui.components

import androidx.compose.ui.graphics.isSpecified
import androidx.compose.material3.LocalContentColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import io.github.yellomush.pickle.theory.ChordShape
import io.github.yellomush.pickle.theory.FretNote
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
import io.github.yellomush.pickle.ui.theme.forDegree

/**
 * Horizontal fretboard, high string on top (as in tab). Draws frets [fromFret]..[toFret]; fret 0
 * is drawn left of the nut. Dots are coloured by scale degree; [target] gets a pulsing ring.
 *
 * Geometry: cell width w = (W − w₀) / n, with w₀ the open-string column; string s at
 * y = top + (S − 1 − s) · Δy, so the lowest string is at the bottom.
 */
@Composable
fun Fretboard(
    stringCount: Int,
    notes: List<FretNote>,
    label: (FretNote) -> String,
    fromFret: Int,
    toFret: Int,
    modifier: Modifier = Modifier,
    target: FretNote? = null,
    description: String = "",
) {
    val colors = LocalTunerColors.current
    val line = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "pulse",
    )

    Canvas(modifier.semantics { contentDescription = description }) {
        val firstCol = maxOf(fromFret, 1)
        val cols = (toFret - firstCol + 1).coerceAtLeast(1)
        val numbersH = 18.sp.toPx()
        // Left column: string numbers (1 = thinnest, at the top).
        val labelW = 16.sp.toPx()
        val openW = if (fromFret == 0) size.width * 0.07f else 0f
        val cellW = (size.width - labelW - openW) / cols
        val top = 12.sp.toPx()
        val boardH = size.height - numbersH - top
        val dy = boardH / stringCount
        fun y(s: Int) = top + dy * (stringCount - 1 - s + 0.5f)
        fun x(f: Int) = labelW + if (f == 0) openW / 2 else openW + (f - firstCol + 0.5f) * cellW
        val boardTop = y(stringCount - 1) - dy * 0.2f
        val boardBottom = y(0) + dy * 0.2f

        // Inlays.
        for (f in firstCol..toFret) {
            val inlay = line.copy(alpha = 0.18f)
            when (f % 12) {
                3, 5, 7, 9 -> drawCircle(inlay, dy * 0.22f, Offset(x(f), (boardTop + boardBottom) / 2))
                0 -> {
                    drawCircle(inlay, dy * 0.22f, Offset(x(f), boardTop + (boardBottom - boardTop) * 0.3f))
                    drawCircle(inlay, dy * 0.22f, Offset(x(f), boardTop + (boardBottom - boardTop) * 0.7f))
                }
            }
        }
        // Frets; the nut is thick.
        for (k in 0..cols) {
            val fx = labelW + openW + k * cellW
            val nut = k == 0 && firstCol == 1
            drawLine(
                line.copy(alpha = if (nut) 0.9f else 0.35f),
                Offset(fx, boardTop), Offset(fx, boardBottom),
                strokeWidth = if (nut) 5f * density else 1.5f * density,
            )
        }
        // Strings: thicker toward the bass.
        for (s in 0 until stringCount) {
            drawLine(
                line.copy(alpha = 0.55f),
                Offset(labelW + if (fromFret == 0) 0f else openW, y(s)), Offset(size.width, y(s)),
                strokeWidth = (0.8f + (stringCount - s) * 0.25f) * density,
            )
        }
        for (s in 0 until stringCount) {
            drawCentered(measurer, "${stringCount - s}", Offset(labelW / 2, y(s)), line.copy(alpha = 0.8f), 10f)
        }
        // Fret numbers.
        for (f in firstCol..toFret) {
            if (cellW > 28.sp.toPx() || f % 12 in setOf(0, 3, 5, 7, 9) || f == firstCol) {
                drawCentered(measurer, f.toString(), Offset(x(f), size.height - numbersH / 2), line, 11f)
            }
        }
        // Dots.
        val radius = minOf(cellW, dy) * 0.4f
        for (note in notes) {
            if (note.fret !in fromFret..toFret || note.string !in 0 until stringCount) continue
            val center = Offset(x(note.fret), y(note.string))
            val color = colors.forDegree(note.degree?.semitones)
            drawCircle(color, radius, center)
            val text = label(note)
            if (text.isNotEmpty()) {
                val onColor = if (color.luminance() > 0.45f) Color(0xFF14102A) else Color.White
                drawCentered(measurer, text, center, onColor, if (text.length > 2) 9f else 11f, bold = true)
            }
        }
        target?.let { t ->
            if (t.fret in fromFret..toFret && t.string in 0 until stringCount) {
                val center = Offset(x(t.fret), y(t.string))
                drawCircle(colors.root, radius * pulse, center, style = Stroke(3f * density))
            }
        }
    }
}

/** Vertical chord box: strings left (low E) → right, nut on top, finger numbers in the dots. */
@Composable
fun ChordDiagram(shape: ChordShape, modifier: Modifier = Modifier, highlight: Boolean = false, description: String = "") {
    val colors = LocalTunerColors.current
    // Follows the surrounding content colour, so the chart reads on paper, on cream and on pastel blocks.
    val line = LocalContentColor.current.takeIf { it.isSpecified } ?: MaterialTheme.colorScheme.onSurface
    val dot = if (highlight) colors.root else line
    val onDot = if (!highlight && line.luminance() > 0.5f) colors.ink else Color.White
    val measurer = rememberTextMeasurer()
    Canvas(modifier.semantics { contentDescription = description }) {
        val strings = shape.frets.size
        val fretted = shape.frets.filterNotNull().filter { it > 0 }
        val base = if (fretted.isEmpty() || fretted.max() <= 4) 1 else (shape.barreFret ?: fretted.min())
        val rows = 4
        val markerH = size.height * 0.14f
        val left = size.width * 0.18f
        val right = size.width * 0.06f
        val gridW = size.width - left - right
        val gridH = size.height - markerH - 4f * density
        val dx = gridW / (strings - 1)
        val dy = gridH / rows
        fun sx(s: Int) = left + s * dx
        fun fy(row: Float) = markerH + row * dy

        for (r in 0..rows) {
            val nut = r == 0 && base == 1
            drawLine(line.copy(alpha = if (nut) 0.9f else 0.4f), Offset(left, fy(r.toFloat())), Offset(left + gridW, fy(r.toFloat())),
                strokeWidth = if (nut) 4f * density else 1.2f * density)
        }
        for (s in 0 until strings) {
            drawLine(line.copy(alpha = 0.5f), Offset(sx(s), fy(0f)), Offset(sx(s), fy(rows.toFloat())), strokeWidth = 1.2f * density)
        }
        if (base > 1) drawCentered(measurer, "${base}fr", Offset(left / 2, fy(0.5f)), line, 10f)

        val radius = minOf(dx, dy) * 0.36f
        // Barre: one bar across all strings held by finger 1 at the barre fret, labelled once.
        val barred = shape.barreFret?.let { bf ->
            shape.frets.indices.filter { shape.frets[it] == bf && shape.fingers[it] == 1 }.takeIf { it.size >= 2 }
        }.orEmpty()
        if (barred.isNotEmpty()) {
            val cy = fy(shape.barreFret!! - base + 0.5f)
            drawRoundRect(dot, Offset(sx(barred.first()) - radius, cy - radius), Size(sx(barred.last()) - sx(barred.first()) + 2 * radius, 2 * radius),
                CornerRadius(radius))
            drawCentered(measurer, "1", Offset(sx(barred.first()), cy), onDot, 10f, bold = true)
        }
        shape.frets.forEachIndexed { s, f ->
            val markerCenter = Offset(sx(s), markerH / 2)
            when {
                f == null -> drawCentered(measurer, "×", markerCenter, line.copy(alpha = 0.7f), 12f)
                f == 0 -> drawCircle(line.copy(alpha = 0.7f), radius * 0.55f, markerCenter, style = Stroke(1.5f * density))
                s in barred -> Unit
                else -> {
                    val center = Offset(sx(s), fy(f - base + 0.5f))
                    drawCircle(dot, radius, center)
                    val finger = shape.fingers.getOrElse(s) { 0 }
                    if (finger > 0) drawCentered(measurer, finger.toString(), center, onDot, 10f, bold = true)
                }
            }
        }
    }
}

private fun DrawScope.drawCentered(
    measurer: TextMeasurer,
    text: String,
    center: Offset,
    color: Color,
    sizeSp: Float,
    bold: Boolean = false,
) {
    val layout = measurer.measure(
        text,
        TextStyle(color = color, fontSize = sizeSp.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium),
    )
    drawText(layout, topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f))
}
