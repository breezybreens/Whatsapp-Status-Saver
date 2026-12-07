package com.breens.whatsappstatussaver.viewer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import kotlin.math.abs

/** Zoom and pan of one viewer page. */
@Stable
class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set

    val isZoomed: Boolean get() = scale > 1.01f

    /** Zoom by [zoom] about [centroid] (in layout pixels), then move by [pan]. */
    fun transform(zoom: Float, pan: Offset, centroid: Offset, size: IntSize) {
        val newScale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
        val fromCenter = centroid - size.toSize().center()
        // Keep the point under the fingers where it is while the scale changes.
        val zoomed = fromCenter - (fromCenter - offset) * (newScale / scale)
        scale = newScale
        offset = clamp(zoomed + pan, size)
    }

    fun toggle(tap: Offset, size: IntSize) {
        if (isZoomed) reset() else transform(DOUBLE_TAP_SCALE / scale, Offset.Zero, tap, size)
    }

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    private fun clamp(value: Offset, size: IntSize): Offset {
        val maxX = size.width * (scale - 1) / 2
        val maxY = size.height * (scale - 1) / 2
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }

    private fun androidx.compose.ui.geometry.Size.center() = Offset(width / 2, height / 2)

    private companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 5f
        const val DOUBLE_TAP_SCALE = 2.5f
    }
}

fun Modifier.zoomed(state: ZoomState): Modifier = graphicsLayer {
    scaleX = state.scale
    scaleY = state.scale
    translationX = state.offset.x
    translationY = state.offset.y
}

/**
 * Every touch on a viewer page (spec 2.2 R3):
 * - a tap toggles the chrome; a double tap zooms (photos only);
 * - two fingers pinch-zoom, and one finger pans while zoomed (photos only);
 * - a mostly-vertical one-finger drag while not zoomed drags the viewer to dismiss it.
 *
 * Horizontal drags are left unconsumed so the pager underneath still swipes between pages.
 */
fun Modifier.viewerGestures(
    zoom: ZoomState,
    zoomable: Boolean,
    onTap: () -> Unit,
    onDismissDrag: (deltaY: Float) -> Unit,
    onDismissEnd: () -> Unit,
): Modifier = this
    .pointerInput(zoomable) {
        detectTapGestures(
            onTap = { onTap() },
            onDoubleTap = if (zoomable) {
                { zoom.toggle(it, size) }
            } else {
                null
            },
        )
    }
    .pointerInput(zoomable) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var total = Offset.Zero
            var dismissing = false
            var horizontal = false
            do {
                val event = awaitPointerEvent()
                val pressed = event.changes.count { it.pressed }
                when {
                    pressed >= 2 && zoomable -> {
                        zoom.transform(event.calculateZoom(), event.calculatePan(), event.calculateCentroid(), size)
                        event.changes.forEach { it.consume() }
                    }

                    pressed == 1 && zoom.isZoomed -> {
                        zoom.transform(1f, event.calculatePan(), Offset.Zero, size)
                        event.changes.forEach { it.consume() }
                    }

                    pressed == 1 && !horizontal -> {
                        val pan = event.calculatePan()
                        total += pan
                        if (!dismissing && abs(total.x) > slop && abs(total.x) >= abs(total.y)) {
                            horizontal = true // the pager's swipe
                        } else if (!dismissing && abs(total.y) > slop && abs(total.y) > abs(total.x) * 1.5f) {
                            dismissing = true
                        }
                        if (dismissing) {
                            onDismissDrag(pan.y)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            } while (event.changes.any { it.pressed })
            if (dismissing) onDismissEnd()
        }
    }
