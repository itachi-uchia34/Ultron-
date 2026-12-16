package com.ultron.ai

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.View
import kotlin.random.Random

class MatrixRainView(context: Context) : View(context) {

    private val glyphs = "01アイウエオカキクケコサシスセソタチツテトナニヌネノULTRON<>#$/".toCharArray()
    private val fontSize = 32f
    private var columns = 0
    private var drops = IntArray(0)

    private val bgFadePaint = Paint().apply {
        color = Color.argb(38, 7, 7, 10)
    }

    private val glyphPaint = Paint().apply {
        color = Color.argb(135, 255, 42, 85)
        textSize = fontSize
        typeface = Typeface.MONOSPACE
    }

    private val headPaint = Paint().apply {
        color = Color.argb(210, 255, 190, 205)
        textSize = fontSize
        typeface = Typeface.MONOSPACE
    }

    private val handler = Handler(Looper.getMainLooper())
    private val frameRunnable = object : Runnable {
        override fun run() {
            invalidate()
            handler.postDelayed(this, 42L)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            columns = (w / fontSize).toInt().coerceAtLeast(1)
            drops = IntArray(columns) { Random.nextInt(0, (h / fontSize).toInt().coerceAtLeast(1)) }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.removeCallbacks(frameRunnable)
        handler.post(frameRunnable)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(frameRunnable)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (columns == 0 || drops.isEmpty()) return

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgFadePaint)

        for (i in 0 until columns) {
            val char = glyphs[Random.nextInt(glyphs.size)]
            val x = i * fontSize
            val y = drops[i] * fontSize

            canvas.drawText(char.toString(), x, y, headPaint)
            if (drops[i] > 1) {
                val prevChar = glyphs[Random.nextInt(glyphs.size)]
                canvas.drawText(prevChar.toString(), x, y - fontSize, glyphPaint)
            }

            if (y > height && Random.nextFloat() > 0.975f) {
                drops[i] = 0
            } else {
                drops[i]++
            }
        }
    }
}
