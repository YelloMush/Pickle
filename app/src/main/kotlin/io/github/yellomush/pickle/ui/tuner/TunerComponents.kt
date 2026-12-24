package io.github.yellomush.pickle.ui.tuner

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.dsp.NoteMath
import io.github.yellomush.pickle.dsp.TargetMode
import io.github.yellomush.pickle.dsp.Tuning
import io.github.yellomush.pickle.ui.theme.LocalTunerColors
import io.github.yellomush.pickle.ui.theme.forCents
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Semicircular gauge, −50…+50 ¢. Angle θ(c) = 180° + (c + 50) · 1.8°, so 0 ¢ points straight up.
 * The arc is a sweep gradient red → amber → green → amber → red; the needle springs toward each
 * new reading (≈43 updates/s), and the spring interpolates at the display's frame rate.
 */
@Composable
fun ArcGauge(cents: Double?, active: Boolean, inTune: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalTunerColors.current
    val target = (cents ?: 0.0).coerceIn(-50.0, 50.0).toFloat()
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "needle",
    )
    val needleColor by animateColorAsState(
        if (cents == null) MaterialTheme.colorScheme.onSurfaceVariant else colors.forCents(cents, inTune),
        label = "needleColor",
    )
    val glow by animateFloatAsState(if (inTune && active) 1f else 0f, label = "glow")
    val tick = MaterialTheme.colorScheme.onSurfaceVariant
    val alpha = if (active) 1f else 0.4f

    Canvas(
        modifier.aspectRatio(2f).semantics {
            contentDescription = if (cents == null) "No reading" else "%+.0f cents".format(cents)
        },
    ) {
        val stroke = size.height * 0.09f
        val radius = minOf(size.width / 2, size.height) - stroke
        val center = Offset(size.width / 2, size.height - stroke * 0.2f)
        fun angle(c: Float) = (180.0 + (c + 50.0) * 1.8) * PI / 180.0
        fun point(c: Float, r: Float) = Offset(center.x + r * cos(angle(c)).toFloat(), center.y + r * sin(angle(c)).toFloat())

        // Sweep gradient fractions: f = θ / 360°, so −50 ¢ → 0.5, 0 ¢ → 0.75, +50 ¢ → 1.0.
        fun f(c: Float) = (180f + (c + 50f) * 1.8f) / 360f
        val brush = Brush.sweepGradient(
            0f to colors.off,
            f(-50f) to colors.off,
            f(-20f) to colors.close,
            f(-5f) to colors.inTune,
            f(5f) to colors.inTune,
            f(20f) to colors.close,
            1f to colors.off,
            center = center,
        )
        val arcTopLeft = Offset(center.x - radius, center.y - radius)
        if (glow > 0f) {
            drawArc(
                colors.inTune.copy(alpha = 0.18f * glow), 180f, 180f, false, arcTopLeft, Size(radius * 2, radius * 2),
                style = Stroke(stroke * 2.2f, cap = StrokeCap.Round),
            )
        }
        drawArc(brush, 180f, 180f, false, arcTopLeft, Size(radius * 2, radius * 2), alpha = 0.9f * alpha, style = Stroke(stroke, cap = StrokeCap.Round))

        for (c in -50..50 step 10) {
            val major = c == 0
            drawLine(
                tick.copy(alpha = if (major) 0.9f else 0.45f),
                point(c.toFloat(), radius - stroke * (if (major) 1.6f else 1.0f)),
                point(c.toFloat(), radius - stroke * 0.7f),
                strokeWidth = if (major) 3.dp.toPx() else 1.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        if (cents != null) {
            drawLine(needleColor.copy(alpha = alpha), center, point(animated, radius - stroke * 0.2f), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(needleColor.copy(alpha = alpha), radius = stroke * 0.75f, center = point(animated, radius))
        }
        drawCircle(needleColor, radius = stroke * 0.55f, center = center)
    }
}

/**
 * Auto chip plus one round button per string (low → high, left → right, as when looking down at
 * the guitar). Strings that have locked in tune this session get a green ring.
 */
@Composable
fun StringChips(
    tuning: Tuning,
    mode: TargetMode,
    detectedIndex: Int?,
    tuned: Set<Int>,
    onStringTapped: (Int) -> Unit,
    onAutoSelected: () -> Unit,
) {
    val colors = LocalTunerColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (tuned.size == tuning.strings.size) stringResource(R.string.all_tuned_count)
            else stringResource(R.string.tuned_count, tuned.size, tuning.strings.size),
            style = MaterialTheme.typography.titleSmall,
            color = if (tuned.size == tuning.strings.size) colors.inTune else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            stringResource(if (mode == TargetMode.Auto) R.string.mode_auto_hint else R.string.mode_manual_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            tuning.strings.forEachIndexed { index, midi ->
                val selected = when (mode) {
                    TargetMode.Auto -> index == detectedIndex
                    is TargetMode.Manual -> index == mode.stringIndex
                }
                val isTuned = index in tuned
                // String numbers count from the high E (1) down to the low E (6).
                val description = stringResource(R.string.string_chip_description, tuning.strings.size - index, NoteMath.noteName(midi))
                val background by animateColorAsState(
                    when {
                        selected -> MaterialTheme.colorScheme.primary
                        isTuned -> colors.pastel.mint
                        else -> colors.glass
                    },
                    label = "chip",
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(background)
                        .then(if (isTuned) Modifier.border(BorderStroke(3.dp, colors.inTune), CircleShape) else Modifier)
                        .clickable { onStringTapped(index) }
                        .semantics {
                            role = Role.Button
                            contentDescription = description
                            this.selected = selected
                            if (isTuned) stateDescription = "in tune"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        NoteMath.pitchClass(midi),
                        style = MaterialTheme.typography.titleMedium,
                        color = when {
                            selected -> MaterialTheme.colorScheme.onPrimary
                            isTuned -> colors.ink
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
                Text(
                    "${tuning.strings.size - index}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        FilterChip(
            selected = mode == TargetMode.Auto,
            onClick = onAutoSelected,
            label = { Text(stringResource(R.string.mode_auto)) },
        )
    }
}
