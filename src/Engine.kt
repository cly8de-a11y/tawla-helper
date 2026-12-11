package com.tawla.helper

// Backgammon move engine.
// Arrays have 26 slots in "my frame":
//   index 1..24 = points (1 = my home-most point, 24 = my farthest point)
//   index 25    = checkers on the bar
//   index 0     = checkers borne off
// The opponent's checkers use the same frame: o[p] = opponent checkers on point p.

class Seq(val used: Int, val m: IntArray, val o: IntArray, val steps: List<IntArray>)

class Choice(val score: Double, val steps: List<IntArray>, val m: IntArray, val o: IntArray)

object Bg {
    private val PRIME = doubleArrayOf(0.0, 0.0, 1.5, 4.0, 8.0, 13.0, 19.0)
    private val HOME = doubleArrayOf(0.0, 0.2, 0.6, 1.2, 2.0, 2.5, 2.0)

    // the 21 distinct rolls and their probabilities
    private val rollA = IntArray(21)
    private val rollB = IntArray(21)
    private val rollP = DoubleArray(21)

    init {
        var k = 0
        for (a in 1..6) {
            for (b in a..6) {
                rollA[k] = a
                rollB[k] = b
                rollP[k] = if (a == b) 1.0 / 36.0 else 2.0 / 36.0
                k++
            }
        }
    }

    // Same position seen from the other player's side: point q <-> 25 - q.
    fun frame(a: IntArray): IntArray {
        val b = IntArray(26)
        for (q in 1..24) b[q] = a[25 - q]
        b[25] = a[25]
        b[0] = a[0]
        return b
    }

    // Target point for moving one checker from s with die d, or -1 if illegal. 0 = bear off.
    fun canMove(m: IntArray, o: IntArray, s: Int, d: Int): Int {
        if (m[s] <= 0) return -1
        if (s == 25) {
            val t = 25 - d
            return if (o[t] < 2) t else -1
        }
        if (m[25] > 0) return -1
        val t = s - d
        if (t >= 1) return if (o[t] < 2) t else -1
        // bearing off: every checker must be in the home board (points 1..6)
        for (p in 7..24) {
            if (m[p] > 0) return -1
        }
        if (t == 0) return 0
        // a higher die may bear off only if no checker sits above s
        for (p in (s + 1)..6) {
            if (m[p] > 0) return -1
        }
        return 0
    }

    fun applyStep(m: IntArray, o: IntArray, s: Int, t: Int) {
        m[s] = m[s] - 1
        m[t] = m[t] + 1
        if (t >= 1 && t <= 24 && o[t] == 1) {
            o[t] = 0
            o[25] = o[25] + 1
        }
    }

    private fun sequences(m: IntArray, o: IntArray, rem: IntArray, steps: ArrayList<IntArray>, out: ArrayList<Seq>) {
        var moved = false
        for (i in rem.indices) {
            if (i > 0 && rem[i - 1] == rem[i]) continue
            val d = rem[i]
            for (s in 25 downTo 1) {
                if (m[s] <= 0) continue
                val t = canMove(m, o, s, d)
                if (t < 0) continue
                moved = true
                val m2 = m.copyOf()
                val o2 = o.copyOf()
                applyStep(m2, o2, s, t)
                val rest = IntArray(rem.size - 1)
                var k = 0
                for (j in rem.indices) {
                    if (j != i) {
                        rest[k] = rem[j]
                        k++
                    }
                }
                steps.add(intArrayOf(s, t, d))
                sequences(m2, o2, rest, steps, out)
                steps.removeAt(steps.size - 1)
            }
        }
        if (!moved) {
            out.add(Seq(steps.size, m.copyOf(), o.copyOf(), ArrayList(steps)))
        }
    }

    // All legal final positions for a roll (standard maximum-dice rules applied).
    fun outcomes(m: IntArray, o: IntArray, d1: Int, d2: Int): List<Seq> {
        val dice = if (d1 == d2) intArrayOf(d1, d1, d1, d1) else intArrayOf(d1, d2)
        val all = ArrayList<Seq>()
        sequences(m, o, dice, ArrayList<IntArray>(), all)
        if (all.isEmpty()) return all
        var top = 0
        for (q in all) {
            if (q.used > top) top = q.used
        }
        var seqs: List<Seq> = all.filter { it.used == top }
        if (top == 1 && d1 != d2) {
            val hi = if (d1 > d2) d1 else d2
            val higher = seqs.filter { it.steps[0][2] == hi }
            if (higher.isNotEmpty()) seqs = higher
        }
        val seen = HashSet<String>()
        val res = ArrayList<Seq>()
        for (q in seqs) {
            val key = q.m.joinToString(",") + "|" + q.o.joinToString(",")
            if (seen.add(key)) res.add(q)
        }
        return res
    }

    fun pips(a: IntArray): Int {
        var s = 0
        for (p in 0..25) s += p * a[p]
        return s
    }

    // Expected pips lost to the opponent's hits on my blots (one ply, all 21 rolls).
    fun hitLoss(m: IntArray, o: IntArray): Double {
        var anyBlot = false
        for (p in 1..24) {
            if (m[p] == 1) anyBlot = true
        }
        if (!anyBlot) return 0.0
        val oppM = frame(o)
        val oppO = frame(m)
        var total = 0.0
        for (k in 0 until 21) {
            val outs = outcomes(oppM, oppO, rollA[k], rollB[k])
            var best = 0.0
            for (q in outs) {
                val mine = frame(q.o)
                var loss = 0.0
                for (p in 1..24) {
                    if (m[p] == 1 && mine[p] == 0) loss += (25 - p).toDouble() + 2.0
                }
                if (loss > best) best = loss
            }
            total += rollP[k] * best
        }
        return total
    }

    fun evaluate(m: IntArray, o: IntArray): Double {
        var s = (pips(frame(o)) - pips(m)).toDouble()
        for (p in 1..6) {
            if (m[p] >= 2) s += HOME[p]
        }
        for (p in 7..12) {
            if (m[p] >= 2) s += 1.0
        }
        var run = 0
        var best = 0
        for (p in 1..24) {
            if (m[p] >= 2) {
                run++
                if (run > best) best = run
            } else {
                run = 0
            }
        }
        s += PRIME[if (best > 6) 6 else best]
        for (p in 19..24) {
            if (m[p] >= 2) s += 1.5
        }
        for (p in 1..24) {
            if (m[p] >= 4) s -= (m[p] - 3).toDouble()
        }
        s -= (m[1] + m[2]).toDouble()
        s -= 15.0 * m[25].toDouble()
        s += 15.0 * o[25].toDouble()
        s += 2.0 * m[0].toDouble()
        for (p in 1..24) {
            if (o[p] == 1) s += 0.3 * p
        }
        s -= hitLoss(m, o)
        return s
    }

    fun best(m: IntArray, o: IntArray, d1: Int, d2: Int, top: Int): List<Choice> {
        val res = ArrayList<Choice>()
        for (q in outcomes(m, o, d1, d2)) {
            res.add(Choice(evaluate(q.m, q.o), q.steps, q.m, q.o))
        }
        res.sortByDescending { it.score }
        return if (res.size > top) res.subList(0, top) else res
    }

    // A roll as the list of moves it gives: a double is four moves.
    fun rollDice(d1: Int, d2: Int): IntArray {
        return if (d1 == d2) intArrayOf(d1, d1, d1, d1) else intArrayOf(d1, d2)
    }

    // All legal results for the dice still to play (max-dice rule applied).
    fun outcomesFor(m: IntArray, o: IntArray, dice: IntArray): List<Seq> {
        val all = ArrayList<Seq>()
        sequences(m, o, dice, ArrayList<IntArray>(), all)
        if (all.isEmpty()) return all
        var top = 0
        for (q in all) {
            if (q.used > top) top = q.used
        }
        var seqs: List<Seq> = all.filter { it.used == top }
        if (top == 1 && dice.size == 2 && dice[0] != dice[1]) {
            val hi = if (dice[0] > dice[1]) dice[0] else dice[1]
            val higher = seqs.filter { it.steps[0][2] == hi }
            if (higher.isNotEmpty()) seqs = higher
        }
        val seen = HashSet<String>()
        val res = ArrayList<Seq>()
        for (q in seqs) {
            val key = q.m.joinToString(",") + "|" + q.o.joinToString(",")
            if (seen.add(key)) res.add(q)
        }
        return res
    }

    // Best turns for the dice still to play, from the board as it is now.
    fun bestFor(m: IntArray, o: IntArray, dice: IntArray, top: Int): List<Choice> {
        val res = ArrayList<Choice>()
        for (q in outcomesFor(m, o, dice)) {
            res.add(Choice(evaluate(q.m, q.o), q.steps, q.m, q.o))
        }
        res.sortByDescending { it.score }
        return if (res.size > top) res.subList(0, top) else res
    }

    // Which dice of the roll are still to play: the board now (cm, co) must be reachable from the
    // board where the roll started (m0, o0) by legal moves of that roll. Null if it is not.
    fun remainingDice(m0: IntArray, o0: IntArray, dice: IntArray, cm: IntArray, co: IntArray): IntArray? {
        val found = ArrayList<IntArray>()
        matchPath(m0, o0, dice, cm, co, found)
        if (found.isEmpty()) return null
        var best = found[0]
        for (r in found) {
            if (r.size < best.size) best = r
        }
        return best
    }

    private fun matchPath(m: IntArray, o: IntArray, rem: IntArray, cm: IntArray, co: IntArray, found: ArrayList<IntArray>) {
        if (sameOnBoard(m, cm) && sameOnBoard(o, co)) found.add(rem)
        for (i in rem.indices) {
            if (i > 0 && rem[i - 1] == rem[i]) continue
            val d = rem[i]
            for (s in 25 downTo 1) {
                if (m[s] <= 0) continue
                val t = canMove(m, o, s, d)
                if (t < 0) continue
                val m2 = m.copyOf()
                val o2 = o.copyOf()
                applyStep(m2, o2, s, t)
                val rest = IntArray(rem.size - 1)
                var k = 0
                for (j in rem.indices) {
                    if (j != i) {
                        rest[k] = rem[j]
                        k++
                    }
                }
                matchPath(m2, o2, rest, cm, co, found)
            }
        }
    }

    // Same checkers on points 1..24 (the bar and the bear-off are not read from the screen).
    private fun sameOnBoard(a: IntArray, b: IntArray): Boolean {
        for (p in 1..24) {
            if (a[p] != b[p]) return false
        }
        return true
    }

    // Backgammon notation, e.g. "13/11" ; bar = "bar", bear off = "off".
    fun stepText(s: Int, t: Int): String {
        val a = if (s == 25) "bar" else s.toString()
        val b = if (t == 0) "off" else t.toString()
        return a + "/" + b
    }

    fun movesText(steps: List<IntArray>): String {
        val sb = StringBuilder()
        for (st in steps) {
            if (sb.isNotEmpty()) sb.append("  ")
            sb.append(stepText(st[0], st[1]))
        }
        return sb.toString()
    }
}
