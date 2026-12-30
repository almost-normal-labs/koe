package helium314.keyboard.keyboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import kotlin.math.roundToInt

internal class TouchOffsetTracker {
    data class Offset(val x: Float, val y: Float, val count: Int)
    private val offsets = mutableMapOf<Int, Offset>()
    private fun id(orientation: Int, code: Int) = orientation * 256 + code.toChar().lowercaseChar().code

    fun offset(orientation: Int, code: Int) = offsets[id(orientation, code)]?.takeIf { it.count >= 5 }

    // Store fractions of the key dimensions so resizing the keyboard is harmless.
    fun sample(orientation: Int, code: Int, dx: Float, dy: Float) {
        if (orientation !in 1..2 || code !in 0..255 || code.toChar().lowercaseChar() !in LETTERS ||
            !dx.isFinite() || !dy.isFinite()) return
        val key = id(orientation, code)
        val old = offsets[key]
        fun update(previous: Float?, value: Float): Float =
            ((previous ?: value) * .92f + value * .08f).coerceIn(-.22f, .22f)
        offsets[key] = Offset(update(old?.x, dx), update(old?.y, dy), minOf(5, (old?.count ?: 0) + 1))
    }

    fun encode() = offsets.entries.joinToString(";") { (key, o) ->
        "$key,${(o.x * 1000).roundToInt()},${(o.y * 1000).roundToInt()},${o.count}"
    }

    fun restore(data: String) {
        for (row in data.split(';')) {
            val fields = row.split(',').map { it.toIntOrNull() ?: Int.MAX_VALUE }
            if (fields.size != 4 || fields[0] !in 256..767 || (fields[0] % 256).toChar() !in LETTERS ||
                fields[1] !in -220..220 || fields[2] !in -220..220 || fields[3] !in 1..5) continue
            offsets[fields[0]] = Offset(fields[1] / 1000f, fields[2] / 1000f, fields[3])
        }
    }

    companion object {
        private const val LETTERS = "abcdefghijklmnopqrstuvwxyzñ"
        private val main by lazy { Handler(Looper.getMainLooper()) }
        private var save: Runnable? = null
        private val tracker = TouchOffsetTracker()
        var active: TouchOffsetTracker? = null
            private set

        fun configure(context: Context, enabled: Boolean) {
            active = if (enabled) tracker else null
            if (!enabled || save != null) return
            val prefs = context.getSharedPreferences("touch_offsets", Context.MODE_PRIVATE)
            tracker.restore(prefs.getString("v1", "").orEmpty())
            save = Runnable { prefs.edit().putString("v1", tracker.encode()).apply() }
        }

        fun persistLater() {
            save?.let {
                main.removeCallbacks(it)
                main.postDelayed(it, 1500)
            }
        }
    }
}
