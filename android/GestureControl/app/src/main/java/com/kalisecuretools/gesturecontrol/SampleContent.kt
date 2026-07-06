package com.kalisecuretools.gesturecontrol

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/**
 * Generates a large, procedurally-drawn image with a labeled grid so pan/zoom gestures
 * have something obvious to demonstrate on, without needing to bundle a binary asset.
 */
object SampleContent {

    fun generateBitmap(width: Int = 3000, height: Int = 3000, cell: Int = 250): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.parseColor("#0D47A1"))

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = cell / 6f
        }
        val shades = intArrayOf(
            Color.parseColor("#0D47A1"),
            Color.parseColor("#1565C0"),
            Color.parseColor("#1976D2"),
            Color.parseColor("#1E88E5"),
        )

        var row = 0
        var y = 0
        while (y < height) {
            var col = 0
            var x = 0
            while (x < width) {
                fillPaint.color = shades[(row + col) % shades.size]
                canvas.drawRect(
                    x.toFloat(), y.toFloat(),
                    (x + cell - 4).toFloat(), (y + cell - 4).toFloat(),
                    fillPaint
                )
                canvas.drawText("$col,$row", x + 12f, y + cell - 20f, textPaint)
                x += cell
                col++
            }
            y += cell
            row++
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 90f
        }
        canvas.drawText("Pan & zoom with your hand", 60f, 120f, titlePaint)

        return bitmap
    }
}
