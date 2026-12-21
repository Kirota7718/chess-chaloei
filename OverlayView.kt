package com.example.chesshelper

import android.content.Context
import android.graphics.*
import android.view.View

class OverlayView(c: Context) : View(c) {
    @Volatile private var rects: List<RectF> = emptyList()
    @Volatile private var from: PointF? = null
    @Volatile private var to: PointF? = null
    @Volatile private var sq = 0f
    @Volatile private var msg: String? = null
    private val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF1E1E.toInt(); style = Paint.Style.STROKE; strokeWidth = 7f }
    private val star = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFF1E1E.toInt(); textAlign = Paint.Align.CENTER; isFakeBoldText = true
        setShadowLayer(4f, 2f, 2f, 0x99000000.toInt())
    }
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC000000.toInt() }
    private val tx = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; textSize = 56f }

    fun set(r: List<RectF>, f: PointF?, t: PointF?, s: Float) { rects = r; from = f; to = t; sq = s; postInvalidate() }
    fun toast(s: String?) { msg = s; postInvalidate() }

    override fun onDraw(c: Canvas) {
        for (r in rects) { val b = RectF(r); b.inset(-6f, -6f); c.drawRoundRect(b, 24f, 24f, red) }
        from?.let { c.drawCircle(it.x, it.y, sq * .36f, red) }
        to?.let { star.textSize = sq * 1.3f; c.drawText("*", it.x, it.y + sq * 1.3f * .55f, star) }
        msg?.let {
            val w = tx.measureText(it); val cx = width / 2f; val cy = height / 2f
            c.drawRoundRect(cx - w / 2 - 60, cy - 90, cx + w / 2 + 60, cy + 50, 40f, 40f, bg)
            c.drawText(it, cx, cy + 20, tx)
        }
    }
}
