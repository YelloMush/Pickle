package dev.yourname.tuner.ui.tuner

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.yourname.tuner.R
import dev.yourname.tuner.dsp.NoteMath
import dev.yourname.tuner.dsp.TargetMode
import dev.yourname.tuner.dsp.Tuning

/**
 * Basic horizontal cents meter, −50…+50. A placeholder for Step 4's gauge, but already
 * animated: the engine updates ~43×/s, and the spring interpolates between updates at the
 * display's frame rate.
 */
@Composable
fun CentsMeter(cents: Double?, active: Boolean, inTune: Boolean, modifier: Modifier = Modifier) {
    val target = (cents ?: 0.0).coerceIn(-50.0, 50.0).toFloat()
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "cents",
    )
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant
    val indicatorColor = if (cents == null) trackColor else centsColor(cents, inTune)
    val alpha = if (active) 1f else 0.35f

    Canvas(modifier.semantics { if (cents != null) contentDescription = "%+.0f cents".format(cents) }) {
        val midY = size.height / 2
        fun xOf(c: Float) = (c + 50f) / 100f * size.width

        drawLine(trackColor.copy(alpha = 0.4f), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 3.dp.toPx())
        for (c in -50..50 step 10) {
            val half = if (c == 0) size.height * 0.45f else size.height * 0.18f
            drawLine(
                trackColor.copy(alpha = if (c == 0) 0.9f else 0.5f),
                Offset(xOf(c.toFloat()), midY - half), Offset(xOf(c.toFloat()), midY + half),
                strokeWidth = if (c == 0) 3.dp.toPx() else 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        if (cents != null) {
            drawCircle(indicatorColor.copy(alpha = alpha), radius = size.height * 0.22f, center = Offset(xOf(animated), midY))
        }
    }
}

/**
 * Auto chip plus one chip per string (low → high, left → right, as when looking down at the guitar).
 * In auto mode the chip of the detected string lights up; in manual mode the chosen one does.
 */
@Composable
fun StringChips(
    tuning: Tuning,
    mode: TargetMode,
    detectedIndex: Int?,
    onStringTapped: (Int) -> Unit,
    onAutoSelected: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilterChip(
            selected = mode == TargetMode.Auto,
            onClick = onAutoSelected,
            label = { Text(stringResource(R.string.mode_auto)) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tuning.strings.forEachIndexed { index, midi ->
                val selected = when (mode) {
                    TargetMode.Auto -> index == detectedIndex
                    is TargetMode.Manual -> index == mode.stringIndex
                }
                val name = NoteMath.noteName(midi)
                // String numbers count from the high E (1) down to the low E (6).
                val stringNumber = tuning.strings.size - index
                val description = stringResource(R.string.string_chip_description, stringNumber, name)
                FilterChip(
                    selected = selected,
                    onClick = { onStringTapped(index) },
                    label = {
                        Text(
                            NoteMath.pitchClass(midi),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    modifier = Modifier.weight(1f).semantics {
                        contentDescription = description
                        if (selected) stateDescription = "active"
                    },
                )
            }
        }
    }
}
