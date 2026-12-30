package helium314.keyboard.latin.inputlogic

internal data class PendingWord(val contextBefore: List<String>, val typedWord: String,
    val committedWord: String, val alternatives: List<String>, val separator: String)

// All state and editor callbacks are confined to the IME thread.
internal class RetrospectiveCorrector(
    private val scorer: NeuralScorer,
    private val valid: (String) -> Boolean,
    private val reverted: (String, String) -> Boolean,
    private val record: (String, String) -> Unit,
    private val replace: (String, String, String, Int) -> Boolean
) {
    private var pending: PendingWord? = null
    private var generation = 0L
    private var undo: (() -> Boolean)? = null

    fun clear() {
        pending = null
        onNewInput()
    }

    fun onNewInput() {
        generation++
        undo = null
    }

    fun undo(): Boolean {
        val action = undo
        clear()
        return action?.invoke() == true
    }

    fun commit(word: PendingWord, cursorAfterSeparator: Int) {
        onNewInput()
        val ticket = generation
        val prev = pending
        pending = word
        if (prev == null || prev.alternatives.isEmpty()) return
        val options = listOf(prev.committedWord.lowercase()) + prev.alternatives.take(3).map { it.lowercase() }
        scorer.requestRetrospectiveScore(prev.contextBefore, options, word.committedWord.lowercase()) { scores ->
            if (ticket != generation || scores == null || scores.size != options.size ||
                !scores[0].isFinite()) return@requestRetrospectiveScore
            val best = (1 until options.size).filter { scores[it].isFinite() }
                .maxByOrNull { scores[it] } ?: return@requestRetrospectiveScore
            val alt = sameCase(options[best], prev.committedWord)
            if (scores[best] - scores[0] < 1.8f || !valid(options[best]) ||
                reverted(prev.committedWord, alt) || reverted(prev.typedWord, alt)) return@requestRetrospectiveScore
            val suffix = prev.separator + word.committedWord + word.separator
            if (!replace(prev.committedWord, alt, suffix, cursorAfterSeparator)) return@requestRetrospectiveScore
            pending = word.copy(contextBefore = (prev.contextBefore + options[best]).takeLast(12))
            undo = {
                replace(alt, prev.committedWord, suffix, cursorAfterSeparator + alt.length - prev.committedWord.length)
                    .also { if (it) record(prev.committedWord, alt) }
            }
        }
    }
}
