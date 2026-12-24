package io.github.yellomush.pickle.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A pastel colour block with ink text; tappable when [onClick] is set. */
@Composable
fun PastelCard(
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ink = LocalTunerColors.current.ink
    val base = modifier.clip(RoundedCornerShape(28.dp)).background(color)
    val clickable = if (onClick != null) base.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick) else base
    CompositionLocalProvider(LocalContentColor provides ink) {
        Column(clickable.padding(padding), content = content)
    }
}

/** Secondary text on a pastel block: ink at reduced emphasis. */
@Composable
fun inkMuted(): Color = LocalTunerColors.current.ink.copy(alpha = 0.68f)

/** 44 dp circular icon button on a paper (or given) background. */
@Composable
fun RoundIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = LocalTunerColors.current.glass,
    tint: Color = LocalContentColor.current,
) {
    Box(
        modifier.size(44.dp).clip(CircleShape).background(container).clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), contentDescription = contentDescription, tint = tint, modifier = Modifier.size(22.dp)) }
}

/** Round back button for top bars. */
@Composable
fun BackButton(onBack: () -> Unit, description: String = "Back") {
    RoundIconButton(io.github.yellomush.pickle.R.drawable.ic_arrow_back, description, onBack, Modifier.padding(start = 8.dp))
}

/** Two-tone headline: a bold line, then a light one, e.g. "Ready" / "to play?". */
@Composable
fun DisplayTitle(bold: String, light: String?, modifier: Modifier = Modifier, center: Boolean = false) {
    Column(modifier.semantics(mergeDescendants = true) { heading() }) {
        val align = if (center) TextAlign.Center else TextAlign.Start
        val m = if (center) Modifier.fillMaxWidth() else Modifier
        Text(bold, style = MaterialTheme.typography.displaySmall, textAlign = align, modifier = m)
        if (light != null) {
            Text(light, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Light), textAlign = align, modifier = m)
        }
    }
}

/**
 * Scalloped "flower" outline: radius r(θ) = R · (1 − d + d·cos(nθ)), used for playful badges.
 * [points] = number of petals, [depth] = how deep the scallops cut in (0…0.3).
 */
class ScallopShape(private val points: Int = 10, private val depth: Float = 0.09f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = Offset(size.width / 2, size.height / 2)
        val r = min(size.width, size.height) / 2
        val path = Path()
        val steps = 180
        for (i in 0..steps) {
            val t = 2 * PI * i / steps
            val rr = r * (1 - depth + depth * cos(points * t)).toFloat()
            val p = Offset(c.x + rr * cos(t).toFloat(), c.y + rr * sin(t).toFloat())
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/** Flower-shaped badge with centred ink text, e.g. the stage number. */
@Composable
fun FlowerBadge(text: String, color: Color, modifier: Modifier = Modifier, size: Dp = 56.dp, points: Int = 10) {
    Box(
        modifier.size(size).clip(ScallopShape(points)).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = LocalTunerColors.current.ink,
            style = if (size >= 72.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
        )
    }
}

/** Circular progress ring with content in the middle. */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 92.dp,
    stroke: Dp = 10.dp,
    color: Color = LocalTunerColors.current.ink,
    track: Color = LocalTunerColors.current.ink.copy(alpha = 0.12f),
    content: @Composable () -> Unit = {},
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val arc = Size(this.size.width - w, this.size.height - w)
            val tl = Offset(w / 2, w / 2)
            drawArc(track, 0f, 360f, false, tl, arc, style = Stroke(w))
            drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, tl, arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Small round icon on a translucent white disc, for the top-right corner of pastel tiles. */
@Composable
fun TileIcon(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), contentDescription = null, tint = LocalTunerColors.current.ink, modifier = Modifier.size(18.dp)) }
}

/** "Start →" style text action at the bottom of a tile (the whole tile is the touch target). */
@Composable
fun TileAction(text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.weight(1f))
        Text("→", style = MaterialTheme.typography.titleMedium)
    }
}
