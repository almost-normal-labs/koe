// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.view.MotionEvent
import helium314.keyboard.keyboard.KeyboardActionListener
import helium314.keyboard.keyboard.PointerTracker
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.common.Constants
import kotlin.math.abs

/**
 * Deslizar dos dedos por las teclas: a la izquierda deshace, a la derecha rehace, como en Samsung.
 * Observa el toque sin retener ni retrasar el segundo dedo, de modo que escribir rápido con dos pulgares
 * no añade latencia; solo cancela las teclas pendientes si ambos dedos deslizan juntos de lado.
 */
class DosDedos(private val densidad: Float, private val cancelaTeclas: () -> Unit,
               private val oyente: () -> KeyboardActionListener?) {
    private var observando = false
    private var enGesto = false
    private var ignora = false
    private val x0 = FloatArray(2)
    private val y0 = FloatArray(2)

    /** true: el evento es de este gesto y las teclas no deben verlo. */
    fun procesa(e: MotionEvent): Boolean {
        val accion = e.actionMasked
        if (accion == MotionEvent.ACTION_DOWN) limpia()
        if (ignora) {
            if (accion == MotionEvent.ACTION_UP || accion == MotionEvent.ACTION_CANCEL) limpia()
            return true
        }
        if (enGesto) {
            if (accion == MotionEvent.ACTION_MOVE) {
                val d = avance(e)
                if (d != 0f && abs(d) >= RECORRIDO * densidad) {
                    enGesto = false; ignora = true
                    oyente()?.onCodeInput(if (d < 0) KeyCode.UNDO else KeyCode.REDO, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
                }
            } else {
                enGesto = false; ignora = true
                if (accion == MotionEvent.ACTION_UP || accion == MotionEvent.ACTION_CANCEL) limpia()
            }
            return true
        }
        if (observando) {
            if (accion == MotionEvent.ACTION_MOVE && e.pointerCount == 2) {
                if (abs(avance(e)) >= ARRANQUE * densidad) {
                    observando = false; enGesto = true
                    cancelaTeclas()
                    return true
                }
                return false
            }
            observando = false
            return false
        }
        if (accion == MotionEvent.ACTION_POINTER_DOWN && e.pointerCount == 2 && e.eventTime - e.downTime <= JUNTOS
            && !PointerTracker.isSpaceCursorActive && !PointerTracker.isTouchpadModeActive() && esLetra(e.getPointerId(1 - e.actionIndex))) {
            for (i in 0..1) { x0[i] = e.getX(i); y0[i] = e.getY(i) }
            observando = true
        }
        return false
    }

    // Mayús y borrar actúan al tocarlos: con ellos dos dedos ya significan otra cosa
    private fun esLetra(id: Int) = PointerTracker.getPointerTracker(id).key?.let { !it.isModifier() && !it.isRepeatable() } ?: true

    /** Cuánto van los dos dedos hacia el mismo lado; 0 si no van juntos y de lado. */
    private fun avance(e: MotionEvent): Float {
        if (e.pointerCount < 2) return 0f
        val a = e.getX(0) - x0[0]; val b = e.getX(1) - x0[1]
        if (a * b <= 0 || abs(e.getY(0) - y0[0]) > abs(a) || abs(e.getY(1) - y0[1]) > abs(b)) return 0f
        return if (abs(a) < abs(b)) a else b
    }

    private fun limpia() { observando = false; enGesto = false; ignora = false }

    private companion object {
        const val JUNTOS = 80L
        const val ARRANQUE = 10f
        const val RECORRIDO = 40f
    }
}
