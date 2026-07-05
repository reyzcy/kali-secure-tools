package com.kalisecuretools.gesturecontrol

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Turns raw hand landmarks into pan/zoom callbacks, mirroring the desktop
 * tools/gesture_control.py logic:
 *  - one hand: index fingertip drags the view while pinched (thumb+index touching)
 *  - two hands: the two index fingertips spreading apart/together zooms in/out
 *
 * Deliberately takes plain [NormalizedPoint] lists rather than MediaPipe's own
 * result type, so this class is unit-testable without the MediaPipe runtime.
 */
class GestureController(
    private val onPan: (dxFraction: Float, dyFraction: Float) -> Unit,
    private val onZoom: (factor: Float) -> Unit,
) {
    private var smoothedIndex: NormalizedPoint? = null
    private var lastPanPoint: NormalizedPoint? = null
    private var zoomBaselineDist: Float? = null

    /** [hands] is one list of 21 landmarks per detected hand (MediaPipe HandLandmarker order). */
    fun process(hands: List<List<NormalizedPoint>>) {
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

    private fun processSingleHand(landmarks: List<NormalizedPoint>) {
        val indexTip = landmarks[INDEX_TIP]
        val thumbTip = landmarks[THUMB_TIP]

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

    private fun processTwoHands(handA: List<NormalizedPoint>, handB: List<NormalizedPoint>) {
        val tipA = handA[INDEX_TIP]
        val tipB = handB[INDEX_TIP]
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

    private fun smooth(point: NormalizedPoint): NormalizedPoint {
        val prev = smoothedIndex
        val next = if (prev == null) {
            point
        } else {
            NormalizedPoint(
                prev.x + SMOOTHING_ALPHA * (point.x - prev.x),
                prev.y + SMOOTHING_ALPHA * (point.y - prev.y),
            )
        }
        smoothedIndex = next
        return next
    }

    private fun distance(a: NormalizedPoint, b: NormalizedPoint) =
        hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()

    companion object {
        const val INDEX_TIP = 8
        const val THUMB_TIP = 4

        const val SMOOTHING_ALPHA = 0.5f
        const val PINCH_THRESHOLD = 0.06f
        const val ZOOM_DELTA_THRESHOLD = 0.015f
        const val ZOOM_SENSITIVITY = 4f
    }
}
