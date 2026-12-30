package helium314.keyboard.latin.inputlogic

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.ln1p
import kotlin.math.sqrt

/** Conditional ranker for the five neural suggestions and the two MX6.1 tables. */
internal class OrdenMX6(stream: InputStream) {
    private val coefficients: FloatArray
    private val frequency: Map<String, Float>

    init {
        val input = DataInputStream(stream.buffered())
        require(input.readInt() == 0x4d583652)
        coefficients = FloatArray(31) { input.readFloat().also { require(it.isFinite()) } }
        frequency = buildMap {
            repeat(input.readInt().also { require(it in 1..4096) }) {
                put(input.readUTF(), input.readFloat().also { require(it.isFinite()) })
            }
        }
        require(input.read() == -1)
    }

    fun rank(tokens: List<String>, raw: Array<String>, base: List<String>, prior: List<String>,
             scores: Map<String, Int>, pooled: Map<String, Int>, chat: Map<String, Int>): List<String> {
        val old = base.take(3)
        val candidates = (prior.take(3) + raw.take(5) + old + prior.drop(3)).distinct().take(32)
        val values = candidates.mapIndexed { index, word ->
            val x = FloatArray(31)
            if (index < 3) x[index] = 1f
            val original = old.indexOf(word)
            if (original >= 0) x[3 + original] = 1f
            val neural = raw.indexOf(word)
            if (neural in 0..4) {
                x[6 + neural] = 1f
                x[18] = 1f
            }
            x[21] = sqrt((pooled[word] ?: 0) / 40000.0).toFloat()
            x[22] = sqrt((chat[word] ?: 0) / 50000.0).toFloat()
            x[23] = frequency[word] ?: 0f
            x[24] = minOf(10, word.length) / 10f
            if (word.length >= 4) x[25] = 1f
            if (word in tokens) x[26] = 1f
            if (word == tokens.last()) x[27] = 1f
            if (word in pooled) x[28] = 1f
            if (word in chat) x[29] = 1f
            x[30] = ln1p((scores[word] ?: 0) / 10000.0).toFloat()
            var value = 0f
            for (i in x.indices) value += x[i] * coefficients[i]
            word to value
        }
        return (values.sortedByDescending { it.second }.take(3).map { it.first } + prior.take(3) + base).distinct()
    }
}
