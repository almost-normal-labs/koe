// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.isVisible
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.FloatingKeyboardManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.ToolbarKey.*
import helium314.keyboard.latin.utils.createToolbarKey
import helium314.keyboard.latin.utils.getCodeForToolbarKey
import helium314.keyboard.latin.utils.getEnabledToolbarKeys
import helium314.keyboard.latin.utils.nombreDeTecla
import helium314.keyboard.latin.utils.prefs

/** Lo que abre «···»: el resto de las funciones, con su nombre, encima de las teclas. Manteniendo un botón se cambia de lugar. */
class Panel(c: Context, a: AttributeSet?) : ScrollView(c, a) {
    private var codigo: (Int) -> Unit = {}
    private val casillas = mutableMapOf<ToolbarKey, View>()
    private var marcada: View? = null

    init { isClickable = true; isFillViewport = true }

    /** Nunca agranda el teclado: ocupa justo lo que ocupan las teclas. */
    override fun onMeasure(w: Int, h: Int) =
        if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) super.onMeasure(w, h) else setMeasuredDimension(MeasureSpec.getSize(w), 0)

    fun alternar(codigo: (Int) -> Unit) {
        if (isVisible) { isVisible = false; return }
        this.codigo = codigo
        llenar()
        scrollTo(0, 0)
        isVisible = true
    }

    private var alCerrar: (() -> Unit)? = null
    override fun setVisibility(v: Int) {
        super.setVisibility(v)
        if (v != VISIBLE) { alCerrar?.invoke(); alCerrar = null }
    }

    /** Las sugerencias que no cupieron, debajo de las otras y en sus mismas tres columnas. */
    fun palabras(lista: List<SuggestedWordInfo>, modelo: TextView, boton: ImageButton, alElegir: (SuggestedWordInfo) -> Unit) {
        casillas.clear()
        removeAllViews()
        val k = Settings.getValues().mColors
        k.setBackground(this, ColorType.STRIP_BACKGROUND)
        fun u(x: Float) = Math.round(x * (parent as View).width / 923f)
        val columna = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        for (grupo in lista.chunked(3)) {
            val fila = LinearLayout(context).apply { setPadding(u(BarraHerramientas.PALABRAS), 0, 0, 0) }
            for (w in grupo) fila.addView(TextView(context).apply {
                text = w.mWord
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
                typeface = modelo.typeface
                setTextSize(TypedValue.COMPLEX_UNIT_PX, modelo.textSize)
                setTextColor(k.get(ColorType.SUGGESTED_WORD))
                setBackgroundResource(R.drawable.koe_pulsado)
                isHapticFeedbackEnabled = false
                setOnClickListener {
                    AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, it, HapticEvent.KEY_PRESS)
                    this@Panel.isVisible = false
                    alElegir(w)
                }
            }, LinearLayout.LayoutParams(u(BarraHerramientas.COLUMNA), u(106f)))
            columna.addView(fila)
        }
        addView(columna)
        scrollTo(0, 0)
        BarraHerramientas.redondo(boton)
        alCerrar = { boton.setBackgroundResource(R.drawable.koe_pulsado) }
        isVisible = true
    }

    /** La misma cuadrícula, para elegir qué hace un botón. */
    fun elegir(titulo: Int, teclas: List<ToolbarKey>, actual: ToolbarKey, alElegir: (ToolbarKey) -> Unit) {
        casillas.clear()
        cuadricula(context.getString(titulo), null, teclas.map { t ->
            casilla(createToolbarKey(context, t).also { Iconos.pon(it, t); fondo(it, t == actual); if (t == actual) it.setColorFilter(Menus.colores().get(ColorType.ACTION_KEY_ICON)) }, nombre(t)) { isVisible = false; alElegir(t) }
        })
        scrollTo(0, 0)
        isVisible = true
    }

    private fun dp(x: Float) = Math.round(x * resources.displayMetrics.density)
    private fun nombre(t: ToolbarKey) = if (Menus.propios()) Menus.nombre(t, context) else nombreDeTecla(t, context)

    /** Con la marca, una ficha de papel; si no, el círculo gris de la barra. */
    private fun fondo(b: ImageButton, elegido: Boolean = false) {
        if (!Menus.propios()) { BarraHerramientas.redondo(b, elegido); return }
        b.background = Menus.ficha(resources.displayMetrics.density, elegido)
        val k = Menus.colores()
        b.drawable?.mutate()
        b.setColorFilter(k.get(if (elegido) ColorType.ACTION_KEY_ICON else ColorType.KEY_TEXT))
        val p = dp(8f); b.setPadding(p, p, p, p)
    }

    private fun teclas(): Pair<List<ToolbarKey>, List<ToolbarKey>> {
        val puestas = getEnabledToolbarKeys(context.prefs())
        val voz = if (Boton.elegido(context) == VOICE) emptyList() else listOf(VOICE)
        return puestas.take(5) to (puestas.drop(5) + (voz + RESTO).filterNot { it in puestas }).distinct()
    }

    private fun llenar() {
        casillas.clear()
        val vistas = teclas().second.map { t ->
            val icono = createToolbarKey(context, t)
            Iconos.pon(icono, t)
            if (Menus.propios()) fondo(icono, icono.isActivated && t in SE_ENCIENDEN)
            else { fondo(icono); helium314.keyboard.latin.utils.setToolbarButtonActivatedState(icono) }
            casilla(icono, nombre(t)) { isVisible = false; codigo(getCodeForToolbarKey(t)) }.also { v ->
                casillas[t] = v
                Campo.aplica(v, t)
                v.setOnLongClickListener { arrastra(t, v); true }
            }
        }.toMutableList()
        if (!FloatingKeyboardManager.isFloatingMode(context) && !Settings.getValues().mOneHandedModeEnabled) { // esos dos modos tienen su propio ajuste
            val icono = ImageButton(context).apply {
                setImageResource(R.drawable.koe_tamano)
                Iconos.pon(this, "tamano")
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                Settings.getValues().mColors.setColor(this, ColorType.TOOL_BAR_KEY)
                fondo(this)
            }
            vistas.add(minOf(vistas.size, 6), casilla(icono, context.getString(R.string.koe_tamano)) {
                isVisible = false
                rootView.findViewById<Tamano>(R.id.koe_tamano)?.abrir()
            })
        }
        if (Menus.propios()) cuadricula(context.getString(R.string.koe_mas_funciones), context.getString(R.string.koe_mover), vistas)
        else cuadricula(context.getString(R.string.koe_ordenar), null, vistas)
    }

    private fun cuadricula(titulo: String, ayuda: String?, vistas: List<View>) {
        removeAllViews()
        val k = Menus.colores()
        k.setBackground(this, ColorType.MAIN_BACKGROUND)
        val columna = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8f), dp(8f), dp(8f), dp(8f)) }
        if (Menus.propios()) columna.addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8f), 0, dp(8f), dp(6f))
            addView(letrero(titulo, 16f).apply { Menus.titulo(this); gravity = Gravity.START }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            if (ayuda != null) addView(letrero(ayuda, 12f).apply { setTextColor(k.get(ColorType.KEY_HINT_TEXT)) })
        })
        else columna.addView(letrero(titulo, 12.5f).apply { alpha = .7f; setPadding(0, 0, 0, dp(10f)) })
        for (grupo in vistas.chunked(COLUMNAS)) {
            val fila = LinearLayout(context)
            for (i in 0 until COLUMNAS) fila.addView(grupo.getOrNull(i) ?: View(context), LinearLayout.LayoutParams(0, dp(76f), 1f))
            columna.addView(fila)
        }
        addView(columna)
    }

    private fun letrero(s: String, medida: Float) = TextView(context).apply {
        text = s
        gravity = Gravity.CENTER_HORIZONTAL
        maxLines = 2
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, medida)
        setTextColor(Menus.colores().get(ColorType.KEY_TEXT))
        if (Menus.propios()) Menus.letra(this)
    }

    private fun casilla(icono: ImageButton, nombre: String, alTocar: () -> Unit): View {
        icono.isClickable = false; icono.isFocusable = false
        icono.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            contentDescription = nombre
            isHapticFeedbackEnabled = false
            addView(icono, LinearLayout.LayoutParams(dp(40f), dp(40f)))
            addView(letrero(nombre, 11.5f).apply { setPadding(dp(2f), dp(3f), dp(2f), 0) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            setOnClickListener {
                AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, it, HapticEvent.KEY_PRESS)
                alTocar()
            }
        }
    }

    /** También la usan los cinco botones de la barra mientras el panel está abierto. */
    fun arrastra(t: ToolbarKey, v: View) {
        AudioAndHapticFeedbackManager.getInstance().performHapticFeedback(v, HapticEvent.KEY_LONG_PRESS)
        val barra = (rootView.findViewById<ViewGroup>(R.id.toolbar)?.children ?: emptySequence())
            .mapNotNull { b -> (b.tag as? ToolbarKey)?.let { it to b } }.toList()
        val destinos = barra + casillas.toList()
        fun bajo(x: Int, y: Int) = destinos.firstOrNull { it.first != t && Orden.zona(it.second).contains(x, y) }
        fun marca(d: View?) {
            if (d === marcada) return
            marcada?.apply { scaleX = 1f; scaleY = 1f }
            marcada = d?.apply { scaleX = 1.18f; scaleY = 1.18f }
        }
        Orden.arrastra(v, { x, y -> marca(bajo(x, y)?.second) }) { x, y, vale ->
            marca(null)
            val destino = if (vale) bajo(x, y)?.first else null
            if (destino != null) {
                val (arriba, abajo) = teclas()
                Orden.guarda(context.prefs(), Orden.mueve(arriba + abajo, arriba.size, t, destino)) // la barra se rehace sola al cambiar el ajuste
                AudioAndHapticFeedbackManager.getInstance().performHapticFeedback(this, HapticEvent.KEY_PRESS)
                val y0 = scrollY
                llenar()
                post { scrollTo(0, y0) }
            }
        }
    }

    private companion object {
        const val COLUMNAS = 4
        val SE_ENCIENDEN = setOf(INCOGNITO, ONE_HANDED, SPLIT, AUTOCORRECT)
        val RESTO = listOf(HANDWRITING, GIF, TEXT_EDIT, ONE_HANDED, FLOATING, SPLIT, OCR, NUMPAD, FONT_STYLE, TOUCHPAD, UNDO, REDO,
            SELECT_ALL, COPY, CUT, PASTE, AUTOCORRECT, INCOGNITO, PROOFREAD, EMOJI, TRANSLATE, CLIPBOARD, SETTINGS)
    }
}
