package com.abutorab.routine

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange

suspend fun PointerInputScope.detectZoomPanFling(
    canPan: () -> Boolean = { true },
    onGesture: (centroid: Offset, pan: Offset, zoom: Float) -> Unit,
    onFling: (velocity: androidx.compose.ui.unit.Velocity) -> Unit
) {
    awaitEachGesture {
        val velocityTracker = VelocityTracker()
        var didTransform = false
        awaitFirstDown(requireUnconsumed = false)

        do {
            val event = awaitPointerEvent()
            val pressedCount = event.changes.count { it.pressed }
            val zoomChange = event.calculateZoom()
            val panChange = event.calculatePan()
            val centroid = event.calculateCentroid(useCurrent = false)

            val shouldHandle = didTransform || pressedCount > 1 || zoomChange != 1f || canPan()
            if (shouldHandle) {
                if (zoomChange != 1f || panChange != Offset.Zero) {
                    didTransform = true
                    onGesture(centroid, panChange, zoomChange)
                }

                event.changes.forEach { change ->
                    if (change.positionChange() != Offset.Zero) {
                        change.consume()
                    }
                    velocityTracker.addPointerInputChange(change)
                }
            }
        } while (event.changes.any { it.pressed })

        if (didTransform) {
            val velocity = velocityTracker.calculateVelocity()
            onFling(velocity)
        }
    }
}
