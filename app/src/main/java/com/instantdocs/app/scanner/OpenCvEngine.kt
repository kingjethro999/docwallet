package com.instantdocs.app.scanner

import android.graphics.Bitmap
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max

data class CornerDetectionResult(
    val quad: NormalizedQuad,
    val detected: Boolean,
    val elapsedMs: Long,
)

/**
 * Thread-safe, lazily initialized OpenCV engine.
 * Never call from Application.onCreate() or cold-start paths. Warm up on
 * Dispatchers.Default only after the user enters the scanner or editor flow.
 */
object OpenCvEngine {
    @Volatile
    private var loaded: Boolean = false

    private val loadLock = Any()

    fun ensureLoaded(): Boolean {
        if (loaded) return true
        return synchronized(loadLock) {
            if (loaded) {
                true
            } else {
                val ok =
                    try {
                        OpenCVLoader.initLocal()
                    } catch (_: Throwable) {
                        false
                    }
                loaded = ok
                ok
            }
        }
    }

    suspend fun warmUp(): Boolean = withContext(Dispatchers.Default) { ensureLoaded() }

    /**
     * Runs mandatory automatic 4-corner document detection on a downscaled
     * proxy (max 500px on longest edge) for sub-50ms responsiveness.
     * Falls back to [NormalizedQuad.DefaultInset] only when zero valid
     * 4-sided convex polygons are found.
     */
    suspend fun detectCorners(bitmap: Bitmap): CornerDetectionResult =
        withContext(Dispatchers.Default) {
            val startMs = SystemClock.elapsedRealtime()
            if (!ensureLoaded() || bitmap.width <= 0 || bitmap.height <= 0) {
                return@withContext CornerDetectionResult(
                    quad = NormalizedQuad.DefaultInset,
                    detected = false,
                    elapsedMs = SystemClock.elapsedRealtime() - startMs,
                )
            }

            val matsToRelease = mutableListOf<Mat>()
            try {
                val fullMat = Mat().also { matsToRelease += it }
                Utils.bitmapToMat(bitmap, fullMat)

                val longest = max(fullMat.cols(), fullMat.rows())
                val scale = if (longest > 500) 500.0 / longest.toDouble() else 1.0
                val proxy =
                    if (scale < 1.0) {
                        Mat().also {
                            matsToRelease += it
                            Imgproc.resize(
                                fullMat,
                                it,
                                Size(
                                    (fullMat.cols() * scale).coerceAtLeast(1.0),
                                    (fullMat.rows() * scale).coerceAtLeast(1.0),
                                ),
                                0.0,
                                0.0,
                                Imgproc.INTER_AREA,
                            )
                        }
                    } else {
                        fullMat
                    }

                val gray = Mat().also { matsToRelease += it }
                Imgproc.cvtColor(proxy, gray, Imgproc.COLOR_RGBA2GRAY)

                val blurred = Mat().also { matsToRelease += it }
                Imgproc.GaussianBlur(gray, blurred, Size(5.0, 5.0), 0.0)

                val proxyW = proxy.cols().toFloat().coerceAtLeast(1f)
                val proxyH = proxy.rows().toFloat().coerceAtLeast(1f)

                val kernel3 =
                    Imgproc
                        .getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
                        .also { matsToRelease += it }

                // Pass A: Direct Canny + dilate for crisp documents on contrasting surfaces.
                val passA = findLargestDocumentQuad(blurred, kernel3, 50.0, 150.0, null, proxyW, proxyH)
                if (passA != null) {
                    return@withContext CornerDetectionResult(
                        quad = passA,
                        detected = true,
                        elapsedMs = SystemClock.elapsedRealtime() - startMs,
                    )
                }

                // Pass B: Morphological close + gentler Canny for low-contrast or textured desks.
                val kernel7 =
                    Imgproc
                        .getStructuringElement(Imgproc.MORPH_RECT, Size(7.0, 7.0))
                        .also { matsToRelease += it }
                val passB = findLargestDocumentQuad(blurred, kernel3, 30.0, 100.0, kernel7, proxyW, proxyH)
                val elapsed = SystemClock.elapsedRealtime() - startMs
                if (passB != null) {
                    CornerDetectionResult(passB, detected = true, elapsedMs = elapsed)
                } else {
                    CornerDetectionResult(NormalizedQuad.DefaultInset, detected = false, elapsedMs = elapsed)
                }
            } catch (_: Throwable) {
                CornerDetectionResult(
                    quad = NormalizedQuad.DefaultInset,
                    detected = false,
                    elapsedMs = SystemClock.elapsedRealtime() - startMs,
                )
            } finally {
                matsToRelease.forEach { runCatching { it.release() } }
            }
        }

    private fun findLargestDocumentQuad(
        blurredGray: Mat,
        dilateKernel: Mat,
        cannyLow: Double,
        cannyHigh: Double,
        closeKernel: Mat?,
        proxyW: Float,
        proxyH: Float,
    ): NormalizedQuad? {
        val work = mutableListOf<Mat>()
        val contours = mutableListOf<MatOfPoint>()
        try {
            val source =
                if (closeKernel != null) {
                    Mat().also {
                        work += it
                        Imgproc.morphologyEx(blurredGray, it, Imgproc.MORPH_CLOSE, closeKernel)
                    }
                } else {
                    blurredGray
                }

            val edges = Mat().also { work += it }
            Imgproc.Canny(source, edges, cannyLow, cannyHigh)
            Imgproc.dilate(edges, edges, dilateKernel)

            val hierarchy = Mat().also { work += it }
            Imgproc.findContours(edges, contours, hierarchy, Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE)

            val imageArea = proxyW * proxyH
            val minArea = imageArea * 0.10
            val maxArea = imageArea * 0.98

            val candidates =
                contours
                    .mapNotNull { c ->
                        val area = Imgproc.contourArea(c)
                        if (area in minArea..maxArea) c to area else null
                    }.sortedByDescending { it.second }
                    .take(10)

            val epsilons = doubleArrayOf(0.02, 0.03)
            for ((contour, _) in candidates) {
                val c2f = MatOfPoint2f(*contour.toArray()).also { work += it }
                val perimeter = Imgproc.arcLength(c2f, true)
                for (eps in epsilons) {
                    val approx = MatOfPoint2f().also { work += it }
                    Imgproc.approxPolyDP(c2f, approx, eps * perimeter, true)
                    if (approx.total() == 4L) {
                        val approxInt = MatOfPoint(*approx.toArray()).also { work += it }
                        if (Imgproc.isContourConvex(approxInt)) {
                            val normPts =
                                approx.toArray().map { p ->
                                    NormPoint(
                                        (p.x.toFloat() / proxyW).coerceIn(0f, 1f),
                                        (p.y.toFloat() / proxyH).coerceIn(0f, 1f),
                                    )
                                }
                            val ordered = orderQuadPoints(normPts)
                            if (isStrictlyConvexQuad(ordered, minAreaFraction = 0.08f)) {
                                return ordered
                            }
                        }
                    }
                }
            }
            return null
        } finally {
            contours.forEach { runCatching { it.release() } }
            work.forEach { runCatching { it.release() } }
        }
    }

    /**
     * Flattens and straightens [bitmap] using a 3x3 homography transform derived
     * from [quad], applying [rotationQuarterTurns] before warping when non-zero.
     */
    suspend fun warpPerspective(
        bitmap: Bitmap,
        quad: NormalizedQuad,
        rotationQuarterTurns: Int = 0,
        maxOutputDim: Int = 3200,
    ): Bitmap =
        withContext(Dispatchers.Default) {
            val rotated = rotateBitmapQuarterTurns(bitmap, rotationQuarterTurns)
            val shouldRecycleRotated = rotated !== bitmap

            if (!ensureLoaded()) {
                return@withContext rotated
            }

            val mats = mutableListOf<Mat>()
            try {
                val w = rotated.width.toDouble()
                val h = rotated.height.toDouble()
                val (outW, outH) = computeWarpedOutputSize(quad, rotated.width, rotated.height, maxOutputDim)

                val srcMat = Mat().also { mats += it }
                Utils.bitmapToMat(rotated, srcMat)

                val srcPts =
                    MatOfPoint2f(
                        Point(quad.topLeft.x * w, quad.topLeft.y * h),
                        Point(quad.topRight.x * w, quad.topRight.y * h),
                        Point(quad.bottomRight.x * w, quad.bottomRight.y * h),
                        Point(quad.bottomLeft.x * w, quad.bottomLeft.y * h),
                    ).also { mats += it }

                val dstPts =
                    MatOfPoint2f(
                        Point(0.0, 0.0),
                        Point(outW.toDouble() - 1.0, 0.0),
                        Point(outW.toDouble() - 1.0, outH.toDouble() - 1.0),
                        Point(0.0, outH.toDouble() - 1.0),
                    ).also { mats += it }

                val transform = Imgproc.getPerspectiveTransform(srcPts, dstPts).also { mats += it }
                val dstMat = Mat().also { mats += it }
                Imgproc.warpPerspective(
                    srcMat,
                    dstMat,
                    transform,
                    Size(outW.toDouble(), outH.toDouble()),
                    Imgproc.INTER_CUBIC,
                    Core.BORDER_REPLICATE,
                )

                val outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                Utils.matToBitmap(dstMat, outBmp)
                if (shouldRecycleRotated) rotated.recycle()
                outBmp
            } catch (_: Throwable) {
                rotated
            } finally {
                mats.forEach { runCatching { it.release() } }
            }
        }

    /**
     * Applies a non-destructive document enhancement filter.
     * When [filter] is [ScanFilter.Original], returns [bitmap] directly without copying.
     */
    suspend fun applyFilter(
        bitmap: Bitmap,
        filter: ScanFilter,
    ): Bitmap =
        withContext(Dispatchers.Default) {
            if (filter == ScanFilter.Original) return@withContext bitmap
            if (!ensureLoaded()) return@withContext bitmap

            val mats = mutableListOf<Mat>()
            try {
                val src = Mat().also { mats += it }
                Utils.bitmapToMat(bitmap, src)
                val dst = Mat().also { mats += it }

                when (filter) {
                    ScanFilter.Original -> return@withContext bitmap
                    ScanFilter.Grayscale -> {
                        val gray = Mat().also { mats += it }
                        Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)
                        Imgproc.cvtColor(gray, dst, Imgproc.COLOR_GRAY2RGBA)
                    }
                    ScanFilter.BwReceipt -> {
                        val gray = Mat().also { mats += it }
                        Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)
                        val smoothed = Mat().also { mats += it }
                        Imgproc.GaussianBlur(gray, smoothed, Size(3.0, 3.0), 0.0)
                        val minSide = minOf(bitmap.width, bitmap.height)
                        val rawBlock = (minSide / 28).coerceIn(15, 41)
                        val oddBlock = if (rawBlock % 2 == 0) rawBlock + 1 else rawBlock
                        val binary = Mat().also { mats += it }
                        Imgproc.adaptiveThreshold(
                            smoothed,
                            binary,
                            255.0,
                            Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                            Imgproc.THRESH_BINARY,
                            oddBlock,
                            11.0,
                        )
                        Imgproc.cvtColor(binary, dst, Imgproc.COLOR_GRAY2RGBA)
                    }
                    ScanFilter.MagicEnhance -> {
                        val bgr = Mat().also { mats += it }
                        Imgproc.cvtColor(src, bgr, Imgproc.COLOR_RGBA2BGR)
                        val lab = Mat().also { mats += it }
                        Imgproc.cvtColor(bgr, lab, Imgproc.COLOR_BGR2Lab)

                        val channels = mutableListOf<Mat>()
                        Core.split(lab, channels)
                        mats.addAll(channels)

                        val clahe = Imgproc.createCLAHE(2.4, Size(8.0, 8.0))
                        val enhancedL = Mat().also { mats += it }
                        clahe.apply(channels[0], enhancedL)
                        channels[0] = enhancedL

                        val mergedLab = Mat().also { mats += it }
                        Core.merge(channels, mergedLab)
                        val enhancedBgr = Mat().also { mats += it }
                        Imgproc.cvtColor(mergedLab, enhancedBgr, Imgproc.COLOR_Lab2BGR)

                        val blur = Mat().also { mats += it }
                        Imgproc.GaussianBlur(enhancedBgr, blur, Size(0.0, 0.0), 1.5)
                        val sharpBgr = Mat().also { mats += it }
                        Core.addWeighted(enhancedBgr, 1.45, blur, -0.45, 0.0, sharpBgr)
                        Imgproc.cvtColor(sharpBgr, dst, Imgproc.COLOR_BGR2RGBA)
                    }
                }

                val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                Utils.matToBitmap(dst, out)
                out
            } catch (_: Throwable) {
                bitmap
            } finally {
                mats.forEach { runCatching { it.release() } }
            }
        }
}
