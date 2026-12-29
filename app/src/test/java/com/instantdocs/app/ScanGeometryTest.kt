package com.instantdocs.app

import com.instantdocs.app.scanner.NormPoint
import com.instantdocs.app.scanner.NormalizedQuad
import com.instantdocs.app.scanner.clampCornerMove
import com.instantdocs.app.scanner.clampEdgeMove
import com.instantdocs.app.scanner.computeFitRect
import com.instantdocs.app.scanner.computeWarpedOutputSize
import com.instantdocs.app.scanner.distanceToSegment
import com.instantdocs.app.scanner.isStrictlyConvexQuad
import com.instantdocs.app.scanner.orderQuadPoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanGeometryTest {
    @Test
    fun orderQuadPointsSortsScrambledCorners() {
        val scrambled =
            listOf(
                NormPoint(0.9f, 0.85f),
                NormPoint(0.1f, 0.12f),
                NormPoint(0.08f, 0.88f),
                NormPoint(0.92f, 0.1f),
            )
        val quad = orderQuadPoints(scrambled)
        assertEquals(NormPoint(0.1f, 0.12f), quad.topLeft)
        assertEquals(NormPoint(0.92f, 0.1f), quad.topRight)
        assertEquals(NormPoint(0.9f, 0.85f), quad.bottomRight)
        assertEquals(NormPoint(0.08f, 0.88f), quad.bottomLeft)
        assertTrue(isStrictlyConvexQuad(quad))
    }

    @Test
    fun orderQuadPointsHandlesDiamondWithTiedSums() {
        val diamond =
            listOf(
                NormPoint(0.5f, 0.1f),
                NormPoint(0.9f, 0.5f),
                NormPoint(0.5f, 0.9f),
                NormPoint(0.1f, 0.5f),
            )
        val quad = orderQuadPoints(diamond)
        assertTrue(isStrictlyConvexQuad(quad))
    }

    @Test
    fun isStrictlyConvexRejectsBowtieAndConcaveQuads() {
        val bowtie =
            NormalizedQuad(
                topLeft = NormPoint(0.1f, 0.1f),
                topRight = NormPoint(0.9f, 0.9f),
                bottomRight = NormPoint(0.9f, 0.1f),
                bottomLeft = NormPoint(0.1f, 0.9f),
            )
        assertFalse(isStrictlyConvexQuad(bowtie))

        val concave =
            NormalizedQuad(
                topLeft = NormPoint(0.1f, 0.1f),
                topRight = NormPoint(0.9f, 0.1f),
                bottomRight = NormPoint(0.35f, 0.4f),
                bottomLeft = NormPoint(0.1f, 0.9f),
            )
        assertFalse(isStrictlyConvexQuad(concave))

        val tiny =
            NormalizedQuad(
                topLeft = NormPoint(0.49f, 0.49f),
                topRight = NormPoint(0.51f, 0.49f),
                bottomRight = NormPoint(0.51f, 0.51f),
                bottomLeft = NormPoint(0.49f, 0.51f),
            )
        assertFalse(isStrictlyConvexQuad(tiny))
    }

    @Test
    fun clampCornerMovePreventsSelfIntersectingDrag() {
        val start = NormalizedQuad.DefaultInset
        // Try dragging topLeft past the diagonal connecting topRight and bottomLeft.
        val moved = clampCornerMove(start, cornerIndex = 0, candidate = NormPoint(0.85f, 0.85f))
        assertTrue(isStrictlyConvexQuad(moved))
    }

    @Test
    fun rotated90ClockwiseMapsCornersAccurately() {
        val quad =
            NormalizedQuad(
                topLeft = NormPoint(0.2f, 0.1f),
                topRight = NormPoint(0.8f, 0.1f),
                bottomRight = NormPoint(0.8f, 0.6f),
                bottomLeft = NormPoint(0.2f, 0.6f),
            )
        val rotated = quad.rotated90Clockwise()
        assertTrue(isStrictlyConvexQuad(rotated))
        assertEquals(0.4f, rotated.topLeft.x, 0.001f)
        assertEquals(0.2f, rotated.topLeft.y, 0.001f)
        assertEquals(0.9f, rotated.topRight.x, 0.001f)
        assertEquals(0.2f, rotated.topRight.y, 0.001f)
    }

    @Test
    fun computeWarpedOutputSizeUsesLongestOpposingEdgesAndCapsMax() {
        val quad =
            NormalizedQuad(
                topLeft = NormPoint(0.2f, 0.1f),
                topRight = NormPoint(0.7f, 0.1f),
                bottomRight = NormPoint(0.9f, 0.9f),
                bottomLeft = NormPoint(0.1f, 0.9f),
            )
        val (w, h) = computeWarpedOutputSize(quad, srcWidth = 2000, srcHeight = 3000, maxOutputDim = 3200)
        // Longest width = bottom (0.8 * 2000 = 1600), longest height ~ 0.806 * 3000 = 2418.
        assertEquals(1600, w)
        assertTrue(h in 2400..2460)

        val (cw, ch) = computeWarpedOutputSize(quad, srcWidth = 6000, srcHeight = 8000, maxOutputDim = 2000)
        assertTrue(cw <= 2000 && ch <= 2000)
        assertEquals(2000, maxOf(cw, ch))
    }

    @Test
    fun computeFitRectCentersAndRoundTripsCoordinates() {
        val fit = computeFitRect(containerW = 1000f, containerH = 1000f, imageW = 500, imageH = 1000)
        assertEquals(250f, fit.left, 0.01f)
        assertEquals(0f, fit.top, 0.01f)
        assertEquals(500f, fit.width, 0.01f)
        assertEquals(1000f, fit.height, 0.01f)

        val (cx, cy) = fit.toCanvas(NormPoint(0.5f, 0.25f))
        assertEquals(500f, cx, 0.01f)
        assertEquals(250f, cy, 0.01f)
        val roundTrip = fit.toNormalized(cx, cy)
        assertEquals(0.5f, roundTrip.x, 0.001f)
        assertEquals(0.25f, roundTrip.y, 0.001f)
    }

    @Test
    fun clampEdgeMoveShiftsEdgeAndStaysConvexAndClamped() {
        val start = NormalizedQuad.DefaultInset
        val movedTop = clampEdgeMove(start, edgeIndex = 0, deltaX = 0f, deltaY = 0.15f)
        assertTrue(isStrictlyConvexQuad(movedTop))
        assertEquals(0.225f, movedTop.topLeft.y, 0.001f)
        assertEquals(0.225f, movedTop.topRight.y, 0.001f)
        assertEquals(start.bottomLeft.y, movedTop.bottomLeft.y, 0.001f)

        val pushedPastBottom = clampEdgeMove(start, edgeIndex = 0, deltaX = 0f, deltaY = 0.95f)
        assertTrue(isStrictlyConvexQuad(pushedPastBottom))

        val movedLeftOut = clampEdgeMove(start, edgeIndex = 3, deltaX = -0.5f, deltaY = 0f)
        assertTrue(isStrictlyConvexQuad(movedLeftOut))
        assertEquals(0f, movedLeftOut.topLeft.x, 0.001f)
        assertEquals(0f, movedLeftOut.bottomLeft.x, 0.001f)
    }

    @Test
    fun distanceToSegmentMatchesPerpendicularAndEndpointDistances() {
        assertEquals(5f, distanceToSegment(5f, 5f, 0f, 0f, 10f, 0f), 0.001f)
        assertEquals(5f, distanceToSegment(-3f, 4f, 0f, 0f, 10f, 0f), 0.001f)
        assertEquals(0f, distanceToSegment(5f, 0f, 0f, 0f, 10f, 0f), 0.001f)
    }
}
