package helium314.keyboard.latin.inputlogic

import java.nio.ByteBuffer
import kotlin.math.ln1p
import kotlin.math.tanh

/** Serialized on the predictor worker. Only offsets and packed counts are retained. */
internal class ContextoMX6(bytes: ByteArray) {
    private val data = ByteBuffer.wrap(bytes)
    private fun floats(n: Int) = FloatArray(n) { data.float.also { require(it.isFinite()) } }
    private fun length() = data.short.toInt() and 65535
    private fun skip() {
        val size = length()
        data.position(data.position() + size)
    }
    private fun word(): String {
        val size = length()
        val start = data.position()
        data.position(start + size)
        return String(data.array(), start, size, Charsets.UTF_8)
    }

    init { require(data.int == 0x4d583036 && data.int == 8) }
    private val linear = floats(26)
    private val weights = floats(26 * 8)
    private val bias = floats(8)
    private val out = floats(8)
    private val indexes = List(2) {
        IntArray(data.int.also { require(it in 1..200000) }) {
            val start = data.position()
            skip()
            repeat(data.get().toInt().also { require(it in 1..6) }) {
                skip()
                require(data.int > 0)
            }
            start
        }
    }
    init { require(!data.hasRemaining()) }

    private fun find(index: IntArray, key: String): Boolean {
        var lo = 0
        var hi = index.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            data.position(index[mid])
            val cmp = word().compareTo(key)
            if (cmp == 0) return true
            if (cmp < 0) lo = mid + 1 else hi = mid - 1
        }
        return false
    }

    private fun score(x: FloatArray): Float {
        var value = 0f
        val hidden = bias.copyOf()
        for (k in x.indices) {
            if (x[k] == 0f) continue
            value += linear[k] * x[k]
            for (i in hidden.indices) hidden[i] += weights[k * 8 + i] * x[k]
        }
        for (i in hidden.indices) value += out[i] * tanh(hidden[i])
        return value
    }

    fun rank(tokens: List<String>, raw: Array<String>, base: List<String>): List<String> {
        if (base.size < 3) return base
        val features = linkedMapOf<String, FloatArray>()
        fun feature(w: String) = features.getOrPut(w) { FloatArray(26) }
        base.take(6).forEachIndexed { i,w -> feature(w)[i] = 1f }
        raw.take(5).forEachIndexed { i,w -> feature(w)[6+i] = 1f }
        for ((source,index) in indexes.withIndex()) {
            for (n in 1..minOf(3,tokens.size)) {
                if (!find(index,tokens.takeLast(n).joinToString(" "))) continue
                val counts = List(data.get().toInt()) { word() to data.int }
                val total = counts.sumOf { it.second }
                val offset = 11 + 2 * (3 * source + n - 1)
                for ((w,c) in counts) {
                    val x = feature(w)
                    x[offset] = (.2 * ln1p(c.toDouble())).toFloat()
                    x[offset+1] = (.3 * ln1p(100.0 * c / (total + 20))).toFloat()
                }
            }
        }
        val scores = linkedMapOf<String, Float>()
        for ((w,x) in features) {
            val incumbent = x[0] + x[1] + x[2] > 0f
            // Require at least a two-word match before displacing a visible candidate.
            if (!incumbent && x[14]+x[16]+x[20]+x[22] == 0f) continue
            x[23] = minOf(w.length,10) * .1f
            if (w.length >= 4) x[24] = 1f
            if (w in tokens) x[25] = 1f
            scores[w] = score(x) + if (incumbent) .6f else 0f
        }
        return (scores.keys.sortedByDescending { scores.getValue(it) } + base).distinct()
    }
}
