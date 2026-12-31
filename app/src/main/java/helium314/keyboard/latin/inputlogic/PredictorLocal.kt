package helium314.keyboard.latin.inputlogic

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.TouchOffsetTracker
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.SuggestedWords
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.SettingsValues
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

internal data class SpatialCandidate(val word: String, val jointScore: Float, val flags: Int) {
    val isSplit get() = flags and 1 != 0
    val isAccentOnly get() = flags and 2 != 0
    val hasEdits get() = flags and 4 != 0
}

internal data class SpatialDecodeResult(val autoCommit: Boolean, val margin: Float,
    val candidates: List<SpatialCandidate>)

internal data class AccidentalSpaceMerge(val replacement: String, val margin: Float)

internal fun parseSpatial(rows: Array<String>): SpatialDecodeResult? {
    val header = rows.firstOrNull()?.split('\t') ?: return null
    if (header.size != 2 || header[0] !in listOf("0", "1")) return null
    val margin = header[1].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
    // Never transfer the commit bit to a runner-up after a malformed winning row.
    val candidates = rows.drop(1).map {
        val fields = it.split('\t')
        if (fields.size != 3) return null
        SpatialCandidate(fields[0], fields[1].toFloatOrNull()?.takeIf(Float::isFinite) ?: return null,
            fields[2].toIntOrNull() ?: return null)
    }
    return SpatialDecodeResult(header[0] == "1", margin, candidates)
}

internal interface NeuralScorer {
    fun syncKeyboardGeometry(keyboard: Keyboard, orientation: Int, tracker: TouchOffsetTracker?) {}
    fun decodeTypingSpatialCached(contextTokens: List<String>, typedLower: String, tapX: FloatArray,
        tapY: FloatArray, maxResults: Int = 6): SpatialDecodeResult? = null
    fun requestAccidentalSpaceMerge(contextBeforePrev: List<String>, prevWord: String, nextWord: String,
        callback: (AccidentalSpaceMerge?) -> Unit) = callback(null)
    fun prefetchContext(tokens: List<String>)
    fun scoreCandidatesCached(contextTokens: List<String>, candidates: List<String>): FloatArray?
    fun completePrefixCached(contextTokens: List<String>, prefixLower: String, limit: Int = 5): List<Pair<String, Float>>
    fun requestRetrospectiveScore(contextBeforePrev: List<String>, prevCandidates: List<String>,
                                  nextWord: String, callback: (FloatArray?) -> Unit)
}

private val words = Regex("[a-záéíóúüñ]+")

internal fun extractSpanishTokens(tail: String, maxTokens: Int = 12): List<String> =
    tail.trimEnd().split(' ').takeLast(maxTokens.coerceAtLeast(0)).asReversed()
        .map { it.lowercase() }.takeWhile { words.matches(it) }.asReversed()

private const val UNIFIED_LIMIT = 12

internal inline fun unifiedPredictions(scored: Array<String>?, fallback: () -> Array<String>): List<String> {
    val ranked = scored?.mapNotNull { line ->
        val score = line.substringAfter('\t', "").toFloatOrNull() ?: return@mapNotNull null
        if (score.isFinite()) line.substringBefore('\t') to score else null
    }?.sortedByDescending { it.second }?.map { it.first } ?: fallback().asList()
    return ranked.filter { words.matches(it) }.distinct().take(UNIFIED_LIMIT)
}

// The worker owns the single native model. Only the current request may update the strip.
internal class PredictorLocal(private val context: Context) : NeuralScorer {
    companion object {
        private val worker = Executors.newSingleThreadExecutor()
        private val generation = AtomicLong()
        @Volatile private var loaded = false
        private var unified = false
        private var local: ModeloMX? = null
        private var messages: MensajesMX6? = null
        private var contextual: ContextoMX6? = null
        private var conversation: ConversacionMX5? = null
        internal val memory = MemoriaMX5()
        @Volatile private var failed = false
        private val session = AtomicLong()
        fun allowed(s: SettingsValues, d: DictionaryFacilitatorImpl) =
            !s.mIncognitoModeEnabled && !s.mInputAttributes.mNoLearning &&
            !s.mInputAttributes.mIsPasswordField && s.mInputAttributes.mIsGeneralTextInput &&
            s.mBigramPredictionEnabled && s.isSuggestionsEnabledPerUserSettings() &&
            d.mainLocale.language == "es" && d.currentLocale.language == "es"

        fun reset() {
            memory.clear()
            generation.incrementAndGet()
            session.incrementAndGet()
            worker.execute {
                if (loaded && !failed) try { clearModel() } catch (_: LinkageError) { failed = true }
            }
        }
        private external fun clearModel()
    }

    private val ui = Handler(Looper.getMainLooper())
    private external fun loadModel(b: Int, bo: Long, bl: Long, v: Int, vo: Long, vl: Long): Boolean
    private external fun predict(tokens: Array<String>): Array<String>

    private external fun predictScored(tokens: Array<String>, limit: Int): Array<String>?
    private external fun setKeyboardGeometry(codePoints: IntArray, cx: FloatArray, cy: FloatArray,
        kw: FloatArray, kh: FloatArray, biasX: FloatArray, biasY: FloatArray, stdX: FloatArray, stdY: FloatArray)
    private external fun decodeTypingSpatial(contextTokens: Array<String>, typedLower: String,
        tapX: FloatArray, tapY: FloatArray, cachedOnly: Boolean, maxResults: Int): Array<String>?
    private external fun evaluateAccidentalSpace(contextBeforePrev: Array<String>, prevLower: String,
        nextLower: String): String?
    private external fun prefetch(tokens: Array<String>)
    private external fun scoreCandidates(contextTokens: Array<String>, candidates: Array<String>, cachedOnly: Boolean): FloatArray?
    private external fun completePrefix(contextTokens: Array<String>, prefixLower: String, fold: Boolean,
                                       limit: Int, cachedOnly: Boolean): Array<String>?
    private external fun scoreSequencePair(contextTokens: Array<String>, prevCandidates: Array<String>, nextWord: String): FloatArray?

    private inline fun <T> nativeOrNull(block: () -> T): T? {
        if (!BuildConfig.NEURONAL || failed) return null
        return try { block() } catch (_: LinkageError) {
            failed = true
            null
        } catch (_: Exception) {
            if (!loaded) failed = true
            null
        }
    }

    private var lastKeyboard: Keyboard? = null
    private var lastOrientation = 0
    private var lastRevision = -1L

    @Synchronized
    override fun syncKeyboardGeometry(keyboard: Keyboard, orientation: Int, tracker: TouchOffsetTracker?) {
        if (!loaded || failed) return
        val revision = tracker?.revision ?: -1L
        if (keyboard === lastKeyboard && orientation == lastOrientation && revision == lastRevision) return
        val keys = keyboard.sortedKeys.filter {
            it.code in 0..255 && it.code.toChar().lowercaseChar() in "abcdefghijklmnopqrstuvwxyzñ" &&
                it.width > 0 && it.height > 0
        }
        if (keys.isEmpty()) return
        val n = keys.size
        val codes = IntArray(n) { keys[it].code.toChar().lowercaseChar().code }
        val offsets = codes.map { tracker?.offset(orientation, it) }
        nativeOrNull {
            setKeyboardGeometry(codes,
                FloatArray(n) { keys[it].x + keys[it].width / 2f },
                FloatArray(n) { keys[it].y + keys[it].height / 2f },
                FloatArray(n) { keys[it].width.toFloat() }, FloatArray(n) { keys[it].height.toFloat() },
                FloatArray(n) { offsets[it]?.x ?: 0f }, FloatArray(n) { offsets[it]?.y ?: 0f },
                FloatArray(n) { offsets[it]?.stdX ?: .36f }, FloatArray(n) { offsets[it]?.stdY ?: .30f })
            lastKeyboard = keyboard
            lastOrientation = orientation
            lastRevision = revision
        }
    }

    override fun decodeTypingSpatialCached(contextTokens: List<String>, typedLower: String,
        tapX: FloatArray, tapY: FloatArray, maxResults: Int): SpatialDecodeResult? =
        if (!loaded || maxResults <= 0) null else nativeOrNull {
            decodeTypingSpatial(contextTokens.toTypedArray(), typedLower, tapX, tapY, true, maxResults)
                ?.let(::parseSpatial)
        }

    override fun requestAccidentalSpaceMerge(contextBeforePrev: List<String>, prevWord: String,
        nextWord: String, callback: (AccidentalSpaceMerge?) -> Unit) {
        val epoch = session.get()
        worker.execute {
            if (epoch != session.get()) return@execute
            val result = if (!loaded) null else nativeOrNull {
                val line = evaluateAccidentalSpace(contextBeforePrev.toTypedArray(), prevWord, nextWord)
                    ?: return@nativeOrNull null
                val margin = line.substringAfter('\t', "").toFloatOrNull() ?: return@nativeOrNull null
                if (margin.isFinite()) AccidentalSpaceMerge(line.substringBefore('\t'), margin) else null
            }
            ui.post { if (epoch == session.get()) callback(result) }
        }
    }

    override fun prefetchContext(tokens: List<String>) {
        if (!BuildConfig.NEURONAL || failed) return
        val epoch = session.get()
        worker.execute {
            if (epoch == session.get()) nativeOrNull {
                ensureLoaded()
                if (epoch == session.get()) prefetch(tokens.toTypedArray())
            }
        }
    }

    override fun scoreCandidatesCached(contextTokens: List<String>, candidates: List<String>) =
        if (!loaded) null else nativeOrNull {
            scoreCandidates(contextTokens.toTypedArray(), candidates.toTypedArray(), true)
        }

    override fun completePrefixCached(contextTokens: List<String>, prefixLower: String, limit: Int): List<Pair<String, Float>> {
        if (!loaded || limit <= 0) return emptyList()
        return nativeOrNull {
            completePrefix(contextTokens.toTypedArray(), prefixLower, true, limit, true)
        }?.mapNotNull { line ->
            val score = line.substringAfter('\t', "").toFloatOrNull() ?: return@mapNotNull null
            if (score.isFinite()) line.substringBefore('\t') to score else null
        }.orEmpty()
    }

    override fun requestRetrospectiveScore(contextBeforePrev: List<String>, prevCandidates: List<String>,
                                           nextWord: String, callback: (FloatArray?) -> Unit) {
        val epoch = session.get()
        worker.execute {
            val scores = if (!loaded || epoch != session.get()) null else nativeOrNull {
                scoreSequencePair(contextBeforePrev.toTypedArray(), prevCandidates.toTypedArray(), nextWord)
            }
            ui.post { callback(scores.takeIf { epoch == session.get() }) }
        }
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = load()
        check(loaded)
        if (unified) return
        contextual = try {
            context.assets.open("prediccion/mx6.bin").use { ContextoMX6(it.readBytes()) }
        } catch (_: Exception) {
            Log.w("KoeLM", "MX6 unavailable, using previous ranking")
            null
        }
        messages = try {
            val order = try {
                context.assets.open("prediccion/orden.bin").use { OrdenMX6(it) }
            } catch (_: Exception) {
                Log.w("KoeLM", "MX6.2 unavailable, using MX6.1")
                null
            }
            context.assets.open("prediccion/chat.bin").use { MensajesMX6(it.readBytes(), order) }
        } catch (_: Exception) {
            Log.w("KoeLM", "MX6.1 unavailable, using previous ranking")
            null
        }
        conversation = try {
            context.assets.open("prediccion/mx5.bin").use { ConversacionMX5(it) }
        } catch (_: Exception) {
            Log.w("KoeLM", "Conversation model unavailable")
            null
        }
        local = try {
            val register = try {
                context.assets.open("prediccion/mx3.tsv").bufferedReader().use {
                    ModeloMX.Register(it.readLines())
                }
            } catch (_: Exception) {
                Log.w("KoeLM", "Using MX2 ranking")
                null
            }
            val dialog = try {
                context.assets.open("prediccion/mx4.bin").use {
                    ModeloMX(it.readBytes(), dialogOnly = true)
                }
            } catch (_: Exception) {
                Log.w("KoeLM", "Dialogue model unavailable")
                null
            }
            context.assets.open("prediccion/mx2.bin").use { ModeloMX(it.readBytes(), register, dialog) }
        } catch (_: Exception) {
            Log.w("KoeLM", "Local ranking unavailable")
            null
        }
    }

    private fun load(): Boolean {
        System.loadLibrary("koepredict")
        return try {
            loadPair("es_sota").also { unified = it }
        } catch (_: java.io.FileNotFoundException) {
            loadPair("es")
        }
    }

    private fun loadPair(name: String): Boolean {
        context.assets.openFd("prediccion/$name.lmb").use { body ->
            context.assets.openFd("prediccion/$name.lmv").use { vocab ->
                return loadModel(body.parcelFileDescriptor.fd, body.startOffset, body.length,
                    vocab.parcelFileDescriptor.fd, vocab.startOffset, vocab.length)
            }
        }
    }

    fun request(tail: String, base: SuggestedWords, settings: SettingsValues,
                dict: DictionaryFacilitatorImpl, publish: (SuggestedWords) -> Unit) {
        val id = generation.incrementAndGet()
        if (tail.lastOrNull() != ' ' || base.mWillAutoCorrect) return
        val tokens = extractSpanishTokens(tail)
        if (tokens.size < 2) return
        val start = SystemClock.elapsedRealtime()
        worker.execute {
            if (failed || id != generation.get()) return@execute
            try {
                ensureLoaded()
                if (id != generation.get()) return@execute
                val input = tokens.toTypedArray()
                val ranked = if (unified) {
                    unifiedPredictions(predictScored(input, UNIFIED_LIMIT)) { predict(input) }
                } else {
                    val raw = predict(input)
                    val baseline = local?.rank(tokens, raw) ?: raw.asList()
                    val chat = conversation?.merge(tokens, baseline) ?: baseline
                    val contextualOrder = if (chat != baseline || local == null) chat
                        else contextual?.rank(tokens, raw, chat) ?: chat
                    messages?.rank(tokens, contextualOrder, raw) ?: contextualOrder
                }
                val remembered = if (settings.mUsePersonalizedDicts) memory.lookup(tokens) else null
                val candidates = if (remembered == null) ranked else (listOf(remembered) + ranked).distinct()
                if (id != generation.get()) return@execute
                val old = List(base.size()) { base.getInfo(it) }
                val source = Dictionary.PhonyDictionary(Dictionary.TYPE_MAIN, dict.mainLocale)
                val neural = candidates.asSequence().mapNotNull { w ->
                    if (!words.matches(w) || dict.isBlacklisted(w)) null
                    else old.firstOrNull { it.mWord.equals(w, true) }
                        ?: if (!dict.predictionAllowed(w, settings.mBlockPotentiallyOffensive)) null
                        else SuggestedWordInfo(w, "", 1, SuggestedWordInfo.KIND_PREDICTION, source,
                            SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE)
                }.take(5).toList()
                val learned = dict.personalPrediction(tokens.last())?.let { word ->
                    SuggestedWordInfo(word, "", 1, SuggestedWordInfo.KIND_PREDICTION,
                        Dictionary.PhonyDictionary(Dictionary.TYPE_USER_HISTORY, dict.mainLocale),
                        SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE)
                }
                // A repeated pair can lead. Unrelated history must not evict contextual suggestions.
                val hasRanking = unified || local != null
                val personal = listOfNotNull(learned) + old.take(3).filter { entry ->
                    entry.mSourceDict?.isUserSpecific() == true && (!hasRanking ||
                        entry.mSourceDict?.mDictType != Dictionary.TYPE_USER_HISTORY ||
                        neural.take(3).any { it.mWord.equals(entry.mWord, true) })
                }
                val order = (personal + neural.take(if (hasRanking) 3 else 2) + old.take(1) + neural + old)
                    .distinctBy { it.mWord.lowercase() }.take(SuggestedWords.MAX_SUGGESTIONS)
                val result = SuggestedWords(ArrayList(order), base.mRawSuggestions, base.mTypedWordInfo,
                    base.mTypedWordValid, false, false, base.mInputStyle, base.mSequenceNumber)
                ui.post {
                    val ms = SystemClock.elapsedRealtime() - start
                    if (BuildConfig.DEBUG) Log.d("KoeLM", "ms=$ms valid=" + neural.size)
                    if (id == generation.get() && ms <= 180 && (neural.isNotEmpty() || learned != null)) publish(result)
                }
            } catch (e: LinkageError) {
                failed = true
                Log.w("KoeLM", "Native predictor unavailable")
            } catch (e: Exception) {
                failed = !loaded
                Log.w("KoeLM", "Prediction unavailable")
            }
        }
    }
}
