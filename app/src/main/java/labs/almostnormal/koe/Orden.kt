// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.core.content.edit
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.defaultToolbarPref

/** Ordenar los botones arrastrándolos: los cinco de la barra y los del panel «···». */
object Orden {
    /**
     * Dentro de la misma zona el botón se inserta; entre la barra y el panel se intercambia con el de destino,
     * para que en la barra siempre queden los mismos que había.
     */
    fun <T> mueve(todas: List<T>, enBarra: Int, de: T, a: T): List<T> {
        val i = todas.indexOf(de); val j = todas.indexOf(a)
        if (i < 0 || j < 0 || i == j) return todas
        return todas.toMutableList().apply {
            if ((i < enBarra) == (j < enBarra)) add(j, removeAt(i)) else { this[i] = a; this[j] = de }
        }
    }

    /** Los que se ven quedan primero y activos; los demás conservan su lugar detrás. */
    fun guarda(prefs: SharedPreferences, visibles: List<ToolbarKey>) {
        val antes = prefs.getString(Settings.PREF_TOOLBAR_KEYS, defaultToolbarPref) ?: defaultToolbarPref
        val nombres = visibles.map { it.name }
        val resto = antes.split(Separators.ENTRY).filter { it.isNotEmpty() && it.substringBefore(Separators.KV) !in nombres }
        prefs.edit { putString(Settings.PREF_TOOLBAR_KEYS, (nombres.map { it + Separators.KV + true } + resto).joinToString(Separators.ENTRY)) }
    }

    /** El dibujo del botón sigue al dedo por encima de todo el teclado. [suelta] recibe el punto final, o null si se canceló. */
    fun arrastra(boton: View, sobre: (Int, Int) -> Unit, suelta: (Int, Int, Boolean) -> Unit) {
        val raiz = boton.rootView
        val icono = ((boton as? ViewGroup)?.getChildAt(0) ?: boton).takeIf { it.width > 0 && it.height > 0 } ?: return
        val foto = Bitmap.createBitmap(icono.width, icono.height, Bitmap.Config.ARGB_8888).also { icono.draw(Canvas(it)) }
        val fantasma = BitmapDrawable(boton.resources, foto)
        val origen = IntArray(2).also { raiz.getLocationOnScreen(it) }
        val r = zona(icono)
        fun pon(x: Int, y: Int) {
            val w = (r.width() * 1.25f).toInt(); val h = (r.height() * 1.25f).toInt()
            fantasma.setBounds(x - origen[0] - w / 2, y - origen[1] - h / 2, x - origen[0] - w / 2 + w, y - origen[1] - h / 2 + h)
            raiz.invalidate()
        }
        pon(r.centerX(), r.centerY())
        raiz.overlay.add(fantasma)
        boton.alpha = .25f
        boton.parent?.requestDisallowInterceptTouchEvent(true)
        fun fin(x: Int, y: Int, vale: Boolean) {
            boton.setOnTouchListener(null)
            raiz.overlay.remove(fantasma)
            boton.alpha = 1f
            suelta(x, y, vale)
        }
        // si el teclado se cierra a medio arrastre no llega ningún aviso del dedo: el dibujo se quita al soltarse la vista
        boton.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { raiz.overlay.remove(fantasma); v.removeOnAttachStateChangeListener(this) }
        })
        @Suppress("ClickableViewAccessibility")
        boton.setOnTouchListener { _, e ->
            val x = e.rawX.toInt(); val y = e.rawY.toInt()
            when (e.actionMasked) {
                MotionEvent.ACTION_MOVE -> { pon(x, y); sobre(x, y) }
                MotionEvent.ACTION_UP -> { boton.isPressed = false; fin(x, y, true) }
                MotionEvent.ACTION_CANCEL -> { boton.isPressed = false; fin(x, y, false) }
            }
            true
        }
    }

    fun zona(v: View): Rect {
        val p = IntArray(2); v.getLocationOnScreen(p)
        return Rect(p[0], p[1], p[0] + v.width, p[1] + v.height)
    }
}
