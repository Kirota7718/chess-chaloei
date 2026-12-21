package com.example.chesshelper

import kotlin.math.abs

/** b: 64 ช่อง เริ่มจาก a8 ('.' = ว่าง, ตัวใหญ่ = ขาว) */
class St(val b: CharArray, val w: Boolean, val c: String, val ep: Int)
class Mv(val f: Int, val t: Int)

object Chess {
    private val KN = arrayOf(intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(-1, 2), intArrayOf(-2, 1), intArrayOf(1, -2), intArrayOf(2, -1), intArrayOf(-1, -2), intArrayOf(-2, -1))
    private val KG = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1), intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
    private val DG = KG.sliceArray(4..7)
    private val OR = KG.sliceArray(0..3)
    private val CB = intArrayOf(0, 1, 2, 3, 3, 2, 1, 0)
    private val VAL = mapOf('p' to 100, 'n' to 320, 'b' to 330, 'r' to 500, 'q' to 900, 'k' to 0)

    fun start(): St {
        val b = CharArray(64); var i = 0
        for (ch in "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR") {
            if (ch == '/') continue
            if (ch.isDigit()) repeat(ch - '0') { b[i++] = '.' } else b[i++] = ch
        }
        return St(b, true, "KQkq", -1)
    }

    private fun at(b: CharArray, r: Int, c: Int): Char = if (r in 0..7 && c in 0..7) b[r * 8 + c] else '#'

    private fun att(b: CharArray, sq: Int, byW: Boolean): Boolean {
        val r = sq shr 3; val c = sq and 7
        val pr = r + (if (byW) 1 else -1)
        for (dc in intArrayOf(-1, 1)) if (at(b, pr, c + dc) == (if (byW) 'P' else 'p')) return true
        for (d in KN) if (at(b, r + d[0], c + d[1]) == (if (byW) 'N' else 'n')) return true
        for (d in KG) if (at(b, r + d[0], c + d[1]) == (if (byW) 'K' else 'k')) return true
        for ((dirs, pc) in listOf(DG to 'b', OR to 'r')) for (d in dirs) {
            var rr = r + d[0]; var cc = c + d[1]
            while (at(b, rr, cc) == '.') { rr += d[0]; cc += d[1] }
            val p = at(b, rr, cc)
            if (p != '#' && p != '.' && p.isUpperCase() == byW && (p.lowercaseChar() == pc || p.lowercaseChar() == 'q')) return true
        }
        return false
    }

    private fun gen(s: St): MutableList<Mv> {
        val m = mutableListOf<Mv>(); val b = s.b; val w = s.w
        for (i in 0..63) {
            val p = b[i]
            if (p == '.' || p.isUpperCase() != w) continue
            val r = i shr 3; val c = i and 7; val t = p.lowercaseChar()
            if (t == 'p') {
                val d = if (w) -8 else 8
                if (b[i + d] == '.') {
                    m.add(Mv(i, i + d))
                    if (r == (if (w) 6 else 1) && b[i + 2 * d] == '.') m.add(Mv(i, i + 2 * d))
                }
                for (dc in intArrayOf(-1, 1)) {
                    val nc = c + dc
                    if (nc < 0 || nc > 7) continue
                    val q = i + d + dc
                    if ((b[q] != '.' && b[q].isUpperCase() != w) || q == s.ep) m.add(Mv(i, q))
                }
            } else {
                val sl = t == 'b' || t == 'r' || t == 'q'
                val dirs = when (t) { 'n' -> KN; 'b' -> DG; 'r' -> OR; else -> KG }
                for (d in dirs) {
                    var rr = r + d[0]; var cc = c + d[1]
                    while (rr in 0..7 && cc in 0..7) {
                        val q = rr * 8 + cc
                        if (b[q] != '.') { if (b[q].isUpperCase() != w) m.add(Mv(i, q)); break }
                        m.add(Mv(i, q))
                        if (!sl) break
                        rr += d[0]; cc += d[1]
                    }
                }
                if (t == 'k') {
                    val h = if (w) 60 else 4; val K = if (w) 'K' else 'k'; val Q = if (w) 'Q' else 'q'
                    if (i == h && !att(b, h, !w)) {
                        if (s.c.indexOf(K) >= 0 && b[h + 1] == '.' && b[h + 2] == '.' && !att(b, h + 1, !w) && !att(b, h + 2, !w)) m.add(Mv(h, h + 2))
                        if (s.c.indexOf(Q) >= 0 && b[h - 1] == '.' && b[h - 2] == '.' && b[h - 3] == '.' && !att(b, h - 1, !w) && !att(b, h - 2, !w)) m.add(Mv(h, h - 2))
                    }
                }
            }
        }
        return m
    }

    fun apply(s: St, m: Mv): St {
        val b = s.b.copyOf(); val p = b[m.f]; b[m.t] = p; b[m.f] = '.'
        var ep = -1; var c = s.c
        if (p == 'P' || p == 'p') {
            if (m.t == s.ep && (m.t - m.f) % 8 != 0) b[m.t + (if (p == 'P') 8 else -8)] = '.'
            if (abs(m.t - m.f) == 16) ep = (m.f + m.t) / 2
            if (m.t < 8 || m.t > 55) b[m.t] = if (p == 'P') 'Q' else 'q'
        }
        if ((p == 'K' || p == 'k') && abs(m.t - m.f) == 2) {
            val rf = if (m.t > m.f) m.t + 1 else m.t - 2; val rt = (m.t + m.f) / 2
            b[rt] = b[rf]; b[rf] = '.'
        }
        for (x in intArrayOf(m.f, m.t)) when (x) {
            60 -> c = c.replace("K", "").replace("Q", "")
            4 -> c = c.replace("k", "").replace("q", "")
            63 -> c = c.replace("K", ""); 56 -> c = c.replace("Q", "")
            7 -> c = c.replace("k", ""); 0 -> c = c.replace("q", "")
        }
        return St(b, !s.w, c, ep)
    }

    fun inCheck(s: St): Boolean { val k = s.b.indexOf(if (s.w) 'K' else 'k'); return k >= 0 && att(s.b, k, !s.w) }

    fun legal(s: St): List<Mv> = gen(s).filter { m ->
        val n = apply(s, m); val k = n.b.indexOf(if (s.w) 'K' else 'k'); k >= 0 && !att(n.b, k, n.w)
    }

    /** ช่องที่ภาพจะเปลี่ยนเมื่อเดินตานี้ */
    fun touched(s: St, m: Mv): List<Int> {
        val l = mutableListOf(m.f, m.t); val p = s.b[m.f]
        if ((p == 'P' || p == 'p') && m.t == s.ep && (m.t - m.f) % 8 != 0) l.add(m.t + (if (p == 'P') 8 else -8))
        if ((p == 'K' || p == 'k') && abs(m.t - m.f) == 2) { l.add(if (m.t > m.f) m.t + 1 else m.t - 2); l.add((m.t + m.f) / 2) }
        return l
    }

    private fun ev(b: CharArray): Int {
        var v = 0
        for (i in 0..63) {
            val p = b[i]; if (p == '.') continue
            val w = p.isUpperCase(); val t = p.lowercaseChar(); val r = i shr 3; val c = i and 7
            var x = VAL[t]!!
            when (t) {
                'p' -> x += (if (w) 6 - r else r - 1) * 6 + CB[c] * 2
                'n', 'b' -> x += (CB[r] + CB[c]) * 5
                'q' -> x += CB[r] + CB[c]
            }
            v += if (w) x else -x
        }
        return v
    }

    private class Timeout : Exception()
    private var end = 0L
    private var nodes = 0

    private fun order(s: St, ms: List<Mv>) = ms.sortedByDescending {
        val v = s.b[it.t]
        if (v == '.') 0 else VAL[v.lowercaseChar()]!! * 10 - VAL[s.b[it.f].lowercaseChar()]!! / 10
    }

    private fun stand(s: St) = (if (s.w) 1 else -1) * ev(s.b)

    private fun q(s: St, a0: Int, beta: Int, d: Int): Int {
        val sp = stand(s)
        if (sp >= beta) return beta
        var a = maxOf(a0, sp)
        if (d == 0) return a
        for (m in order(s, legal(s).filter { s.b[it.t] != '.' })) {
            val v = -q(apply(s, m), -beta, -a, d - 1)
            if (v >= beta) return beta
            if (v > a) a = v
        }
        return a
    }

    private fun search(s: St, d: Int, a0: Int, beta: Int): Int {
        if ((++nodes and 1023) == 0 && System.currentTimeMillis() > end) throw Timeout()
        val ms = legal(s)
        if (ms.isEmpty()) return if (inCheck(s)) -99999 - d else 0
        if (d == 0) return q(s, a0, beta, 3)
        var a = a0
        for (m in order(s, ms)) {
            val v = -search(apply(s, m), d - 1, -beta, -a)
            if (v >= beta) return beta
            if (v > a) a = v
        }
        return a
    }

    /** หาตาเดินที่ดีที่สุด ภายในเวลา ms มิลลิวินาที (ค่อย ๆ มองลึกขึ้น) */
    fun best(s: St, ms: Long): Mv? {
        end = System.currentTimeMillis() + ms; nodes = 0
        var list = order(s, legal(s))
        if (list.isEmpty()) return null
        var best = list[0]
        for (d in 1..6) {
            try {
                var bm: Mv? = null; var a = -1_000_000
                for (m in list) {
                    val v = -search(apply(s, m), d - 1, -1_000_000, -a)
                    if (bm == null || v > a) { a = v; bm = m }
                }
                best = bm!!
                list = listOf(best) + list.filter { it !== best }
                if (a > 90000) break
            } catch (e: Timeout) { break }
        }
        return best
    }
}
