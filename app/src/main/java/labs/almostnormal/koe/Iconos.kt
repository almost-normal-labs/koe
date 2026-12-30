// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.core.graphics.PathParser
import helium314.keyboard.latin.utils.ToolbarKey

/**
 * Los iconos de los menús con la marca: pocos trazos de pincel, como el logo, y de un solo color.
 * La barra y las teclas no los usan, y con el estilo Samsung tampoco los menús.
 */
object Iconos {
    /** Cambia el icono de [v] y respeta su color. Llamar antes de darle color. */
    @JvmStatic fun pon(v: ImageView?, nombre: String) {
        if (v == null || !Menus.propios()) return
        v.setImageDrawable(Trazo(DIBUJOS[nombre] ?: return, v.resources.displayMetrics.density))
    }

    fun pon(v: ImageView?, t: ToolbarKey) { pon(v, TECLAS[t] ?: return) }

    /** Las pestañas de emojis, en el orden de EmojiCategory. */
    val EMOJIS = listOf("reciente", "cara", "gente", "hoja", "comida", "viaje", "balon", "foco", "signo", "bandera", "carita", "omega")

    private val TECLAS = mapOf(
        ToolbarKey.VOICE to "micro", ToolbarKey.HANDWRITING to "mano", ToolbarKey.GIF to "gif", ToolbarKey.TEXT_EDIT to "editar_texto",
        ToolbarKey.ONE_HANDED to "una_mano", ToolbarKey.FLOATING to "flotante", ToolbarKey.SPLIT to "dividido", ToolbarKey.OCR to "foto",
        ToolbarKey.NUMPAD to "numeros", ToolbarKey.FONT_STYLE to "letra", ToolbarKey.TOUCHPAD to "tactil", ToolbarKey.UNDO to "deshacer",
        ToolbarKey.REDO to "rehacer", ToolbarKey.SELECT_ALL to "todo", ToolbarKey.SELECT_WORD to "palabra", ToolbarKey.COPY to "copiar", ToolbarKey.CUT to "cortar",
        ToolbarKey.PASTE to "pegar", ToolbarKey.CLIPBOARD to "portapapeles", ToolbarKey.AUTOCORRECT to "autocorregir",
        ToolbarKey.INCOGNITO to "incognito", ToolbarKey.PROOFREAD to "corregir", ToolbarKey.EMOJI to "cara", ToolbarKey.TRANSLATE to "traducir",
        ToolbarKey.SETTINGS to "ajustes", ToolbarKey.CLIPBOARD_SEARCH to "buscar", ToolbarKey.CLEAR_CLIPBOARD to "papelera",
        ToolbarKey.CLOSE_HISTORY to "cerrar", ToolbarKey.LEFT to "lado")

    /** En una caja de 48. Cada parte: «F» si va rellena, el grueso si no es el normal, y el camino. «|» las separa. */
    private val DIBUJOS = mapOf(
        "micro" to "M9,23 C9,32 15,37 24,37 C33,37 39,32 39,23 M24,37 V43|11:M24,11 V23",
        "mano" to "M6,38 C12,29 17,29 17,36 C17,43 24,41 28,37 C32,33 36,37 42,38|8:M37,9 L25,24",
        "gif" to "M13,10 H35 Q42,10 42,17 V31 Q42,38 35,38 H13 Q6,38 6,31 V17 Q6,10 13,10 Z|F4:M21,19 L29,24 L21,29 Z",
        "editar_texto" to "M14,16 L6,24 L14,32 M34,16 L42,24 L34,32|M24,9 V39",
        "una_mano" to "M13,10 H35 Q42,10 42,17 V31 Q42,38 35,38 H13 Q6,38 6,31 V17 Q6,10 13,10 Z|10:M31,20.5 V27.5",
        "flotante" to "M11,39 Q24,43 37,39|13:M13,19 H35",
        "dividido" to "M17,10 H13 Q6,10 6,17 V31 Q6,38 13,38 H17 M31,10 H35 Q42,10 42,17 V31 Q42,38 35,38 H31|M24,14 V34",
        "foto" to "M7,16 V13 Q7,7 13,7 H16 M32,7 H35 Q41,7 41,13 V16 M41,32 V35 Q41,41 35,41 H32 M16,41 H13 Q7,41 7,35 V32|M16,17 Q24,19 32,17 M24,18 V32",
        "numeros" to "6.6:M10,10h.01M24,10h.01M38,10h.01M10,24h.01M38,24h.01M10,38h.01M24,38h.01M38,38h.01|9:M24,24h.01",
        "letra" to "M5,38 L15.5,10 L26,38 M9,29 H22|M36,24 a6.5,6.5 0 1 0 .01,0 M42.7,23 V38",
        "tactil" to "M13,10 H35 Q42,10 42,17 V31 Q42,38 35,38 H13 Q6,38 6,31 V17 Q6,10 13,10 Z M6,29 H42|7:M24,19.5h.01",
        "deshacer" to "M10,18 H28 Q40,18 40,28.5 Q40,39 28,39 H17|M18,8 L8,18 L18,28",
        "rehacer" to "M38,18 H20 Q8,18 8,28.5 Q8,39 20,39 H31|M30,8 L40,18 L30,28",
        "todo" to "M7,16 V13 Q7,7 13,7 H16 M32,7 H35 Q41,7 41,13 V16 M41,32 V35 Q41,41 35,41 H32 M16,41 H13 Q7,41 7,35 V32|11:M18,24 H30",
        "copiar" to "M31,8 H15 Q8,8 8,15 V32|F10:M24,24 H35 V35 H24 Z",
        "cortar" to "M13,7 L31,32 M35,7 L17,32|10:M13,37h.01M35,37h.01",
        "pegar" to "M14,10 Q9,11 9,16 V35 Q9,41 15,41 H33 Q39,41 39,35 V16 Q39,11 34,10|M24,20 V32 M17.5,26.5 L24,33 L30.5,26.5|8:M20,10 H28",
        "portapapeles" to "M14,10 Q9,11 9,16 V35 Q9,41 15,41 H33 Q39,41 39,35 V16 Q39,11 34,10|M18,23 H30 M18,31.5 H25|8:M20,10 H28",
        "autocorregir" to "M22,8 a8.5,8.5 0 1 0 .01,0 M31,8 V26|M7,39 Q12.5,32 18,39 T29,39 T41,38",
        "incognito" to "M6,18 Q24,37 42,18|M12,28 L8,34 M24,31 V39 M36,28 L40,34",
        "corregir" to "M7,11 Q22,13 37,11 M7,23 H25 M7,35 H15|M22,33 L29,40 L42,25",
        "cara" to "M24,6.5 a17.5,17.5 0 1 0 .01,0|5.4:M17.5,19.5h.01M30.5,19.5h.01|M15.5,28 Q24,36 32.5,28",
        "traducir" to "M5,41 L14.5,18 L24,41 M9,34 H20|M27,8 Q34,10 42,8 M28,20 C24,27 30,28 35,28 Q39,28 43,26",
        "ajustes" to "M7,15 H41 M7,33 H41|11:M31,15h.01M17,33h.01",
        "tamano" to "M27,8 H34 Q40,8 40,14 V21 M21,40 H14 Q8,40 8,34 V27|M31,17 L17,31",
        "fijar" to "M12,28 Q24,25 36,28 M24,27 V42|F5:M19,9 H29 L28,18 H20 Z",
        "editar" to "M8,41 Q24,38 40,41|9:M35,10 L18,29",
        "papelera" to "M11,19 L13,35 Q14,41 20,41 H28 Q34,41 35,35 L37,19|M8,11 Q24,7 40,11",
        "elegir" to "M24,6.5 a17.5,17.5 0 1 0 .01,0|M16,24.5 L22,30.5 L32.5,18",
        "palabra" to "M8,10 V38 M40,10 V38|13:M19,24 H29",
        "vacio" to "M24,6.5 a17.5,17.5 0 1 0 .01,0",
        "cerrar" to "M11,11 Q24,22 37,37|M37,11 Q26,22 11,37",
        "buscar" to "M21,7 a13,13 0 1 0 .01,0|6.5:M32,32 L40,40",
        "listo" to "5.6:M9,25 L19,35 L40,12",
        "reciente" to "M24,6.5 a17.5,17.5 0 1 0 .01,0|M24,14 V24.5 L31,29",
        "gente" to "M7,41 Q9,28 24,28 Q39,28 41,41|14:M24,14h.01",
        "hoja" to "M13,34 Q4,10 40,8 Q41,42 13,34 Z|M7,42 L27,21",
        "comida" to "M6,23 H42 Q41,40 24,40 Q7,40 6,23 Z|M18,6 Q22,10.5 18,15 M29,6 Q33,10.5 29,15",
        "viaje" to "M5,39 L18,17 L26,29 L31,23 L43,39 Z|9:M35,11h.01",
        "balon" to "M24,6.5 a17.5,17.5 0 1 0 .01,0|M14,10.5 Q28,24 14,37.5",
        "foco" to "M17,32 Q9,27 9,20 A15,14 0 0 1 39,20 Q39,27 31,32 Z|M18,41 Q24,43 30,41",
        "signo" to "M18,7 L13,41 M35,7 L30,41|M8,18 H41 M6,31 H39",
        "bandera" to "M10,7 V42|M10,10 Q18,5 25,10 T40,10 V26 Q33,31 25,26 T10,26",
        "carita" to "7:M12,16h.01M12,32h.01|M27,8 Q40,24 27,40",
        "omega" to "M18,36 Q8,30 8,20 A16,14 0 0 1 40,20 Q40,30 30,36|M8,41 H18 V36 M40,41 H30 V36",
        "volver" to "M9,24 H40|M20,12 L8,24 L20,36",
        "lado" to "M20,24 H40|M20,12 L8,24 L20,36",
        "ancho" to "M14,24 H34|M15,14 L6,24 L15,34 M33,14 L42,24 L33,34",
        "esquina" to "M17,40 L40,17|M31,40 L40,31",
        "opacidad" to "M24,6.5 a17.5,17.5 0 1 0 .01,0|F2:M24,13 A11,11 0 0 1 24,35 Z",
    )

    private class Parte(val camino: Path, val ancho: Float, val rellena: Boolean)

    private fun partes(s: String) = s.split('|').filter { it.isNotEmpty() }.map {
        val pre = it.substringBefore(':', "")
        Parte(PathParser.createPathFromPathData(it.substringAfter(':')), pre.removePrefix("F").toFloatOrNull() ?: 4.6f, pre.startsWith("F"))
    }

    private class Trazo(dibujo: String, d: Float) : Drawable() {
        private val lado = Math.round(24 * d)
        private val partes = partes(dibujo)
        private var filtro: ColorFilter? = null
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

        override fun draw(c: Canvas) {
            val l = minOf(bounds.width(), bounds.height()) / 48f
            c.save()
            c.translate(bounds.exactCenterX() - 24 * l, bounds.exactCenterY() - 24 * l)
            c.scale(l, l)
            for (x in partes) {
                p.strokeWidth = x.ancho
                p.style = if (x.rellena) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
                c.drawPath(x.camino, p)
            }
            c.restore()
        }
        override fun getIntrinsicWidth() = lado
        override fun getIntrinsicHeight() = lado
        override fun setAlpha(a: Int) { p.alpha = a; invalidateSelf() }
        override fun setColorFilter(f: ColorFilter?) { filtro = f; p.colorFilter = f; invalidateSelf() }
        override fun getColorFilter() = filtro
        override fun setTintList(t: ColorStateList?) {
            p.colorFilter = filtro ?: t?.let { PorterDuffColorFilter(it.defaultColor, PorterDuff.Mode.SRC_IN) }
            invalidateSelf()
        }
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
