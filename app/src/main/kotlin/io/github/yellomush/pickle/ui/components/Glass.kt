package io.github.yellomush.pickle.ui.components

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * Frosted glass without a library.
 *
 * 1. [glassSource] records the screen content into a [GraphicsLayer] (a RenderNode) and draws it as usual.
 * 2. [glassBackdrop] draws that same node again behind a floating element, shifted by
 *    Δ = position(element) − position(source) and blurred with a RenderEffect.
 *
 * RenderNodes are drawn by reference, so when the content scrolls or animates the glass follows
 * without extra work. Blur needs Android 12 (API 31); older phones get only the tint.
 */
@Stable
class GlassState internal constructor(internal val content: GraphicsLayer, internal val blurred: GraphicsLayer) {
    internal var sourceOffset by mutableStateOf(Offset.Zero)
    internal var sourceSize by mutableStateOf(IntSize.Zero)

    companion object {
        val blurSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
}

@Composable
fun rememberGlassState(): GlassState {
    val content = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    return remember(content, blurred) { GlassState(content, blurred) }
}

/** The content that glass elements show through. Must not contain those elements itself. */
fun Modifier.glassSource(state: GlassState): Modifier = this
    .onGloballyPositioned {
        state.sourceOffset = it.positionInRoot()
        state.sourceSize = it.size
    }
    .drawWithContent {
        state.content.record { this@drawWithContent.drawContent() }
        drawLayer(state.content)
    }

/**
 * Draws the blurred content behind this element. Clip the element to its shape before this modifier.
 * [base] is the page colour: painted first so the sharp content underneath can't show through the
 * blur's soft, partly transparent edges.
 */
@Composable
fun Modifier.glassBackdrop(state: GlassState, base: Color, blur: Dp = 28.dp): Modifier {
    if (!GlassState.blurSupported) return this
    val radius = with(LocalDensity.current) { blur.toPx() }
    var offset by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { offset = it.positionInRoot() }
        .drawBehind {
            drawRect(base)
            if (state.sourceSize == IntSize.Zero) return@drawBehind
            val blurred = state.blurred
            blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
            blurred.record(size = state.sourceSize) { drawLayer(state.content) }
            translate(state.sourceOffset.x - offset.x, state.sourceOffset.y - offset.y) { drawLayer(blurred) }
        }
}

/**
 * Height the floating tab bar covers at the bottom of a tab screen (bar + margins + system nav bar).
 * Tab screens add it as bottom content padding, so their last item can scroll clear of the bar
 * while everything above still slides underneath the glass.
 */
val LocalBottomBarInset = androidx.compose.runtime.compositionLocalOf { 0.dp }
