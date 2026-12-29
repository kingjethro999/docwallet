package com.instantdocs.app.scanner

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** A point in normalized image space where x and y are in [0f, 1f]. */
data class NormPoint(
    val x: Float,
    val y: Float,
) {
    fun clamped(): NormPoint = NormPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
}

/**
 * Ordered 4-point quadrilateral in normalized image coordinates (Y-down screen space).
 * Corners always follow clockwise order: topLeft, topRight, bottomRight, bottomLeft.
 */
data class NormalizedQuad(
    val topLeft: NormPoint,
    val topRight: NormPoint,
    val bottomRight: NormPoint,
    val bottomLeft: NormPoint,
) {
    fun asList(): List<NormPoint> = listOf(topLeft, topRight, bottomRight, bottomLeft)

    fun withCorner(
        index: Int,
        point: NormPoint,
    ): NormalizedQuad {
        val clamped = point.clamped()
        return when (index) {
            0 -> copy(topLeft = clamped)
            1 -> copy(topRight = clamped)
            2 -> copy(bottomRight = clamped)
            3 -> copy(bottomLeft = clamped)
            else -> this
        }
    }

    /** Rotates the quad 90 degrees clockwise to match a 90-degree clockwise image rotation. */
    fun rotated90Clockwise(): NormalizedQuad =
        orderQuadPoints(
            asList().map { NormPoint(1f - it.y, it.x).clamped() },
        )

    companion object {
        val FullImage =
            NormalizedQuad(
                topLeft = NormPoint(0f, 0f),
                topRight = NormPoint(1f, 0f),
                bottomRight = NormPoint(1f, 1f),
                bottomLeft = NormPoint(0f, 1f),
            )

        /** Centered 85% inset rectangle used only when auto-detection finds no valid quad. */
        val DefaultInset =
            NormalizedQuad(
                topLeft = NormPoint(0.075f, 0.075f),
                topRight = NormPoint(0.925f, 0.075f),
                bottomRight = NormPoint(0.925f, 0.925f),
                bottomLeft = NormPoint(0.075f, 0.925f),
            )
    }
}

enum class ScanFilter(
    val label: String,
) {
    Original("Original"),
    MagicEnhance("Magic"),
    Grayscale("Grayscale"),
    BwReceipt("B&W"),
}

/** Exact rectangle occupied by a bitmap rendered with ContentScale.Fit inside a container. */
data class ImageFitRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    fun toCanvas(point: NormPoint): Pair<Float, Float> =
        Pair(
            left + point.x * width,
            top + point.y * height,
        )

    fun toNormalized(
        canvasX: Float,
        canvasY: Float,
    ): NormPoint {
        val w = width.coerceAtLeast(1f)
        val h = height.coerceAtLeast(1f)
        return NormPoint(
            ((canvasX - left) / w).coerceIn(0f, 1f),
            ((canvasY - top) / h).coerceIn(0f, 1f),
        )
    }
}

fun computeFitRect(
    containerW: Float,
    containerH: Float,
    imageW: Int,
    imageH: Int,
): ImageFitRect {
    if (containerW <= 0f || containerH <= 0f || imageW <= 0 || imageH <= 0) {
        return ImageFitRect(0f, 0f, max(0f, containerW), max(0f, containerH))
    }
    val imgAspect = imageW.toFloat() / imageH.toFloat()
    val containerAspect = containerW / containerH
    return if (imgAspect > containerAspect) {
        val fitW = containerW
        val fitH = fitW / imgAspect
        ImageFitRect(0f, (containerH - fitH) / 2f, fitW, fitH)
    } else {
        val fitH = containerH
        val fitW = fitH * imgAspect
        ImageFitRect((containerW - fitW) / 2f, 0f, fitW, fitH)
    }
}

/**
 * Orders 4 arbitrary corner points consistently as (topLeft, topRight, bottomRight, bottomLeft).
 * Uses sum/difference heuristics first and falls back to centroid angle sorting for diamonds.
 */
fun orderQuadPoints(points: List<NormPoint>): NormalizedQuad {
    if (points.size != 4) return NormalizedQuad.DefaultInset

    val tl = points.minBy { it.x + it.y }
    val br = points.maxBy { it.x + it.y }
    val tr = points.minBy { it.y - it.x }
    val bl = points.maxBy { it.y - it.x }

    val distinct = setOf(tl, tr, br, bl)
    if (distinct.size == 4) {
        val candidate = NormalizedQuad(tl.clamped(), tr.clamped(), br.clamped(), bl.clamped())
        if (signedArea(candidate) > 0f) {
            return candidate
        }
    }

    // Fallback for axis-aligned diamonds or tied sums/diffs: sort clockwise around centroid.
    val cx = points.sumOf { it.x.toDouble() }.toFloat() / 4f
    val cy = points.sumOf { it.y.toDouble() }.toFloat() / 4f
    val sorted =
        points.sortedBy { p ->
            kotlin.math.atan2((p.y - cy).toDouble(), (p.x - cx).toDouble())
        }
    val startIdx = sorted.indices.minBy { sorted[it].x + sorted[it].y }
    val rotated = List(4) { i -> sorted[(startIdx + i) % 4].clamped() }
    return NormalizedQuad(rotated[0], rotated[1], rotated[2], rotated[3])
}

/**
 * Returns true when all 4 corners form a non-self-intersecting, strictly convex
 * clockwise polygon (in Y-down coordinates) with sufficient area and edge length.
 */
fun isStrictlyConvexQuad(
    quad: NormalizedQuad,
    minAreaFraction: Float = 0.01f,
    minEdgeFraction: Float = 0.03f,
): Boolean {
    val pts = quad.asList()
    for (i in 0 until 4) {
        val a = pts[i]
        val b = pts[(i + 1) % 4]
        val c = pts[(i + 2) % 4]
        if (hypot(b.x - a.x, b.y - a.y) < minEdgeFraction) return false
        val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
        if (cross <= 1e-4f) return false
    }
    return signedArea(quad) >= minAreaFraction
}

/** Shoelace signed area; positive for clockwise quads in Y-down screen space. */
fun signedArea(quad: NormalizedQuad): Float {
    val pts = quad.asList()
    var sum = 0f
    for (i in 0 until 4) {
        val a = pts[i]
        val b = pts[(i + 1) % 4]
        sum += (a.x * b.y) - (b.x * a.y)
    }
    return sum * 0.5f
}

/**
 * Moves one corner while keeping the quad strictly convex so users can never
 * drag a corner past an opposite edge into a bowtie shape.
 */
fun clampCornerMove(
    quad: NormalizedQuad,
    cornerIndex: Int,
    candidate: NormPoint,
    minAreaFraction: Float = 0.01f,
): NormalizedQuad {
    if (cornerIndex !in 0..3) return quad
    val target = candidate.clamped()
    val direct = quad.withCorner(cornerIndex, target)
    if (isStrictlyConvexQuad(direct, minAreaFraction)) {
        return direct
    }

    val origin = quad.asList()[cornerIndex]
    var low = 0f
    var high = 1f
    var best = quad
    repeat(8) {
        val mid = (low + high) * 0.5f
        val interpolated =
            NormPoint(
                origin.x + (target.x - origin.x) * mid,
                origin.y + (target.y - origin.y) * mid,
            )
        val trial = quad.withCorner(cornerIndex, interpolated)
        if (isStrictlyConvexQuad(trial, minAreaFraction)) {
            best = trial
            low = mid
        } else {
            high = mid
        }
    }
    return best
}

/**
 * Shifts both corners of [edgeIndex] (0=top, 1=right, 2=bottom, 3=left) by
 * ([deltaX], [deltaY]) in normalized space while keeping the quad strictly
 * convex and inside [0f..1f].
 */
fun clampEdgeMove(
    quad: NormalizedQuad,
    edgeIndex: Int,
    deltaX: Float,
    deltaY: Float,
    minAreaFraction: Float = 0.01f,
): NormalizedQuad {
    if (edgeIndex !in 0..3) return quad
    val i1 = edgeIndex
    val i2 = (edgeIndex + 1) % 4
    val pts = quad.asList()
    val p1 = pts[i1]
    val p2 = pts[i2]

    fun applyScale(t: Float): NormalizedQuad {
        val n1 = NormPoint(p1.x + deltaX * t, p1.y + deltaY * t).clamped()
        val n2 = NormPoint(p2.x + deltaX * t, p2.y + deltaY * t).clamped()
        return quad.withCorner(i1, n1).withCorner(i2, n2)
    }

    val direct = applyScale(1f)
    if (isStrictlyConvexQuad(direct, minAreaFraction = minAreaFraction, minEdgeFraction = 0.03f)) {
        return direct
    }
    var low = 0f
    var high = 1f
    var best = quad
    repeat(8) {
        val mid = (low + high) * 0.5f
        val trial = applyScale(mid)
        if (isStrictlyConvexQuad(trial, minAreaFraction = minAreaFraction, minEdgeFraction = 0.03f)) {
            best = trial
            low = mid
        } else {
            high = mid
        }
    }
    return best
}

/** Shortest Euclidean distance from point (px, py) to segment (ax, ay)-(bx, by). */
fun distanceToSegment(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float,
): Float {
    val dx = bx - ax
    val dy = by - ay
    val lenSq = dx * dx + dy * dy
    if (lenSq <= 1e-6f) return hypot(px - ax, py - ay)
    val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f)
    val projX = ax + t * dx
    val projY = ay + t * dy
    return hypot(px - projX, py - projY)
}

/**
 * Computes straightened output dimensions using the longest opposing edges,
 * capped to [maxOutputDim] while preserving aspect ratio.
 */
fun computeWarpedOutputSize(
    quad: NormalizedQuad,
    srcWidth: Int,
    srcHeight: Int,
    maxOutputDim: Int = 3200,
): Pair<Int, Int> {
    val w = srcWidth.coerceAtLeast(1).toFloat()
    val h = srcHeight.coerceAtLeast(1).toFloat()

    val tlX = quad.topLeft.x * w
    val tlY = quad.topLeft.y * h
    val trX = quad.topRight.x * w
    val trY = quad.topRight.y * h
    val brX = quad.bottomRight.x * w
    val brY = quad.bottomRight.y * h
    val blX = quad.bottomLeft.x * w
    val blY = quad.bottomLeft.y * h

    val topWidth = hypot(trX - tlX, trY - tlY)
    val bottomWidth = hypot(brX - blX, brY - blY)
    val leftHeight = hypot(blX - tlX, blY - tlY)
    val rightHeight = hypot(brX - trX, brY - trY)

    var outW = max(topWidth, bottomWidth).coerceAtLeast(64f)
    var outH = max(leftHeight, rightHeight).coerceAtLeast(64f)

    val longest = max(outW, outH)
    if (longest > maxOutputDim) {
        val scale = maxOutputDim.toFloat() / longest
        outW *= scale
        outH *= scale
    }

    return Pair(
        outW.roundToInt().coerceIn(64, maxOutputDim),
        outH.roundToInt().coerceIn(64, maxOutputDim),
    )
}

/** Linearly interpolates between two quads (used for spring-snapping detected corners). */
fun lerpQuad(
    start: NormalizedQuad,
    end: NormalizedQuad,
    fraction: Float,
): NormalizedQuad {
    val t = fraction.coerceIn(0f, 1f)

    fun lerp(
        a: NormPoint,
        b: NormPoint,
    ) = NormPoint(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    return NormalizedQuad(
        topLeft = lerp(start.topLeft, end.topLeft),
        topRight = lerp(start.topRight, end.topRight),
        bottomRight = lerp(start.bottomRight, end.bottomRight),
        bottomLeft = lerp(start.bottomLeft, end.bottomLeft),
    )
}

fun NormalizedQuad.approxEquals(
    other: NormalizedQuad,
    epsilon: Float = 0.008f,
): Boolean =
    asList().zip(other.asList()).all { (a, b) ->
        abs(a.x - b.x) <= epsilon && abs(a.y - b.y) <= epsilon
    }
