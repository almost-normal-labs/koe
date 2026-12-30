// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings

/** El modo a una mano como en Samsung: la barra se estrecha con las teclas y al lado queda un panel gris con los botones. */
object UnaMano {
    /** [hueco]: ancho libre junto a las teclas, 0 si el modo está apagado. */
    fun acomoda(teclado: View, hueco: Int, teclasALaIzquierda: Boolean) {
        val barra = teclado.rootView.findViewById<View>(R.id.strip_container)?.parent as? ViewGroup ?: return
        val izq = if (teclasALaIzquierda) 0 else hueco
        val der = if (teclasALaIzquierda) hueco else 0
        if (barra.paddingLeft != izq || barra.paddingRight != der) barra.setPadding(izq, 0, der, 0)
        for (v in listOf(barra, teclado)) {
            val f = v.background as? Franja
            if (hueco == 0) { if (f != null) v.background = null }
            else if (f == null || f.hueco != hueco || f.derecha != teclasALaIzquierda) v.background = Franja(hueco, teclasALaIzquierda)
        }
    }

    private class Franja(val hueco: Int, val derecha: Boolean) : Drawable() {
        private val p = Paint().apply { color = if (Menus.propios()) Menus.colores().get(ColorType.MAIN_BACKGROUND) else Settings.getValues().mColors.get(ColorType.KEY_BACKGROUND) }
        override fun draw(c: Canvas) {
            val b = bounds
            val x = if (derecha) b.right - hueco else b.left
            c.drawRect(x.toFloat(), b.top.toFloat(), (x + hueco).toFloat(), b.bottom.toFloat(), p)
        }
        override fun setAlpha(a: Int) { p.alpha = a }
        override fun setColorFilter(f: ColorFilter?) { p.colorFilter = f }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
        override fun getPadding(r: android.graphics.Rect): Boolean { r.setEmpty(); return false }
    }
}
