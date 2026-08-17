package com.coursealbum.app.ui

import android.content.ClipData
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.util.LruCache
import android.view.View
import com.coursealbum.app.data.PhotoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 拖拽缩略图缓存：≤400px 位图，LRU 上限 8MB（约 12 张，足够看图页翻页预取），
 * 避免每次拖拽重复解码，同时控制内存占用。
 */
object DragBitmapCache {
    private val lru = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(uri: String): Bitmap? = lru.get(uri)

    fun put(uri: String, bitmap: Bitmap) {
        if (lru.get(uri) == null) lru.put(uri, bitmap)
    }
}

/**
 * 在 IO 线程采样解码 ≤400px 的软位图（拖影用，不占大内存），并写入缓存。
 * 主线程零 I/O、零解码，避免拖拽启动时掉帧。
 */
suspend fun decodeDragBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 400) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (bitmap != null) DragBitmapCache.put(uri.toString(), bitmap)
        bitmap
    } catch (_: Exception) {
        null
    }
}

/**
 * 长按图片 → 立即发起系统级跨应用拖拽（无主线程 I/O）。
 *
 * 说明：vivo 的"超级拖拽/超级拖放"是系统功能，对原生 ImageView 自动生效；
 * Compose 应用没有 ImageView，系统无法自动识别图片。这里改用标准 Android
 * 拖拽通道（startDragAndDrop + 图片 URI + 拖影）主动发起拖拽，
 * OriginOS 的原子岛 / 分屏拖放会接管该通道，效果等同超级拖拽。
 *
 * @param initialBitmap 缓存的拖影位图；为空时先以灰色占位拖影立即启动，
 *                      解码完成后可调用 [PhotoDragShadow.setBitmap] 无缝换入。
 */
fun startPhotoDrag(
    view: View,
    context: Context,
    photo: PhotoEntity,
    initialBitmap: Bitmap?,
): PhotoDragShadow {
    val uri = Uri.parse(photo.uri)
    // 主数据项：图片 URI（拖入微信/便签/原子岛时传送原图引用，不复制文件）
    val clip = ClipData.newUri(context.contentResolver, "照片", uri)
    // 附加文本项：兼容仅支持文本的目标应用
    clip.addItem(ClipData.Item(uri.toString()))
    val shadow = PhotoDragShadow(initialBitmap, context.resources.displayMetrics.density)
    view.startDragAndDrop(
        clip,
        shadow,
        null,
        View.DRAG_FLAG_GLOBAL or View.DRAG_FLAG_GLOBAL_URI_READ,
    )
    return shadow
}

/**
 * 拖影：圆角照片缩略图，中心跟随手指。
 * 位图可延迟换入（setBitmap），换入后按比例适配当前拖影框并居中绘制。
 */
class PhotoDragShadow(
    initial: Bitmap?,
    private val density: Float,
) : View.DragShadowBuilder() {

    private val shadowSizePx = (180 * density).toInt()
    private val placeholderPx = (150 * density).toInt()
    private val radiusPx = (16 * density).toInt()

    @Volatile
    private var bitmap: Bitmap? = initial

    private var drawW = 0
    private var drawH = 0

    /** 按当前拖影框比例适配的位图（缓存，避免每帧缩放） */
    private var fitted: Bitmap? = null
    private var fittedSource: Bitmap? = null

    /** 解码完成后换入真实图片（线程安全，下一次绘制生效） */
    fun setBitmap(b: Bitmap) {
        bitmap = b
    }

    override fun onProvideShadowMetrics(size: Point, touchPoint: Point) {
        val b = bitmap
        if (b == null) {
            drawW = placeholderPx
            drawH = placeholderPx
        } else {
            val scale = shadowSizePx.toFloat() / maxOf(b.width, b.height)
            drawW = (b.width * scale).toInt().coerceAtLeast(1)
            drawH = (b.height * scale).toInt().coerceAtLeast(1)
        }
        size.set(drawW, drawH)
        // 阴影中心跟随手指，接近 vivo 超级拖拽"内容浮起"的体验
        touchPoint.set(drawW / 2, drawH / 2)
    }

    override fun onDrawShadow(canvas: Canvas) {
        val b = bitmap
        if (b == null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF8E8E93.toInt() }
            canvas.drawRoundRect(
                RectF(0f, 0f, drawW.toFloat(), drawH.toFloat()),
                radiusPx.toFloat(), radiusPx.toFloat(), paint,
            )
            return
        }
        if (fitted == null || fittedSource !== b) {
            fittedSource = b
            // 等比适配当前拖影框
            val scale = minOf(drawW / b.width.toFloat(), drawH / b.height.toFloat())
            val w = maxOf(1, (b.width * scale).toInt())
            val h = maxOf(1, (b.height * scale).toInt())
            fitted = Bitmap.createScaledBitmap(b, w, h, true)
        }
        val f = fitted ?: return
        val left = (drawW - f.width) / 2f
        val top = (drawH - f.height) / 2f
        val rect = RectF(left, top, left + f.width, top + f.height)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(f, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, radiusPx.toFloat(), radiusPx.toFloat(), paint)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2 * density
            color = 0x33FFFFFF.toInt()
        }
        canvas.drawRoundRect(rect, radiusPx.toFloat(), radiusPx.toFloat(), border)
    }
}
