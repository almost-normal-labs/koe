package helium314.keyboard.latin.inputlogic

import java.nio.ByteBuffer

/** MX6 conversational extension. Access is serialized on the prediction worker. */
internal class MensajesMX6(bytes: ByteArray, private val order: OrdenMX6? = null) {
    private val data = ByteBuffer.wrap(bytes)
    private fun unsigned() = data.short.toInt() and 65535
    init { require(data.int == 0x4d583643) }
    private val vocab = List(data.int.also { require(it in 1..65535) }) {
        val length = unsigned().also { require(it in 1..128) }
        String(ByteArray(length).also { data.get(it) }, Charsets.UTF_8)
    }
    private val offsets = List(2) {
        var previous = Long.MIN_VALUE
        IntArray(data.int.also { require(it in 1..500000) }) {
            val start = data.position()
            val key = data.long
            require(key > previous)
            previous = key
            repeat(data.get().toInt().also { require(it in 1..6) }) {
                require(unsigned() < vocab.size && unsigned() in 1..60000)
            }
            start
        }
    }
    init { require(!data.hasRemaining()) }

    private fun lookup(table: IntArray, key: Long, dest: MutableMap<String, Int>) {
        var lo = 0
        var hi = table.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            data.position(table[mid])
            val value = data.long
            if (value == key) {
                repeat(data.get().toInt()) {
                    val word = vocab[unsigned()]
                    dest[word] = maxOf(dest[word] ?: 0, unsigned())
                }
                return
            }
            if (value < key) lo = mid + 1 else hi = mid - 1
        }
    }

    fun rank(tokens: List<String>, base: List<String>, raw: Array<String> = emptyArray()): List<String> {
        if (tokens.size < 2 || base.size < 3) return base
        val pooled = linkedMapOf<String, Int>()
        val chat = linkedMapOf<String, Int>()
        for (n in 1..minOf(tokens.size, 5)) {
            var hash = 1469598103934665603L
            for (ch in tokens.takeLast(n).joinToString(" ")) {
                hash = (hash xor ch.code.toLong()) * 1099511628211L
            }
            if (n in 2..4) lookup(offsets[0], hash, pooled)
            lookup(offsets[1], hash, chat)
        }
        if (order == null && pooled.isEmpty() && chat.isEmpty()) return base
        val scores = linkedMapOf(base[0] to 10000, base[1] to 6200, base[2] to 4300)
        for (table in listOf(pooled, chat)) {
            for ((word, score) in table) scores[word] = (scores[word] ?: 0) + score
        }
        val prior = scores.keys.sortedByDescending { scores.getValue(it) }
        if (order != null && raw.size >= 5) return order.rank(tokens, raw, base, prior, scores, pooled, chat)
        return (prior.take(3) + base).distinct()
    }
}
