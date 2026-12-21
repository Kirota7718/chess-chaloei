package com.example.chesshelper

import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.max

class Geo(val l: Int, val t: Int, val s: Int) { val sq: Float get() = s / 8f }

object Vision {
    private fun R(p: Int) = (p shr 16) and 255
    private fun G(p: Int) = (p shr 8) and 255
    private fun B(p: Int) = p and 255

    private fun run(ok: BooleanArray): IntArray? {
        var bs = -1; var be = -1; var s = -1; var last = -1
        for (i in ok.indices) {
            if (ok[i]) { if (s < 0) s = i; last = i }
            else if (s >= 0 && i - last > 3) { if (last - s > be - bs) { bs = s; be = last }; s = -1 }
        }
        if (s >= 0 && last - s > be - bs) { bs = s; be = last }
        return if (be < 0) null else intArrayOf(bs, be)
    }

    /** หากระดานหมากรุก (ช่องสีครีมสลับสีดำ) */
    fun findBoard(px: IntArray, w: Int, h: Int): Geo? {
        val ok = BooleanArray(h)
        for (y in 0 until h) {
            var l = 0; var d = 0; var n = 0; var x = 0
            while (x < w) {
                val p = px[y * w + x]; val r = R(p); val g = G(p); val b = B(p)
                if (r > 205 && g > 190 && b > 150) l++ else if (r < 45 && g < 45 && b < 45) d++
                n++; x += 4
            }
            val lf = l.toFloat() / n; val df = d.toFloat() / n
            ok[y] = lf > .1f && df > .1f && lf + df > .4f
        }
        val rr = run(ok) ?: return null
        val t = rr[0]; val bt = rr[1]
        val ok2 = BooleanArray(w)
        for (x in 0 until w) {
            var l = 0; var d = 0; var n = 0; var y = t
            while (y <= bt) {
                val p = px[y * w + x]; val r = R(p); val g = G(p); val b = B(p)
                if (r > 205 && g > 190 && b > 150) l++ else if (r < 45 && g < 45 && b < 45) d++
                n++; y += 2
            }
            val lf = l.toFloat() / n; val df = d.toFloat() / n
            ok2[x] = lf > .1f && df > .1f && lf + df > .4f
        }
        val cc = run(ok2) ?: return null
        val size = cc[1] - cc[0] + 1
        if (size < .55f * w || abs((bt - t + 1) - size) > .15f * size) return null
        return Geo(cc[0], bt - size + 1, size)
    }

    private fun btn(p: Int): Boolean {
        val r = R(p); val g = G(p); val b = B(p)
        return (g > 100 && r < 80 && b < 60) || (b > 100 && b - g > 25 && r < 50)
    }

    /** หาปุ่มสีเขียว/ฟ้าบนหน้าเมนู */
    fun buttons(px: IntArray, w: Int, h: Int): List<RectF> {
        val out = mutableListOf<IntArray>()
        for (x in intArrayOf((.75f * w).toInt(), (.25f * w).toInt())) {
            var y = 0
            while (y < h) {
                if (btn(px[y * w + x])) {
                    val y0 = y
                    while (y < h && btn(px[y * w + x])) y++
                    val y1 = y - 1
                    if (y1 - y0 > .035f * h && out.none { it[0] < y1 && y0 < it[1] }) out.add(intArrayOf(y0, y1))
                }
                y++
            }
        }
        return out.sortedBy { it[0] }.map { v ->
            val y0 = v[0]; val y1 = v[1]; val ym = y0 + (.15f * (y1 - y0)).toInt()
            var xl = w / 2; var miss = 0; var x = w / 2
            while (x >= 0 && miss < 70) { if (btn(px[ym * w + x])) { xl = x; miss = 0 } else miss++; x-- }
            var xr = w / 2; miss = 0; x = w / 2
            while (x < w && miss < 70) { if (btn(px[ym * w + x])) { xr = x; miss = 0 } else miss++; x++ }
            RectF(xl.toFloat(), y0.toFloat(), xr.toFloat(), y1.toFloat())
        }
    }

    private fun red(p: Int) = R(p) - G(p) > 70 && R(p) - B(p) > 70

    /** ช่อง (แถว*8+คอลัมน์ ตามหน้าจอ) ที่ภาพเปลี่ยนไประหว่างสองเฟรม ไม่นับสีแดงของเครื่องหมายเรา */
    fun changed(a: IntArray, b: IntArray, w: Int, g: Geo): BooleanArray {
        val res = BooleanArray(64); val sq = g.sq
        for (row in 0..7) for (col in 0..7) {
            val x0 = (g.l + col * sq + .12f * sq).toInt(); val x1 = (g.l + col * sq + .88f * sq).toInt()
            val y0 = (g.t + row * sq + .38f * sq).toInt(); val y1 = (g.t + row * sq + .95f * sq).toInt()
            var n = 0; var c = 0; var y = y0
            while (y < y1) {
                var x = x0
                while (x < x1) {
                    val p = a[y * w + x]; val q = b[y * w + x]
                    if (!red(p) && !red(q)) {
                        n++
                        val d = max(abs(R(p) - R(q)), max(abs(G(p) - G(q)), abs(B(p) - B(q))))
                        if (d > 50) c++
                    }
                    x += 2
                }
                y += 2
            }
            res[row * 8 + col] = n > 0 && c.toFloat() / n > .12f
        }
        return res
    }

    /** ฝ่ายขาวอยู่ด้านล่างของจอไหม (ดูความสว่างของสองแถวบน/ล่าง) */
    fun whiteBottom(px: IntArray, w: Int, g: Geo): Boolean {
        val sq = g.sq
        fun lum(r0: Int, r1: Int): Long {
            var s = 0L; var y = (g.t + r0 * sq).toInt()
            while (y < (g.t + r1 * sq).toInt()) {
                var x = g.l
                while (x < g.l + g.s) { val p = px[y * w + x]; s += R(p) + G(p) + B(p); x += 3 }
                y += 3
            }
            return s
        }
        return lum(6, 8) > lum(0, 2)
    }
}
