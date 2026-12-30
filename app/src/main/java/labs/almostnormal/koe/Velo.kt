// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import android.graphics.PorterDuff
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType

/** Mientras el espacio mueve el cursor, las teclas se apagan y queda solo un icono quieto en el centro. No recibe toques. */
class Velo(c: Context, a: AttributeSet?) : FrameLayout(c, a) {
    private val icono = ImageView(c).apply { setImageResource(R.drawable.koe_cursor) }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val l = (44 * resources.displayMetrics.density).toInt()
        addView(icono, LayoutParams(l, l, Gravity.CENTER))
    }

    /** Nunca agranda el teclado: ocupa justo lo que ocupan las teclas. */
    override fun onMeasure(w: Int, h: Int) =
        if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) super.onMeasure(w, h) else setMeasuredDimension(MeasureSpec.getSize(w), 0)

    companion object {
        @JvmStatic
        fun muestra(teclas: View?, si: Boolean) {
            val raiz = teclas?.rootView ?: return
            val velo = raiz.findViewById<Velo>(R.id.koe_velo) ?: return
            if (si) velo.icono.setColorFilter(Menus.colores().get(ColorType.KEY_TEXT), PorterDuff.Mode.SRC_IN)
            velo.visibility = if (si) VISIBLE else GONE
            for (v in listOf(teclas, raiz.findViewById(R.id.strip_container), raiz.findViewById<View>(R.id.koe_pie))) {
                v?.animate()?.cancel()
                v?.alpha = if (si) .1f else 1f
            }
        }
    }
}
