package com.example.chesshelper

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.PointF
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.view.WindowManager

class CaptureService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var overlay: OverlayView
    private var proj: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private val th = HandlerThread("cap").apply { start() }
    private val h by lazy { Handler(th.looper) }
    private var w = 0
    private var sh = 0

    private var state: St? = null
    private var geo: Geo? = null
    private var myWhite = true
    private var flip = false
    private var stable: IntArray? = null
    private var prev: IntArray? = null
    private var lastPx: IntArray? = null
    private var missing = 0
    private var ignoreUntil = 0L

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i == null || i.action == "stop") { stopSelf(); return START_NOT_STICKY }
        val stopPi = PendingIntent.getService(this, 0, Intent(this, CaptureService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("cap", "ผู้ช่วยหมากรุก", NotificationManager.IMPORTANCE_LOW))
        @Suppress("DEPRECATION")
        val n = Notification.Builder(this, "cap").setContentTitle("ผู้ช่วยหมากรุกกำลังทำงาน")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .addAction(Notification.Action.Builder(0, "หยุด", stopPi).build()).build()
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)

        @Suppress("DEPRECATION")
        val data = i.getParcelableExtra<Intent>("data") ?: return START_NOT_STICKY
        proj = getSystemService(MediaProjectionManager::class.java).getMediaProjection(i.getIntExtra("code", 0), data)
        proj!!.registerCallback(object : MediaProjection.Callback() { override fun onStop() { stopSelf() } }, h)

        wm = getSystemService(WindowManager::class.java)
        val b = wm.currentWindowMetrics.bounds; w = b.width(); sh = b.height()
        reader = ImageReader.newInstance(w, sh, PixelFormat.RGBA_8888, 2)
        vd = proj!!.createVirtualDisplay("cap", w, sh, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader!!.surface, null, h)

        overlay = OverlayView(this)
        val lp = WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT)
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        wm.addView(overlay, lp)

        overlay.toast("เชื่อมต่อแอปแล้ว")
        ignoreUntil = System.currentTimeMillis() + 2300
        h.postDelayed({ overlay.toast(null) }, 2000)
        h.postDelayed(tick, 500)
        return START_NOT_STICKY
    }

    private val tick = object : Runnable {
        override fun run() { try { step() } catch (e: Throwable) { }; h.postDelayed(this, 350) }
    }

    private fun grab(): IntArray? {
        val img = reader!!.acquireLatestImage() ?: return null
        img.use {
            val pl = it.planes[0]
            val bmp = Bitmap.createBitmap(pl.rowStride / pl.pixelStride, sh, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(pl.buffer)
            val px = IntArray(w * sh)
            bmp.getPixels(px, 0, w, 0, 0, w, sh); bmp.recycle()
            return px
        }
    }

    private fun clearHint() = overlay.set(emptyList(), null, null, 0f)

    private fun step() {
        val cur = grab() ?: lastPx ?: return
        lastPx = cur
        val now = System.currentTimeMillis()
        val g = Vision.findBoard(cur, w, sh)
        if (g == null) {                       // หน้าเมนู: ตีกรอบแดงรอบปุ่ม
            if (++missing >= 6) { state = null; stable = null; prev = null }
            overlay.set(Vision.buttons(cur, w, sh), null, null, 0f)
            return
        }
        missing = 0; geo = g
        if (state == null) { newGame(cur, g); return }

        val st = prev?.let { p -> Vision.changed(p, cur, w, g).none { it } } ?: false
        prev = cur
        if (!st || now < ignoreUntil) return
        val o0 = Vision.changed(stable!!, cur, w, g)
        val n = o0.count { it }
        if (n >= 12) { newGame(cur, g); return }   // เริ่มเกมใหม่/รีสตาร์ท
        if (n < 2) return
        val o = if (flip) BooleanArray(64) { o0[63 - it] } else o0
        val m = infer(state!!, o) ?: return
        state = Chess.apply(state!!, m); stable = cur
        afterMove()
    }

    private fun newGame(cur: IntArray, g: Geo) {
        state = Chess.start(); stable = cur; prev = cur
        myWhite = Vision.whiteBottom(cur, w, g); flip = !myWhite
        afterMove()
    }

    private fun afterMove() {
        val s = state ?: return
        clearHint()
        if (s.w != myWhite) return
        Thread {
            val m = Chess.best(s, 2500)
            h.post { if (state === s && m != null) showHint(m) }
        }.start()
    }

    private fun pt(i: Int): PointF {
        val g = geo!!
        val r = if (flip) 7 - (i shr 3) else i shr 3
        val c = if (flip) 7 - (i and 7) else i and 7
        return PointF(g.l + (c + .5f) * g.sq, g.t + (r + .5f) * g.sq)
    }

    private fun showHint(m: Mv) {
        val g = geo ?: return
        val a = pt(m.f); a.y += g.sq * .12f
        overlay.set(emptyList(), a, pt(m.t), g.sq)
    }

    /** หาตาเดินที่ตรงกับช่องที่ภาพเปลี่ยน */
    private fun infer(s: St, o: BooleanArray): Mv? {
        var best: Mv? = null; var bs = -99.0; var tie = false
        for (m in Chess.legal(s)) {
            val t = Chess.touched(s, m)
            if (t.any { !o[it] }) continue
            val extra = o.indices.count { o[it] && it !in t }
            val sc = t.size - 0.5 * extra
            if (sc > bs + 1e-9) { bs = sc; best = m; tie = false } else if (abs(sc - bs) < 1e-9) tie = true
        }
        return if (best != null && !tie && bs >= 1.0) best else null
    }
    private fun abs(d: Double) = if (d < 0) -d else d

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        try { wm.removeView(overlay) } catch (e: Throwable) { }
        vd?.release(); reader?.close(); proj?.stop(); th.quitSafely()
        super.onDestroy()
    }
}
