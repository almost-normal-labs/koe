// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.common.DefaultColors
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.nombreDeTecla
import kotlin.math.abs

/**
 * El estilo de todo el teclado. «koe.»: papel o tinta, con intro y lo elegido en bermellón.
 * «Samsung»: los grises y el azul de Samsung. Ninguno cambia la posición, el tamaño ni la letra de las teclas.
 */
object Menus {
    const val PREF = "koe_menus"
    const val PREF_DIA = "koe_tema_dia"
    const val PREF_NOCHE = "koe_tema_noche"
    const val KOE = "koe"
    const val SAMSUNG = "samsung"

    fun sonPropios(prefs: SharedPreferences) = prefs.getString(PREF, KOE) != SAMSUNG

    @JvmStatic fun propios() = Settings.getValues().mMenusPropios
    @JvmStatic fun colores(): Colors = Settings.getValues().mColoresMenus
    @JvmStatic fun tono(): Tono = Settings.getValues().mTono

    /** Los colores de un estilo, también para dibujar su muestra en los ajustes. */
    class Tono(
        val clave: String,
        val nombre: Int,
        val fondo: Long,
        val barra: Long,
        val tecla: Long,
        val funcion: Long,
        val tinta: Long,
        val gris: Long,
        val acento: Long,
        val sobre: Long = 0xFFFFFFFF,
        val onda: Long = tinta,
        val marca: Boolean = true,
    )

    val PAPEL = Tono("papel", R.string.koe_tema_papel, 0xFFEEE6D8, 0xFFF6F1E8, 0xFFFFFFFF, 0xFFDCD0BC, 0xFF1E1C20, 0xFF5A524A, 0xFFC23B22)
    val TINTA = Tono("tinta", R.string.koe_tema_tinta, 0xFF19181B, 0xFF19181B, 0xFF37343A, 0xFF262428, 0xFFF6F1E8, 0xFFC9C0B5, 0xFFD9472C)
    val NEGRO = Tono("negro", R.string.koe_tema_negro, 0xFF000000, 0xFF000000, 0xFF171618, 0xFF0C0B0D, 0xFFF6F1E8, 0xFFA39C94, 0xFFE45735)
    val RISO = Tono("riso", R.string.koe_tema_riso, 0xFF14123A, 0xFF14123A, 0xFF2A2566, 0xFF1D1A4C, 0xFFF3F0FF, 0xFFB4AEE0, 0xFFFF5C93, 0xFF14123A, 0xFFF5E65B)
    val MATCHA = Tono("matcha", R.string.koe_tema_matcha, 0xFF0B120D, 0xFF0B120D, 0xFF1F2D21, 0xFF141E16, 0xFFEFF2E0, 0xFFA5B199, 0xFFB9CF5A, 0xFF12200F)
    val LACA = Tono("laca", R.string.koe_tema_laca, 0xFF571509, 0xFF571509, 0xFF842615, 0xFF6A1C0E, 0xFFF6F1E8, 0xFFE3B8A8, 0xFFF6F1E8, 0xFFA82E17)
    val SAMSUNG_CLARO = Tono("samsung", R.string.koe_tema_samsung, 0xFFE9EAEE, 0xFFFAFAFB, 0xFFFFFFFF, 0xFFD0D2D9, 0xFF1C1C1E, 0xFF5E5E66, 0xFF2F6FED, 0xFFFFFFFF, 0xFF2F6FED, marca = false)
    val SAMSUNG_OSCURO = Tono("samsung", R.string.koe_tema_samsung, 0xFF010101, 0xFF171719, 0xFF3A3A3C, 0xFF171719, 0xFFFAFAFA, 0xFFB4B4B8, 0xFF5A93FF, 0xFFFFFFFF, 0xFF5A93FF, marca = false)

    val TEMAS_DIA = listOf(PAPEL, SAMSUNG_CLARO)
    val TEMAS_NOCHE = listOf(TINTA, NEGRO, RISO, MATCHA, LACA, SAMSUNG_OSCURO)

    fun temaDia(prefs: SharedPreferences): Tono {
        val defecto = if (sonPropios(prefs)) PAPEL.clave else SAMSUNG
        val clave = prefs.getString(PREF_DIA, defecto)
        return TEMAS_DIA.firstOrNull { it.clave == clave } ?: PAPEL
    }

    fun temaNoche(prefs: SharedPreferences): Tono {
        val defecto = if (sonPropios(prefs)) NEGRO.clave else SAMSUNG
        val clave = prefs.getString(PREF_NOCHE, defecto)
        return TEMAS_NOCHE.firstOrNull { it.clave == clave } ?: NEGRO
    }

    fun temaActual(prefs: SharedPreferences, noche: Boolean): Tono = if (noche) temaNoche(prefs) else temaDia(prefs)

    fun teclado(t: Tono, estilo: String, bordes: Boolean, imagen: Drawable?): Colors = t.run {
        DefaultColors(estilo, bordes, acento.toInt(), fondo.toInt(), tecla.toInt(), funcion.toInt(), tecla.toInt(), tinta.toInt(), gris.toInt(),
            spaceBarText = tinta.toInt(), keyboardBackground = imagen, stripBackgroundOverride = if (imagen == null) barra.toInt() else null,
            marca = true, actionKeyIconOverride = sobre.toInt())
    }

    /** Claro u oscuro según el teclado y el tema elegido de koe. */
    fun crea(teclado: Colors, prefs: SharedPreferences? = null): Colors {
        val claro = ColorUtils.calculateLuminance(teclado.get(ColorType.MAIN_BACKGROUND) or 0xFF000000.toInt()) > .4
        val t = if (prefs != null) temaActual(prefs, !claro).takeIf { it.marca } else null
        if (t != null) {
            val ficha = if (claro) t.tecla else ColorUtils.blendARGB(t.fondo.toInt(), t.tecla.toInt(), .72f).toLong() and 0xFFFFFFFFL
            val borde = if (claro) ColorUtils.blendARGB(t.barra.toInt(), t.funcion.toInt(), .42f).toLong() and 0xFFFFFFFFL
                else ColorUtils.blendARGB(t.tecla.toInt(), t.tinta.toInt(), .10f).toLong() and 0xFFFFFFFFL
            return paleta(teclado, t.acento, t.barra, ficha, borde, t.tinta, t.gris, t.sobre)
        }
        return if (claro) paleta(teclado, 0xFFC23B22, 0xFFF6F1E8, 0xFFFFFFFF, 0xFFEFE8DB, 0xFF1E1C20, 0xFF5A524A, 0xFFFFFFFF)
        else paleta(teclado, 0xFFE45735, 0xFF000000, 0xFF141315, 0xFF232226, 0xFFF6F1E8, 0xFFA39C94, 0xFFFFFFFF)
    }

    private fun paleta(teclado: Colors, acento: Long, papel: Long, ficha: Long, borde: Long, tinta: Long, gris: Long, sobre: Long): Colors = DefaultColors(
        teclado.themeStyle, true, acento.toInt(), papel.toInt(), ficha.toInt(), borde.toInt(), ficha.toInt(), tinta.toInt(), gris.toInt(),
        spaceBarText = tinta.toInt(), menus = true, actionKeyIconOverride = sobre.toInt())

    /** Fondo de una casilla o de un botón: cuadro de papel con borde fino, o bermellón si es lo elegido. */
    fun ficha(d: Float, elegida: Boolean, radio: Float = 14f) = GradientDrawable().apply {
        val k = colores()
        cornerRadius = radio * d
        if (elegida) setColor(k.get(ColorType.GESTURE_TRAIL))
        else { setColor(k.get(ColorType.KEY_BACKGROUND)); setStroke(maxOf(1, d.toInt()), k.get(ColorType.FUNCTIONAL_KEY_BACKGROUND)) }
    }

    /** El portapapeles y los emojis dejan ver el fondo del teclado: con la marca llevan el suyo. Uno nuevo: el del XML se comparte y guarda el tinte del tema anterior. */
    fun fondo(v: android.view.View) { if (propios()) v.background = android.graphics.drawable.ColorDrawable(colores().get(ColorType.MAIN_BACKGROUND)) }

    /** La pestaña elegida. */
    fun pestana(fondo: Drawable?, icono: android.widget.ImageView? = null) {
        val k = colores()
        k.setColor(fondo, if (propios()) ColorType.GESTURE_TRAIL else ColorType.TOOL_BAR_EXPAND_KEY_BACKGROUND)
        if (propios()) icono?.setColorFilter(k.get(ColorType.ACTION_KEY_ICON))
    }

    private var dela: Typeface? = null
    private var albert: Typeface? = null
    @JvmStatic fun titulo(t: TextView) { if (dela == null) dela = ResourcesCompat.getFont(t.context, R.font.dela_gothic_one); t.typeface = dela }
    @JvmStatic fun letra(t: TextView, peso: Int = 600) {
        if (albert == null) albert = ResourcesCompat.getFont(t.context, R.font.albert_sans)
        t.typeface = albert
        t.fontVariationSettings = "'wght' $peso"
    }

    /** Los nombres largos de la base no caben en una casilla. */
    fun nombre(t: ToolbarKey, c: Context): String = when (t) {
        ToolbarKey.HANDWRITING -> R.string.koe_n_mano
        ToolbarKey.ONE_HANDED -> R.string.koe_n_una_mano
        ToolbarKey.SPLIT -> R.string.koe_n_dividido
        ToolbarKey.OCR -> R.string.koe_n_foto
        ToolbarKey.NUMPAD -> R.string.koe_n_numeros
        ToolbarKey.FONT_STYLE -> R.string.koe_n_letra
        ToolbarKey.TEXT_EDIT -> R.string.koe_n_editar
        ToolbarKey.INCOGNITO -> R.string.koe_incognito
        else -> null
    }?.let { c.getString(it) } ?: nombreDeTecla(t, c)
}

/** El logo, こ, sobre su cuadro. En el dictado los dos trazos se abren y se cierran con la voz. */
class Ko(private val fondo: Int, private val tinta: Int) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; strokeWidth = 12f }
    private val arriba = Path().apply { moveTo(30f, 27f); quadTo(50f, 31f, 70f, 26f); quadTo(67f, 34f, 59f, 39f) }
    private val abajo = Path().apply { moveTo(29f, 56f); cubicTo(20f, 69f, 32f, 74f, 50f, 74f); quadTo(63f, 74f, 74f, 69f) }
    private var meta = 0f
    private var abre = 0f

    /** [n]: volumen de la voz, de 0 a 1. */
    fun nivel(n: Float) { meta = n.coerceIn(0f, 1f); invalidateSelf() }

    override fun draw(c: Canvas) {
        if (abs(meta - abre) > .01f) { abre += (meta - abre) * .25f; invalidateSelf() } else abre = meta
        val b = bounds
        c.save()
        c.translate(b.left.toFloat(), b.top.toFloat())
        c.scale(b.width() / 100f, b.height() / 100f)
        p.style = Paint.Style.FILL; p.color = fondo
        c.drawRoundRect(0f, 0f, 100f, 100f, 28f, 28f, p)
        p.style = Paint.Style.STROKE; p.color = tinta
        c.translate(0f, -7f * abre); c.drawPath(arriba, p)
        c.translate(0f, 15f * abre); c.drawPath(abajo, p)
        c.restore()
    }
    override fun setAlpha(a: Int) { p.alpha = a }
    override fun setColorFilter(f: ColorFilter?) { p.colorFilter = f }
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}
