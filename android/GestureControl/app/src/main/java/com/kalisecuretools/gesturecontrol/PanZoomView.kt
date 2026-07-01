package com.kalisecuretools.gesturecontrol

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * Displays a bitmap that is panned/zoomed entirely through [panBy] and [zoomBy] calls
 * driven by hand gestures - it deliberately ignores touch input.
 */
class PanZoomView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var bitmap: Bitmap? = null
    private val matrix = Matrix()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val mappedBounds = RectF()
    private var minScale = 1f
    private var maxScale = 8f

    init {
        isClickable = false
        isFocusable = false
    }

    fun setImageBitmap(bmp: Bitmap) {
        bitmap = bmp
        if (width > 0 && height > 0) {
            resetTransform()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (bitmap != null) {
            resetTransform()
        }
    }

    private fun resetTransform() {
        val bmp = bitmap ?: return
        matrix.reset()
        val scale = min(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
        minScale = scale
        maxScale = scale * 10f
        val dx = (width - bmp.width * scale) / 2f
        val dy = (height - bmp.height * scale) / 2f
        matrix.postScale(scale, scale)
        matrix.postTranslate(dx, dy)
        invalidate()
    }

    /** Pan by a fraction of the view's width/height, e.g. from normalized hand movement. */
    fun panBy(dxFractionOfWidth: Float, dyFractionOfHeight: Float) {
        if (bitmap == null) return
        matrix.postTranslate(dxFractionOfWidth * width, dyFractionOfHeight * height)
        clampTranslation()
        invalidate()
    }

    /** Multiply the current scale by [factor], anchored at ([focusX], [focusY]) in view pixels. */
    fun zoomBy(factor: Float, focusX: Float = width / 2f, focusY: Float = height / 2f) {
        if (bitmap == null) return
        val values = FloatArray(9)
        matrix.getValues(values)
        val currentScale = values[Matrix.MSCALE_X]
        val targetScale = (currentScale * factor).coerceIn(minScale, maxScale)
        if (currentScale == 0f) return
        val appliedFactor = targetScale / currentScale
        matrix.postScale(appliedFactor, appliedFactor, focusX, focusY)
        clampTranslation()
        invalidate()
    }

    private fun clampTranslation() {
        val bmp = bitmap ?: return
        mappedBounds.set(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat())
        matrix.mapRect(mappedBounds)

        var dx = 0f
        var dy = 0f

        if (mappedBounds.width() <= width) {
            dx = (width - mappedBounds.width()) / 2f - mappedBounds.left
        } else if (mappedBounds.left > 0) {
            dx = -mappedBounds.left
        } else if (mappedBounds.right < width) {
            dx = width - mappedBounds.right
        }

        if (mappedBounds.height() <= height) {
            dy = (height - mappedBounds.height()) / 2f - mappedBounds.top
        } else if (mappedBounds.top > 0) {
            dy = -mappedBounds.top
        } else if (mappedBounds.bottom < height) {
            dy = height - mappedBounds.bottom
        }

        matrix.postTranslate(dx, dy)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        bitmap?.let { canvas.drawBitmap(it, matrix, paint) }
    }
}
