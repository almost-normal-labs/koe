package helium314.keyboard.latin.inputlogic

import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo as Info
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.utils.RevertedCorrectionHistory
import java.text.Normalizer

internal fun spanishWord(word: String) = word.isNotEmpty() &&
    word.all { it.lowercaseChar() in "abcdefghijklmnopqrstuvwxyzáéíóúüñ" } &&
    (word.drop(1).none(Char::isUpperCase) || word.all(Char::isUpperCase))

private fun fold(word: String) = Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD)
    .filter(Char::isLetter)

internal fun sameCase(word: String, original: String) = when {
    original.length > 1 && original.all(Char::isUpperCase) -> word.uppercase()
    original.firstOrNull()?.isUpperCase() == true -> word.lowercase().replaceFirstChar(Char::uppercaseChar)
    else -> word.lowercase()
}

internal fun Info.protectedWord() = kind == Info.KIND_WHITELIST || kind == Info.KIND_SHORTCUT ||
    mSourceDict.mDictType == Dictionary.TYPE_USER || !spanishWord(mWord) || isEmoji

internal fun closeWord(a: String, b: String): Boolean {
    val x = fold(a)
    val y = fold(b)
    if (x == y) return true
    if (minOf(x.length, y.length) < 3) return false
    val i = x.commonPrefixWith(y).length
    return when (x.length - y.length) {
        0 -> x.drop(i + 1) == y.drop(i + 1)
        1 -> x.drop(i + 1) == y.drop(i)
        -1 -> x.drop(i) == y.drop(i + 1)
        else -> false
    }
}

internal class NeuralAutocorrect(
    private val scorer: NeuralScorer,
    private val contextTokens: List<String>,
    private val reverted: (String, String) -> Boolean = RevertedCorrectionHistory::isRecentlyReverted
) {
    // Only a verified winner may bypass LatinIME's veto for a valid typed word.
    fun rerankTypingCandidates(typed: String, typedInfo: Info?, candidates: MutableList<Info>,
                               valid: (String) -> Boolean): Boolean {
        if (contextTokens.isEmpty() || candidates.size < 2 || !spanishWord(typed) ||
            typedInfo?.protectedWord() == true || candidates.first().protectedWord()) return false
        val top = candidates.first().mScore
        val pool = candidates.takeWhile { !it.protectedWord() }.filterIndexed { i, c ->
            !typed.equals(c.mWord, true) && (fold(typed) == fold(c.mWord) ||
                i < 5 && c.mScore >= top * .72f && closeWord(typed, c.mWord)) &&
                !reverted(typed, c.mWord)
        }
        if (pool.isEmpty()) return false
        val scores = scorer.scoreCandidatesCached(contextTokens,
            listOf(typed.lowercase()) + pool.map { it.mWord.lowercase() }) ?: return false
        if (scores.size != pool.size + 1) return false
        val finite = pool.indices.filter { scores[it + 1].isFinite() }
        val accent = finite.filter { fold(typed) == fold(pool[it].mWord) &&
            scores[0].isFinite() && scores[it + 1] - scores[0] >= 1.25f &&
            valid(pool[it].mWord.lowercase()) }.maxByOrNull { scores[it + 1] }
        var confident = accent != null
        var blended = top
        val winner = if (accent != null) pool[accent] else {
            if (pool.first() !== candidates.first() || !scores[1].isFinite() || top <= 0) return false
            fun combined(i: Int) = pool[i].mScore +
                top * .065f * (scores[i + 1] - scores[1]).coerceIn(-4f, 4f)
            val best = finite.filter { fold(typed) != fold(pool[it].mWord) }.maxByOrNull(::combined)
                ?: return false
            if (combined(best) < top || !valid(pool[best].mWord.lowercase())) return false
            // Require a stronger margin than for accents, and comparable touch evidence.
            confident = typedInfo != null && scores[0].isFinite() && scores[best + 1] - scores[0] >= 3f &&
                pool[best].mScore >= typedInfo.mScore * .85f && typed.length >= 4
            if (!confident && best == 0) return false
            blended = combined(best).toInt()
            pool[best]
        }
        candidates.remove(winner)
        candidates.add(0, Info(sameCase(winner.mWord, typed), winner.mPrevWordsContext,
            if (confident) Info.MAX_SCORE else blended, winner.mKindAndFlags, winner.mSourceDict,
            winner.mIndexOfTouchPointOfSecondWord, winner.mAutoCommitFirstWordConfidence))
        return confident
    }

    fun rerankSwipeCandidates(candidates: List<Pair<String, Float>>): List<Pair<String, Float>> {
        if (contextTokens.isEmpty() || candidates.size < 2) return candidates
        val lm = scorer.scoreCandidatesCached(contextTokens, candidates.map { it.first.lowercase() }) ?: return candidates
        return candidates.mapIndexed { i, pair ->
            val score = lm.getOrNull(i)
            if (score == null || !score.isFinite() || !spanishWord(pair.first)) pair
            else pair.first to pair.second + .35f * score
        }.sortedByDescending { it.second }
    }

    fun injectPrefixCompletions(typed: String, candidates: MutableList<Info>, correcting: Boolean,
                                source: Dictionary, valid: (String) -> Boolean) {
        if (typed.length < 3 || !spanishWord(typed) || contextTokens.isEmpty() ||
            candidates.firstOrNull()?.protectedWord() == true) return
        var index = if (correcting) 1 else 0
        if (candidates.getOrNull(index)?.protectedWord() == true) return
        for ((w, _) in scorer.completePrefixCached(contextTokens, typed.lowercase(), 4)) {
            if (w.length <= typed.length || !spanishWord(w) || !fold(w).startsWith(fold(typed)) ||
                candidates.any { it.mWord.equals(w, true) } || !valid(w) || reverted(typed, w)) continue
            candidates.add(index++, Info(sameCase(w, typed), "", 1, Info.KIND_COMPLETION, source,
                Info.NOT_AN_INDEX, Info.NOT_A_CONFIDENCE))
            if (index >= (if (correcting) 3 else 2)) break
        }
    }
}
