package helium314.keyboard.latin.inputlogic

import java.nio.ByteBuffer
import kotlin.math.pow
import kotlin.math.ln1p

/** Read-only on the predictor worker. Keep only the packed data and offsets in memory. */
internal class ModeloMX(bytes: ByteArray, private val register: Register? = null,
                        private val dialog: ModeloMX? = null, private val dialogOnly: Boolean = false) {
    // A separate calibration for prefixes resembling Spanish information requests.
    class Register(lines: List<String>) {
        val weights = lines.first().split('\t').map { it.toDouble() }
        private val signals = lines.drop(1).associate {
            val (word, weight) = it.split('\t')
            word to weight.toDouble()
        }
        init {
            require(weights.size == 11 && weights.all { it.isFinite() })
            require(signals.values.all { it.isFinite() })
        }
        fun applies(tokens: List<String>) = tokens.distinct().sumOf { signals[it] ?: 0.0 } >= 1.5
    }

    private val data = ByteBuffer.wrap(bytes)
    private val tables: List<Table>
    private fun length() = data.short.toInt() and 65535
    private fun skipString() {
        val size = length()
        data.position(data.position() + size)
    }
    private fun word(): String {
        val size = length()
        val start = data.position()
        data.position(start + size)
        return String(data.array(), start, size, Charsets.UTF_8)
    }
    init {
        require(data.int == (if (dialogOnly) 0x4d583034 else 0x4d583032))
        tables = List(if (dialogOnly) 1 else 2) { Table() }
        require(!data.hasRemaining())
    }

    private inner class Table {
        val weight = data.float.toDouble()
        val offsets = IntArray(data.int.also { require(it in 0..200000) }) {
            val start = data.position()
            skipString()
            repeat(data.get().toInt()) {
                skipString()
                data.int
            }
            start
        }
        fun find(key: String): Boolean {
            var low = 0
            var high = offsets.lastIndex
            while (low <= high) {
                val mid = (low + high) ushr 1
                data.position(offsets[mid])
                val cmp = word().compareTo(key)
                if (cmp == 0) return true
                if (cmp < 0) low = mid + 1 else high = mid - 1
            }
            return false
        }
        fun add(tokens: List<String>, scores: MutableMap<String, Double>, calibration: List<Double>?, offset: Int) {
            val extra = linkedMapOf<String, Double>()
            for (n in 1..minOf(3, tokens.size)) {
                if (!find(tokens.takeLast(n).joinToString(" "))) continue
                val counts = List(data.get().toInt()) { word() to data.int }
                val total = counts.sumOf { it.second }
                if (calibration != null) {
                    for ((w, c) in counts) {
                        val signal = ln1p(100.0 * c / (total + 30))
                        scores[w] = (scores[w] ?: 0.0) + calibration[offset + n - 1] * signal
                    }
                    continue
                }
                val scale = when (n) { 1 -> 0.23; 2 -> 0.85; else -> 1.0 }
                val a = scale * total / (total + 30)
                extra.replaceAll { _, value -> value * (1 - a) }
                for ((w, c) in counts) extra[w] = (extra[w] ?: 0.0) + a * c / total
            }
            for ((w, value) in extra) scores[w] = (scores[w] ?: 0.0) + weight * value
        }
    }

    fun rank(tokens: List<String>, neural: Array<String>): List<String> {
        val scores = linkedMapOf<String, Double>()
        val calibration = register?.takeIf { it.applies(tokens) }?.weights
        neural.take(5).forEachIndexed { i, word ->
            scores[word] = calibration?.get(i) ?: (i + 1.0).pow(-1.25)
        }
        tables.forEachIndexed { i, table -> table.add(tokens, scores, calibration, 5 + 3 * i) }
        // Preserve the first MX3 choice and its dedicated question model.
        if (calibration == null && dialog != null && scores.isNotEmpty()) {
            val first = scores.maxBy { it.value }.key
            dialog.tables.single().add(tokens, scores, null, 0)
            scores[first] = Double.POSITIVE_INFINITY
        }
        return scores.keys.sortedByDescending { scores.getValue(it) }
    }
}
