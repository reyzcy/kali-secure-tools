package com.kalisecuretools.gesturecontrol

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Turns raw hand landmarks into pan/zoom callbacks, mirroring the desktop
 * tools/gesture_control.py logic:
 *  - one hand: index fingertip drags the view while pinched (thumb+index touching)
 *  - two hands: the two index fingertips spreading apart/together zooms in/out
 */
class GestureController(
    private val onPan: (dxFraction: Float, dyFraction: Float) -> Unit,
    private val onZoom: (factor: Float) -> Unit,
) {
    private var smoothedIndex: Point? = null
    private var lastPanPoint: Point? = null
    private var zoomBaselineDist: Float? = null

    fun process(result: HandLandmarkerResult) {
        val hands = result.landmarks()
        when (hands.size) {
            1 -> {
                zoomBaselineDist = null
                processSingleHand(hands[0])
            }
            2 -> {
                lastPanPoint = null
                smoothedIndex = null
                processTwoHands(hands[0], hands[1])
            }
            else -> {
                lastPanPoint = null
                smoothedIndex = null
                zoomBaselineDist = null
            }
        }
    }

    private fun processSingleHand(landmarks: List<NormalizedLandmark>) {
        val indexTip = Point(landmarks[INDEX_TIP].x(), landmarks[INDEX_TIP].y())
        val thumbTip = Point(landmarks[THUMB_TIP].x(), landmarks[THUMB_TIP].y())

        val smoothed = smooth(indexTip)
        val isPinched = distance(indexTip, thumbTip) < PINCH_THRESHOLD

        if (isPinched) {
            lastPanPoint?.let { prev ->
                onPan(smoothed.x - prev.x, smoothed.y - prev.y)
            }
            lastPanPoint = smoothed
        } else {
            lastPanPoint = null
        }
    }

    private fun processTwoHands(handA: List<NormalizedLandmark>, handB: List<NormalizedLandmark>) {
        val tipA = Point(handA[INDEX_TIP].x(), handA[INDEX_TIP].y())
        val tipB = Point(handB[INDEX_TIP].x(), handB[INDEX_TIP].y())
        val spread = distance(tipA, tipB)

        val baseline = zoomBaselineDist
        if (baseline == null) {
            zoomBaselineDist = spread
            return
        }

        val delta = spread - baseline
        if (abs(delta) >= ZOOM_DELTA_THRESHOLD) {
            val factor = 1f + delta * ZOOM_SENSITIVITY
            onZoom(factor)
            zoomBaselineDist = spread
        }
    }

    private fun smooth(point: Point): Point {
        val prev = smoothedIndex
        val next = if (prev == null) {
            point
        } else {
            Point(
                prev.x + SMOOTHING_ALPHA * (point.x - prev.x),
                prev.y + SMOOTHING_ALPHA * (point.y - prev.y),
            )
        }
        smoothedIndex = next
        return next
    }

    private fun distance(a: Point, b: Point) = hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()

    private data class Point(val x: Float, val y: Float)

    companion object {
        private const val INDEX_TIP = 8
        private const val THUMB_TIP = 4

        private const val SMOOTHING_ALPHA = 0.5f
        private const val PINCH_THRESHOLD = 0.06f
        private const val ZOOM_DELTA_THRESHOLD = 0.015f
        private const val ZOOM_SENSITIVITY = 4f
    }
}
