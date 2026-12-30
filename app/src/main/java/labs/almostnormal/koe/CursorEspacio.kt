// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

/**
 * Mover el cursor con el espacio sostenido. Los números salen de medir, gesto a gesto, el teclado de Samsung en un S26 Ultra
 * (CursorEspacioTest los repite). No depende de Android: recibe posiciones y tiempos, y avisa de cada paso.
 *
 * - Decide 60 veces por segundo y da como mucho un paso cada dos cuadros (33 ms). El primero sale con solo mover un poco el dedo.
 * - De lado: despacio, un paso cada 5.2 dp (preciso); a media velocidad, cada 9.3 dp; deprisa, uno cada 33 ms.
 * - Arriba y abajo: un renglón cada 16.8 dp a cualquier velocidad.
 * - Cada paso va hacia donde más se movió el dedo y vuelve a contar desde ahí, así un pulgar torcido no salta de renglón.
 * - Con el dedo quieto en un borde lateral, sigue avanzando.
 */
class CursorEspacio(densidad: Float, private val izquierda: Int, private val derecha: Int, private val paso: (dx: Int, dy: Int) -> Unit) {
    private val inicio = 1.2f * densidad
    private val fino = 5.2f * densidad
    private val medio = 9.3f * densidad
    private val rapido = 2f * densidad
    private val renglon = 16.8f * densidad
    private val lento = 47f * densidad / 1000
    private val veloz = 120f * densidad / 1000
    private val borde = 45f * densidad

    private var ox = 0f
    private var oy = 0f
    private var x = 0f
    private var y = 0f
    private var ultimo = 0L
    private var empezo = false
    private val rastro = ArrayDeque<Pair<Long, Float>>()

    fun empieza(px: Int, py: Int, t: Long) {
        x = px.toFloat(); y = py.toFloat(); ox = x; oy = y
        ultimo = t - PASO
        empezo = false
        rastro.clear()
        rastro.add(t to x)
    }

    fun mueve(px: Int, py: Int) { x = px.toFloat(); y = py.toFloat() }

    /** Se llama unas 60 veces por segundo ([CUADRO] ms), se mueva o no el dedo. */
    fun cuadro(t: Long) {
        rastro.add(t to x)
        while (rastro.size > 2 && t - rastro[1].first >= VENTANA) rastro.removeFirst()
        if (t - ultimo < PASO) return
        val dx = x - ox
        val dy = y - oy
        val deLado = abs(dx) >= abs(dy)
        when {
            !empezo -> if (hypot(dx, dy) >= inicio) { empezo = true; da(dx, dy, deLado, t) }
            deLado && abs(dx) >= umbral(t) || !deLado && abs(dy) >= renglon -> da(dx, dy, deLado, t)
            t - ultimo >= REPITE && x <= izquierda + borde -> da(-1f, 0f, true, t)
            t - ultimo >= REPITE && x >= derecha - borde -> da(1f, 0f, true, t)
        }
    }

    private fun umbral(t: Long): Float {
        val (t0, x0) = rastro.first()
        val v = abs(x - x0) / (t - t0).coerceAtLeast(1)
        return if (v < lento) fino else if (v < veloz) medio else rapido
    }

    private fun da(dx: Float, dy: Float, deLado: Boolean, t: Long) {
        ultimo = t; ox = x; oy = y
        if (deLado) paso(sign(dx).toInt(), 0) else paso(0, sign(dy).toInt())
    }

    companion object {
        const val CUADRO = 16.4
        /** Menos de esto desde la última decisión es un cuadro de más (pantallas de 120 Hz). */
        const val MINIMO = 10L
        private const val PASO = 28L // dos cuadros, con holgura para los que llegan un poco antes
        private const val REPITE = 232L
        private const val VENTANA = 90L
    }
}
