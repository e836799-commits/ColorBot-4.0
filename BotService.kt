package com.example.colorbot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt
import kotlin.random.Random

class BotService : AccessibilityService() {

    companion object {
        @Volatile var instance: BotService? = null

        // Posiciones como fracción de la pantalla (estimadas de la captura 1080x2340).
        // Hay que calibrarlas en tu móvil: ver README.
        const val LEFT_X = 0.264f
        const val LEFT_Y = 0.454f
        const val RIGHT_X = 0.736f
        const val RIGHT_Y = 0.454f
        const val HUE_Y = 0.7265f
        const val HUE_X0 = 0.088f
        const val HUE_X1 = 0.912f
        const val LIGHT_Y = 0.823f
        const val LIGHT_X0 = 0.088f
        const val LIGHT_X1 = 0.912f

        const val THRESHOLD = 25.0   // distancia RGB para considerar acierto
        const val GAME_MS = 60_000L  // duración de la partida
        const val TAG = "ColorBot"
    }

    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var running = false
    private var score = 0

    override fun onServiceConnected() {
        instance = this
        Log.i(TAG, "Servicio conectado")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() { stopBot() }

    override fun onDestroy() {
        instance = null
        stopBot()
        super.onDestroy()
    }

    fun startBot() {
        if (running) return
        running = true
        score = 0
        worker.execute { runBot() }
    }

    fun stopBot() { running = false }

    private fun runBot() {
        val start = System.currentTimeMillis()
        var hv = Random.nextDouble()   // 0..1 (tono)
        var lv = 0.5                   // 0..1 (brillo)
        var s = 0.12
        var sl = 0.08
        var best = evalAt(hv, lv)

        while (running && System.currentTimeMillis() - start < GAME_MS) {
            if (best < THRESHOLD) {
                score++
                Log.i(TAG, "Acierto $score")
                best = evalAt(hv, lv)   // ya hay color objetivo nuevo
                continue
            }

            var improved = false
            val moves = listOf(s to 0.0, -s to 0.0, 0.0 to sl, 0.0 to -sl)
            for ((dh, dl) in moves) {
                if (!running) break
                val nh = ((hv + dh) % 1.0 + 1.0) % 1.0
                val nl = (lv + dl).coerceIn(0.05, 0.95)
                val e = evalAt(nh, nl)
                if (e < best) {
                    best = e; hv = nh; lv = nl; improved = true
                    break
                }
            }

            if (!improved) {
                // Restaurar la posición buena (los taps son absolutos)
                evalAt(hv, lv)
                s *= 0.6; sl *= 0.6
                if (s < 0.005) {
                    s = 0.12; sl = 0.08
                    hv = Random.nextDouble(); lv = Random.nextDouble()
                    best = evalAt(hv, lv)
                }
            }
        }
        Log.i(TAG, "Fin. Aciertos: $score")
        running = false
    }

    // Pone los deslizadores en (hv, lv), lee los colores y devuelve la distancia
    private fun evalAt(hv: Double, lv: Double): Double {
        val w = resources.displayMetrics.widthPixels.toFloat()
        val h = resources.displayMetrics.heightPixels.toFloat()
        tap(lerp(HUE_X0, HUE_X1, hv.toFloat()) * w, HUE_Y * h)
        tap(lerp(LIGHT_X0, LIGHT_X1, lv.toFloat()) * w, LIGHT_Y * h)
        Thread.sleep(120)
        val shot = screenshot() ?: return Double.MAX_VALUE
        val mine = sample(shot, LEFT_X, LEFT_Y)
        val target = sample(shot, RIGHT_X, RIGHT_Y)
        shot.recycle()
        return dist(mine, target)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun tap(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y); lineTo(x + 1f, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 50))
            .build()
        val done = CompletableFuture<Boolean>()
        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) { done.complete(true) }
            override fun onCancelled(g: GestureDescription?) { done.complete(false) }
        }, null)
        try { done.get(1, TimeUnit.SECONDS) } catch (_: Exception) {}
    }

    private fun screenshot(): Bitmap? {
        val result = CompletableFuture<Bitmap?>()
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(r: ScreenshotResult) {
                val buf = r.hardwareBuffer
                val bmp = Bitmap.wrapHardwareBuffer(buf, r.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
                buf.close()
                result.complete(bmp)
            }
            override fun onFailure(code: Int) { result.complete(null) }
        })
        return try { result.get(3, TimeUnit.SECONDS) } catch (_: Exception) { null }
    }

    // Media de una pequeña zona alrededor del punto (fracciones de pantalla)
    private fun sample(bmp: Bitmap, fx: Float, fy: Float): IntArray {
        val cx = (fx * bmp.width).toInt()
        val cy = (fy * bmp.height).toInt()
        var r = 0; var g = 0; var b = 0; var n = 0
        for (dx in -6..6 step 3) for (dy in -6..6 step 3) {
            val px = bmp.getPixel(
                (cx + dx).coerceIn(0, bmp.width - 1),
                (cy + dy).coerceIn(0, bmp.height - 1)
            )
            r += Color.red(px); g += Color.green(px); b += Color.blue(px); n++
        }
        return intArrayOf(r / n, g / n, b / n)
    }

    private fun dist(a: IntArray, b: IntArray): Double {
        val dr = (a[0] - b[0]).toDouble()
        val dg = (a[1] - b[1]).toDouble()
        val db = (a[2] - b[2]).toDouble()
        return sqrt(dr * dr + dg * dg + db * db)
    }
}
