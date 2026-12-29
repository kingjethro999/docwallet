package com.instantdocs.app.preview

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Zero-wait PDF page rasterizer backed by Android's built-in PdfRenderer.
 * Serializes all native PdfRenderer calls through a Mutex, caches rendered
 * bitmaps in an in-memory LruCache (without recycling live Compose bitmaps),
 * and supports prefetching only currentPage +/- 1.
 */
class PdfPageCache(
    file: File,
) : Closeable {
    private val mutex = Mutex()
    private var descriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private val aspectRatios = ConcurrentHashMap<Int, Float>()

    @Volatile
    private var closed = false

    val pageCount: Int
    val isOpen: Boolean get() = !closed && renderer != null && pageCount > 0

    private val maxCacheKb: Int =
        run {
            val maxMemKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
            min(maxMemKb / 8, 28 * 1024).coerceAtLeast(4 * 1024)
        }

    private val bitmapCache =
        object : LruCache<Int, Bitmap>(maxCacheKb) {
            override fun sizeOf(
                key: Int,
                value: Bitmap,
            ): Int = (value.allocationByteCount / 1024).coerceAtLeast(1)
        }

    init {
        var count = 0
        try {
            if (file.exists() && file.length() > 0L) {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val pdf = PdfRenderer(pfd)
                descriptor = pfd
                renderer = pdf
                count = pdf.pageCount
            }
        } catch (_: Exception) {
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
            renderer = null
            descriptor = null
            count = 0
        }
        pageCount = count
    }

    fun getCachedPage(pageIndex: Int): Bitmap? = bitmapCache.get(pageIndex)

    suspend fun pageAspectRatio(pageIndex: Int): Float {
        aspectRatios[pageIndex]?.let { return it }
        if (closed || pageIndex !in 0 until pageCount) return DEFAULT_ASPECT
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                if (closed) return@withLock DEFAULT_ASPECT
                val r = renderer ?: return@withLock DEFAULT_ASPECT
                try {
                    r.openPage(pageIndex).use { page ->
                        val ratio =
                            if (page.height > 0) {
                                page.width.toFloat() / page.height.toFloat()
                            } else {
                                DEFAULT_ASPECT
                            }
                        aspectRatios[pageIndex] = ratio
                        ratio
                    }
                } catch (_: Exception) {
                    DEFAULT_ASPECT
                }
            }
        }
    }

    suspend fun renderPage(
        pageIndex: Int,
        targetWidthPx: Int,
    ): Bitmap? {
        if (closed || pageIndex !in 0 until pageCount) return null
        val safeWidth = targetWidthPx.coerceIn(240, 2200)
        bitmapCache.get(pageIndex)?.let { cached ->
            if (!cached.isRecycled && cached.width >= (safeWidth * 0.75f).toInt()) {
                return cached
            }
        }
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                if (closed) return@withLock null
                bitmapCache.get(pageIndex)?.let { cached ->
                    if (!cached.isRecycled && cached.width >= (safeWidth * 0.75f).toInt()) {
                        return@withLock cached
                    }
                }
                val r = renderer ?: return@withLock null
                try {
                    r.openPage(pageIndex).use { page ->
                        val pageW = page.width.coerceAtLeast(1)
                        val pageH = page.height.coerceAtLeast(1)
                        aspectRatios[pageIndex] = pageW.toFloat() / pageH.toFloat()
                        val scale = safeWidth.toFloat() / pageW
                        val outW = safeWidth
                        val outH = (pageH * scale).roundToInt().coerceIn(1, 3600)
                        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        if (!closed) {
                            bitmapCache.put(pageIndex, bmp)
                        }
                        bmp
                    }
                } catch (_: OutOfMemoryError) {
                    bitmapCache.evictAll()
                    null
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    /** Prefetches only the immediate neighboring pages (currentPage +/- 1). */
    fun prefetchAround(
        scope: CoroutineScope,
        currentPage: Int,
        targetWidthPx: Int,
    ) {
        if (closed || pageCount <= 1) return
        val neighbors = listOf(currentPage - 1, currentPage + 1).filter { it in 0 until pageCount }
        neighbors.forEach { index ->
            if (bitmapCache.get(index) == null) {
                scope.launch(Dispatchers.IO) {
                    renderPage(index, targetWidthPx)
                }
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        bitmapCache.evictAll()
        // Wait briefly only if a render is mid-flight, on a background-safe block.
        if (mutex.tryLock()) {
            try {
                runCatching { renderer?.close() }
                runCatching { descriptor?.close() }
                renderer = null
                descriptor = null
            } finally {
                mutex.unlock()
            }
        } else {
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
            renderer = null
            descriptor = null
        }
    }

    companion object {
        // Standard US Letter / A4 portrait approximation before page metadata is read.
        private const val DEFAULT_ASPECT = 0.72f
    }
}
