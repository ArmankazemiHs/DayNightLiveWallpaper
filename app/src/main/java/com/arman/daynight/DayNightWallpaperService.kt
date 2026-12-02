package com.arman.daynight

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.os.Handler
import android.os.Looper
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

class DayNightWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = DayNightEngine()

    private inner class DayNightEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var visible = false
        private var width = 1
        private var height = 1

        private val drawTask = object : Runnable {
            override fun run() {
                drawFrame()
                if (visible) handler.postDelayed(this, 33L)
            }
        }

        override fun onSurfaceChanged(
            holder: SurfaceHolder,
            format: Int,
            w: Int,
            h: Int
        ) {
            super.onSurfaceChanged(holder, format, w, h)
            width = w.coerceAtLeast(1)
            height = h.coerceAtLeast(1)
            drawFrame()
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            handler.removeCallbacks(drawTask)
            if (visible) handler.post(drawTask)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            handler.removeCallbacks(drawTask)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawTask)
            super.onDestroy()
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) renderScene(canvas)
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas)
            }
        }

        private fun renderScene(canvas: Canvas) {
            val hour = currentHour()
            val night = nightAmount(hour)
            val top = blend(Color.rgb(30, 48, 92), Color.rgb(5, 10, 31), night)
            val bottom = blend(Color.rgb(255, 174, 112), Color.rgb(18, 27, 59), night)

            paint.shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                top, bottom, Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null

            val daylight = 1f - night
            val sunProgress = ((hour - 6f) / 12f).coerceIn(0f, 1f)
            val sunX = width * (0.12f + 0.76f * sunProgress)
            val sunY = height * (0.58f - 0.40f * sin(sunProgress * Math.PI).toFloat())

            if (daylight > 0.08f) {
                paint.color = Color.argb((255 * daylight).toInt(), 255, 220, 150)
                canvas.drawCircle(sunX, sunY, width * 0.065f, paint)
            }

            if (night > 0.08f) {
                val moonX = width * (0.12f + 0.76f * ((hour + 12f) % 24f) / 24f)
                val moonY = height * 0.25f
                paint.color = Color.argb((245 * night).toInt(), 235, 239, 255)
                canvas.drawCircle(moonX, moonY, width * 0.045f, paint)
                paint.color = Color.argb((220 * night).toInt(), 15, 23, 48)
                canvas.drawCircle(moonX + width * 0.018f, moonY - height * 0.012f, width * 0.04f, paint)
            }

            // Simple distant hills for the first installable prototype.
            paint.color = blend(Color.rgb(68, 91, 105), Color.rgb(10, 17, 39), night)
            val hill = android.graphics.Path().apply {
                moveTo(0f, height * 0.78f)
                cubicTo(width * 0.22f, height * 0.62f, width * 0.30f, height * 0.88f, width * 0.52f, height * 0.73f)
                cubicTo(width * 0.72f, height * 0.58f, width * 0.82f, height * 0.86f, width.toFloat(), height * 0.68f)
                lineTo(width.toFloat(), height.toFloat())
                lineTo(0f, height.toFloat())
                close()
            }
            canvas.drawPath(hill, paint)

            if (night > 0.35f) drawStars(canvas, hour)
        }

        private fun drawStars(canvas: Canvas, hour: Float) {
            val alpha = (190 * nightAmount(hour)).toInt().coerceIn(0, 190)
            paint.color = Color.argb(alpha, 255, 255, 255)
            for (i in 0 until 55) {
                val x = ((i * 97 + 31) % 997) / 997f * width
                val y = ((i * 193 + 17) % 613) / 613f * height * 0.62f
                val radius = if (i % 5 == 0) 2.2f else 1.2f
                canvas.drawCircle(x, y, radius, paint)
            }
        }

        private fun currentHour(): Float {
            val now = Calendar.getInstance()
            return now.get(Calendar.HOUR_OF_DAY) +
                now.get(Calendar.MINUTE) / 60f +
                now.get(Calendar.SECOND) / 3600f
        }

        private fun nightAmount(hour: Float): Float {
            // Night is strongest from 21:00 through 05:00.
            val daylight = ((cos((hour - 12f) * Math.PI / 12.0) + 1.0) / 2.0).toFloat()
            return (1f - daylight).coerceIn(0f, 1f)
        }

        private fun blend(a: Int, b: Int, amount: Float): Int {
            val t = amount.coerceIn(0f, 1f)
            val ar = Color.red(a); val ag = Color.green(a); val ab = Color.blue(a)
            val br = Color.red(b); val bg = Color.green(b); val bb = Color.blue(b)
            return Color.rgb(
                (ar + (br - ar) * t).toInt(),
                (ag + (bg - ag) * t).toInt(),
                (ab + (bb - ab) * t).toInt()
            )
        }
    }
}
