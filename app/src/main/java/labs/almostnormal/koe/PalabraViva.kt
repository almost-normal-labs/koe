// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.text.Layout
import android.util.TypedValue
import android.view.animation.AnimationUtils
import android.view.animation.PathInterpolator
import android.widget.TextView
import helium314.keyboard.latin.R
import java.text.BreakIterator

/**
 * Una sugerencia que cambia letra por letra, como en Samsung: las letras que se repiten se deslizan a su nuevo lugar,
 * las que sobran se apagan y las nuevas crecen una tras otra. Tiempos medidos cuadro por cuadro en un S26 Ultra.
 */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
class PalabraViva(c: Context) : TextView(c, null, R.attr.suggestionWordStyle) {
    /** x, opacidad y escala de una letra: de dónde sale y a dónde llega. */
    private class Letra(val s: String, val medio: Float, val x0: Float, val x1: Float, val a0: Float, val a1: Float, val e0: Float, val e1: Float,
                        val espera: Long, val dura: Long) {
        val queda get() = a1 > 0f
        fun avance(t: Long) = ((t - espera).toFloat() / dura).coerceIn(0f, 1f)
        fun x(t: Long) = x0 + (x1 - x0) * CURVA.getInterpolation(avance(t))
        fun a(t: Long) = a0 + (a1 - a0) * avance(t)
        fun e(t: Long) = e0 + (e1 - e0) * CURVA.getInterpolation(avance(t))
    }

    private var letras = emptyList<Letra>()
    private var puesta: String? = null
    private var vista: CharSequence? = null
    private var animable = false
    private var inicio = 0L
    private var fin = 0L

    init {
        setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize * .955f)
        Hz.pide(this)
    }

    /** Se mira una vez por palabra, no en cada cuadro. */
    private fun animable(s: CharSequence): Boolean {
        if (s !== vista) { vista = s; animable = sencilla(s.toString()) }
        return animable
    }

    /** La próxima palabra entra desde cero en vez de transformarse desde la anterior. */
    fun olvida() { letras = emptyList(); puesta = null }

    override fun onDraw(canvas: Canvas) {
        val l = layout
        val s = text ?: ""
        if (l == null || l.lineCount != 1 || !ValueAnimator.areAnimatorsEnabled() || !animable(s) || compoundDrawables.any { it != null }) {
            olvida()
            return super.onDraw(canvas)
        }
        val ahora = AnimationUtils.currentAnimationTimeMillis()
        if (!s.contentEquals(puesta)) prepara(s.toString(), l, ahora)
        val t = ahora - inicio
        if (t >= fin) return super.onDraw(canvas)

        val p = paint
        p.color = currentTextColor
        val opaco = p.alpha
        val y = (totalPaddingTop + l.getLineBaseline(0)).toFloat()
        for (q in letras) {
            val a = q.a(t)
            if (a <= 0f) continue
            val e = q.e(t)
            val x = q.x(t) + scrollX
            p.alpha = (opaco * a).toInt()
            canvas.save()
            canvas.scale(e, e, x + q.medio, y - textSize * .3f)
            canvas.drawText(q.s, x, y, p)
            canvas.restore()
        }
        p.alpha = opaco
        postInvalidateOnAnimation()
    }

    private fun prepara(s: String, l: Layout, ahora: Long) {
        val t = ahora - inicio
        val antes = letras.filter { it.a(t) > 0f }
        val nuevas = letrasDe(s)
        var i = 0
        val xs = nuevas.map { n -> (totalPaddingLeft + l.getPrimaryHorizontal(i) - scrollX).also { i += n.length } }
        val vivas = antes.filter { it.queda }
        val pareja = parejas(vivas.map { it.s }, nuevas) // índice en vivas de cada letra nueva, o -1
        val cambiaToda = vivas.isNotEmpty() && pareja.all { it < 0 }
        val paso = minOf(33L, 165L / nuevas.size.coerceAtLeast(1))
        var entran = 0
        var salen = 0
        letras = antes.filter { q -> !q.queda || vivas.indexOf(q) !in pareja }.map { q ->
            Letra(q.s, q.medio, q.x(t), q.x(t), q.a(t), 0f, q.e(t), .8f, if (q.queda) 17L * minOf(salen++, 5) else 0L, 120L)
        } + nuevas.mapIndexed { n, letra ->
            val q = vivas.getOrNull(pareja[n])
            val medio = paint.measureText(letra) / 2
            if (q != null) Letra(letra, medio, q.x(t), xs[n], q.a(t), 1f, q.e(t), 1f, 0L, 200L)
            else Letra(letra, medio, if (cambiaToda) xs[n] - textSize * .28f else xs[n], xs[n], 0f, 1f, .62f, 1f, paso * entran++, 140L)
        }
        puesta = s
        inicio = ahora
        fin = letras.maxOfOrNull { it.espera + it.dura } ?: 0L
    }

    companion object {
        private val CURVA = PathInterpolator(.33f, 0f, .3f, 1f)

        /** Solo alfabetos cuyas letras se pueden dibujar sueltas, y nada tan largo que no quepa. */
        fun sencilla(s: String): Boolean = s.isNotEmpty() && s.length <= 28 && s.codePoints().allMatch {
            when (Character.UnicodeScript.of(it)) {
                Character.UnicodeScript.LATIN, Character.UnicodeScript.GREEK, Character.UnicodeScript.CYRILLIC,
                Character.UnicodeScript.COMMON, Character.UnicodeScript.INHERITED -> true
                else -> false
            }
        }

        /** Letras como se ven: un acento o un emoji compuesto no se parte. */
        fun letrasDe(s: String): List<String> {
            val b = BreakIterator.getCharacterInstance().apply { setText(s) }
            val r = mutableListOf<String>()
            var a = b.first()
            var z = b.next()
            while (z != BreakIterator.DONE) { r.add(s.substring(a, z)); a = z; z = b.next() }
            return r
        }

        /** Para cada letra de [b], cuál de [a] se convierte en ella: la subsecuencia común más larga, así nunca se cruzan. */
        fun parejas(a: List<String>, b: List<String>): List<Int> {
            val m = Array(a.size + 1) { IntArray(b.size + 1) }
            for (i in a.indices.reversed()) for (j in b.indices.reversed())
                m[i][j] = if (a[i] == b[j]) m[i + 1][j + 1] + 1 else maxOf(m[i + 1][j], m[i][j + 1])
            val r = MutableList(b.size) { -1 }
            var i = 0
            var j = 0
            while (i < a.size && j < b.size) when {
                a[i] == b[j] -> r[j++] = i++
                m[i + 1][j] >= m[i][j + 1] -> i++
                else -> j++
            }
            return r
        }
    }
}
