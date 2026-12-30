// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.ToolbarMode

/**
 * La barra de arriba con las medidas de Samsung: cinco botones redondos y «···». Todo está en partes de 923 del ancho,
 * medido en el S26 Ultra: centros en 81, 243, 406, 568 y 730; «···» en 867; con sugerencias, la flecha en 56 y las palabras en 227, 460 y 694.
 */
class BarraHerramientas(private val tira: View) {
    val activa get() = Settings.getValues().let { it.mToolbarMode == ToolbarMode.EXPANDABLE && !it.mSplitToolbar }

    fun principales(teclas: List<ToolbarKey>) = teclas.take(5)

    private fun ancho() = tira.width.takeIf { it > 0 } ?: tira.resources.displayMetrics.widthPixels
    private fun u(x: Float) = Math.round(x * ancho() / 923f)
    private fun lado() = minOf(u(76f), Math.round(tira.resources.getDimension(R.dimen.config_suggestions_strip_height) * .717f))

    fun volver(b: ImageButton, herramientas: Boolean) {
        if (!activa) return
        b.isVisible = !herramientas
    }

    fun mas(codigo: (Int) -> Unit) = mas(R.string.koe_mas) { tira.rootView.findViewById<Panel>(R.id.koe_panel)?.alternar(codigo) }

    fun mas(nombre: Int, alTocar: (ImageButton) -> Unit) = ImageButton(tira.context).apply {
        setImageResource(R.drawable.koe_mas)
        Settings.getValues().mColors.setColor(this, ColorType.TOOL_BAR_KEY)
        setBackgroundResource(R.drawable.koe_pulsado)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        contentDescription = context.getString(nombre)
        setOnClickListener {
            AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, it, HapticEvent.KEY_PRESS)
            alTocar(this)
        }
    }

    fun acomodar(barra: ViewGroup, flecha: ImageButton, palabras: View, masPalabras: ImageButton) {
        val l = lado()
        (barra as LinearLayout).gravity = Gravity.START or Gravity.CENTER_VERTICAL
        var x = 0
        for (i in 0 until barra.childCount) {
            val b = barra.getChildAt(i) as? ImageButton ?: continue
            val ultimo = b.tag !is ToolbarKey
            val centro = u(if (ultimo) 867f else 81f + 162.3f * i)
            poner(b, l, centro - l / 2 - x)
            x = centro + l - l / 2
            if (!ultimo) redondo(b)
        }
        poner(flecha, l, u(56.4f) - l / 2, 9f)
        val inicio = u(56.4f) - l / 2 + l
        poner(masPalabras, l, u(867f) - l / 2 - u(PALABRAS + 3 * COLUMNA), despues = ancho() - (u(867f) - l / 2 + l))
        (palabras.layoutParams as? LinearLayout.LayoutParams)?.let { p ->
            val m = u(PALABRAS) - inicio
            if (p.leftMargin != m) { p.leftMargin = m; p.marginStart = m; palabras.layoutParams = p }
        }
        flecha.setBackgroundResource(R.drawable.koe_pulsado)
    }
    private fun poner(b: ImageButton, l: Int, antes: Int, aire: Float = 6f, despues: Int = 0) {
        val p = b.layoutParams as? LinearLayout.LayoutParams ?: LinearLayout.LayoutParams(l, l)
        val borde = Math.round(l * aire / 76)
        if (b.paddingLeft != borde || b.paddingTop != borde) b.setPadding(borde, borde, borde, borde)
        if (p.width == l && p.height == l && p.leftMargin == antes && p.rightMargin == despues && p.weight == 0f && p.gravity == Gravity.CENTER_VERTICAL) return
        p.width = l; p.height = l; p.weight = 0f; p.gravity = Gravity.CENTER_VERTICAL
        p.setMargins(antes, 0, despues, 0); p.marginStart = antes; p.marginEnd = despues
        b.layoutParams = p
    }

    companion object {
        /** Dónde empiezan las tres columnas de palabras y cuánto mide cada una, en partes de 923. */
        const val PALABRAS = 110f
        const val COLUMNA = 233.6f

        /** Al cambiar el estado de un botón se le vuelve a poner su círculo. */
        fun repasa(b: ImageButton, activo: Boolean) { if (b.getTag(R.id.koe_barra) == true) redondo(b, activo) }

        /** El círculo gris de cada botón: entre el color de la barra y el de las teclas. */
        fun redondo(b: ImageButton, activo: Boolean = false, colores: helium314.keyboard.latin.common.Colors? = null) {
            val c = colores ?: Settings.getValues().mColors
            val tira = c.get(ColorType.STRIP_BACKGROUND)
            val gris = if (ColorUtils.calculateLuminance(tira) > .5) ColorUtils.blendARGB(tira, c.get(ColorType.FUNCTIONAL_KEY_BACKGROUND), .3f)
                else ColorUtils.blendARGB(tira, c.get(ColorType.KEY_BACKGROUND), .57f)
            b.setTag(R.id.koe_barra, true)
            b.background = RippleDrawable(ColorStateList.valueOf(0x40808080), GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(if (activo) c.get(ColorType.TOOL_BAR_KEY_ENABLED_BACKGROUND) else gris)
            }, null)
        }
    }
}
