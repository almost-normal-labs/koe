package helium314.keyboard.latin.inputlogic

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.exp
import kotlin.math.tanh

/** Position-specific embeddings, one tanh layer and a full softmax. Worker thread only. */
internal class ConversacionMX5(stream: InputStream) {
    private val vocab: List<String>
    private val ids: Map<String, Int>
    private val width: Int
    private val embeddings: FloatArray
    private val output: FloatArray
    private val bias: FloatArray
    private val pairs: IntArray

    init {
        val input = DataInputStream(stream.buffered())
        require(input.readInt() == 0x4d583035)
        val size = input.readInt().also { require(it in 2..2048) }
        width = input.readInt().also { require(it in 1..128) }
        vocab = List(size) { input.readUTF() }
        ids = vocab.withIndex().associate { it.value to it.index }
        fun floats(count: Int) = FloatArray(count) { input.readFloat().also { require(it.isFinite()) } }
        embeddings = floats(size * 4 * width)
        output = floats(size * width)
        bias = floats(size)
        pairs = IntArray(input.readInt().also { require(it in 1..100000) }) { input.readInt() }
        require(input.read() == -1)
    }

    fun merge(tokens: List<String>, base: List<String>): List<String> {
        if (tokens.size < 2) return base
        val last = ids[tokens.last()] ?: return base
        val previous = ids[tokens[tokens.lastIndex - 1]] ?: return base
        if (pairs.binarySearch(previous * vocab.size + last) < 0) return base
        val hidden = FloatArray(width)
        for (j in 0 until minOf(tokens.size, 4)) {
            val id = ids[tokens[tokens.lastIndex - j]] ?: continue
            val start = ((3 - j) * vocab.size + id) * width
            for (i in hidden.indices) hidden[i] += embeddings[start + i]
        }
        for (i in hidden.indices) hidden[i] = tanh(hidden[i])
        val logits = bias.copyOf()
        var best = 1
        for (id in 1 until vocab.size) {
            var value = logits[id]
            for (i in hidden.indices) value += hidden[i] * output[id * width + i]
            logits[id] = value
            if (value > logits[best]) best = id
        }
        val mass = logits.sumOf { exp((it - logits[best]).toDouble()) }
        if (mass > 18.0) return base
        val second = (1 until vocab.size).filter { it != best }.maxBy { logits[it] }
        val confident = mass < 2.5
        val first = if (confident) listOf(vocab[best]) + base.take(1)
                    else base.take(1) + vocab[best]
        val third = if (exp((logits[second] - logits[best]).toDouble()) / mass > .17)
            listOf(vocab[second]) else emptyList()
        return (first + third + base).distinct()
    }
}

/** Only the active editor session. A conflicting completion restarts the counter. */
internal class MemoriaMX5 {
    private val entries = linkedMapOf<Pair<String, String>, Pair<String, Int>>()
    @Synchronized fun record(a: String, b: String, word: String) {
        if (listOf(a,b,word).any { it.length !in 1..32 || !it.all(Char::isLetter) }) return
        val key = a.lowercase() to b.lowercase()
        val old = entries.remove(key)
        entries[key] = word to (if (old?.first == word) 2 else 1)
        if (entries.size > 96) entries.remove(entries.keys.first())
    }
    @Synchronized fun lookup(tokens: List<String>): String? {
        if (tokens.size < 2) return null
        return entries[tokens[tokens.lastIndex - 1] to tokens.last()]?.takeIf { it.second >= 2 }?.first
    }
    @Synchronized fun clear() = entries.clear()
}
