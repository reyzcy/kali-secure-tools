package com.kalisecuretools.gesturecontrol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GestureControllerTest {

    private val panCalls = mutableListOf<Pair<Float, Float>>()
    private val zoomCalls = mutableListOf<Float>()

    private lateinit var controller: GestureController

    @Before
    fun setUp() {
        panCalls.clear()
        zoomCalls.clear()
        controller = GestureController(
            onPan = { dx, dy -> panCalls.add(dx to dy) },
            onZoom = { factor -> zoomCalls.add(factor) },
        )
    }

    /** 21 landmarks with the index tip and thumb tip pinned to the given positions. */
    private fun handWith(index: NormalizedPoint, thumb: NormalizedPoint): List<NormalizedPoint> =
        List(21) { i ->
            when (i) {
                GestureController.INDEX_TIP -> index
                GestureController.THUMB_TIP -> thumb
                else -> NormalizedPoint(0f, 0f)
            }
        }

    /** Thumb tip held a fixed, pinch-distance offset from the index tip as the hand moves. */
    private fun pinchedHand(index: NormalizedPoint) = handWith(index, NormalizedPoint(index.x - 0.01f, index.y))

    @Test
    fun `pinched single hand pans on movement`() {
        controller.process(listOf(pinchedHand(NormalizedPoint(0.5f, 0.5f))))
        assertTrue("first frame should not pan (no previous point yet)", panCalls.isEmpty())

        controller.process(listOf(pinchedHand(NormalizedPoint(0.6f, 0.5f))))
        assertEquals(1, panCalls.size)
        val (dx, dy) = panCalls.single()
        assertEquals(0.05f, dx, 1e-4f)
        assertEquals(0f, dy, 1e-4f)
    }

    @Test
    fun `unpinched single hand never pans`() {
        val farThumb = NormalizedPoint(0.0f, 0.0f)

        controller.process(listOf(handWith(NormalizedPoint(0.5f, 0.5f), farThumb)))
        controller.process(listOf(handWith(NormalizedPoint(0.6f, 0.5f), farThumb)))
        controller.process(listOf(handWith(NormalizedPoint(0.7f, 0.5f), farThumb)))

        assertTrue(panCalls.isEmpty())
    }

    @Test
    fun `two hands spreading apart zooms in`() {
        val handA = handWith(NormalizedPoint(0.3f, 0.5f), NormalizedPoint(0f, 0f))
        val handB = handWith(NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0f, 0f))
        controller.process(listOf(handA, handB)) // establishes baseline spread of 0.2
        assertTrue(zoomCalls.isEmpty())

        val handASpread = handWith(NormalizedPoint(0.25f, 0.5f), NormalizedPoint(0f, 0f))
        val handBSpread = handWith(NormalizedPoint(0.55f, 0.5f), NormalizedPoint(0f, 0f))
        controller.process(listOf(handASpread, handBSpread)) // spread grows to 0.3

        assertEquals(1, zoomCalls.size)
        assertTrue("zooming apart should zoom in (factor > 1)", zoomCalls.single() > 1f)
    }

    @Test
    fun `two hands closing together zooms out`() {
        val handA = handWith(NormalizedPoint(0.2f, 0.5f), NormalizedPoint(0f, 0f))
        val handB = handWith(NormalizedPoint(0.6f, 0.5f), NormalizedPoint(0f, 0f))
        controller.process(listOf(handA, handB)) // baseline spread 0.4

        val handAClose = handWith(NormalizedPoint(0.3f, 0.5f), NormalizedPoint(0f, 0f))
        val handBClose = handWith(NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0f, 0f))
        controller.process(listOf(handAClose, handBClose)) // spread shrinks to 0.2

        assertEquals(1, zoomCalls.size)
        assertTrue("closing hands should zoom out (factor < 1)", zoomCalls.single() < 1f)
    }

    @Test
    fun `switching from one hand to two resets pan state without a spurious jump`() {
        controller.process(listOf(pinchedHand(NormalizedPoint(0.5f, 0.5f))))
        controller.process(listOf(pinchedHand(NormalizedPoint(0.6f, 0.5f))))
        assertEquals(1, panCalls.size)

        // Two hands appear - should reset internal pan tracking, not emit zoom either
        // (first two-hand frame only establishes the zoom baseline).
        controller.process(
            listOf(
                handWith(NormalizedPoint(0.2f, 0.5f), NormalizedPoint(0f, 0f)),
                handWith(NormalizedPoint(0.8f, 0.5f), NormalizedPoint(0f, 0f)),
            )
        )
        assertEquals(1, panCalls.size)
        assertTrue(zoomCalls.isEmpty())

        // Back to a single pinched hand: first frame after the reset must not pan.
        controller.process(listOf(pinchedHand(NormalizedPoint(0.1f, 0.1f))))
        assertEquals(1, panCalls.size)
    }

    @Test
    fun `no hands resets zoom baseline`() {
        val handA = handWith(NormalizedPoint(0.3f, 0.5f), NormalizedPoint(0f, 0f))
        val handB = handWith(NormalizedPoint(0.5f, 0.5f), NormalizedPoint(0f, 0f))
        controller.process(listOf(handA, handB)) // establishes baseline

        controller.process(emptyList()) // hands lost

        val handASpread = handWith(NormalizedPoint(0.25f, 0.5f), NormalizedPoint(0f, 0f))
        val handBSpread = handWith(NormalizedPoint(0.55f, 0.5f), NormalizedPoint(0f, 0f))
        controller.process(listOf(handASpread, handBSpread)) // must re-establish baseline, not zoom

        assertTrue("baseline should have reset after hands were lost", zoomCalls.isEmpty())
    }
}
