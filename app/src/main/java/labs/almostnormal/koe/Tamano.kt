// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.settings.findIndexOfDefaultSetting
import helium314.keyboard.latin.utils.prefs
import kotlin.math.abs

/** Cambiar el tamaño arrastrando los bordes: arriba el alto, a los lados el margen. Cubre las teclas mientras está abierto. */
class Tamano(c: Context, a: AttributeSet?) : FrameLayout(c, a) {
    private enum class Borde { ARRIBA, IZQUIERDA, DERECHA }
    private val d = resources.displayMetrics.density
    private val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
    private val marco = RectF()
    private val trazo = android.graphics.Path()
    private var agarrado: Borde? = null
    private var x0 = 0f; private var y0 = 0f
    private var alto0 = 1f; private var lado0 = 0f; private var altoPx = 1
    private var alto = 1f; private var lado = 0f
    private var ultima = 0L
    private val aplica = Runnable { aplicar() }
    private val botones = LinearLayout(c)

    init {
        setWillNotDraw(false)
        isClickable = true
        addView(botones, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        contentDescription = c.getString(R.string.koe_tamano_como)
    }

    override fun onMeasure(w: Int, h: Int) =
        if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) super.onMeasure(w, h) else setMeasuredDimension(MeasureSpec.getSize(w), 0)

    private fun horizontal() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    private fun claveAlto() = createPrefKeyForBooleanSettings(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, findIndexOfDefaultSetting(horizontal()), 1)
    private fun claveLado() = createPrefKeyForBooleanSettings(Settings.PREF_SIDE_PADDING_SCALE_PREFIX,
        findIndexOfDefaultSetting(horizontal(), Settings.getValues().mIsSplitKeyboardEnabled), 2)

    fun abrir() {
        val k = Menus.colores()
        val fondo = k.get(ColorType.MAIN_BACKGROUND)
        setBackgroundColor(ColorUtils.setAlphaComponent(fondo, 0xC8))
        botones.removeAllViews()
        botones.addView(boton(R.string.koe_restablecer) {
            context.prefs().edit { remove(claveAlto()); remove(claveLado()) }
            recarga()
        })
        botones.addView(boton(R.string.koe_listo, true) { cerrar() })
        visibility = VISIBLE
    }
    fun cerrar() { removeCallbacks(aplica); agarrado = null; visibility = GONE }

    private fun boton(texto: Int, principal: Boolean = false, alTocar: () -> Unit) = TextView(context).apply {
        val k = Menus.colores()
        setText(texto)
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15f)
        val marca = Menus.propios()
        setTextColor(k.get(if (marca && principal) ColorType.ACTION_KEY_ICON else ColorType.KEY_TEXT))
        if (marca) Menus.letra(this, 700)
        background = if (marca) Menus.ficha(d, principal, 12f) else android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 22 * d
            setColor(ColorUtils.setAlphaComponent(k.get(ColorType.KEY_BACKGROUND), 0xFF))
            setStroke((1.5f * d).toInt(), k.get(ColorType.GESTURE_TRAIL))
        }
        setPadding((20 * d).toInt(), 0, (20 * d).toInt(), 0)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (44 * d).toInt()).apply { marginStart = (6 * d).toInt(); marginEnd = marginStart }
        setOnClickListener { alTocar() }
    }

    private fun margenPx() = width * resources.getFraction(R.fraction.config_keyboard_left_padding, 1, 1)

    override fun onDraw(c: Canvas) {
        val m = Settings.getValues().mSidePaddingScale * margenPx()
        val g = 2 * d
        marco.set(maxOf(m, g), g, width - maxOf(m, g), height - g)
        pincel.color = Menus.colores().get(ColorType.GESTURE_TRAIL)
        pincel.style = Paint.Style.STROKE; pincel.strokeWidth = 2 * d
        c.drawRoundRect(marco, 10 * d, 10 * d, pincel)
        if (Menus.propios()) { // los bordes ceden donde se pueden jalar
            pincel.strokeWidth = 8 * d; pincel.strokeCap = Paint.Cap.ROUND
            val l = 26 * d; val h = 7 * d; val x = marco.centerX(); val y = marco.centerY(); val top = marco.top + 3 * d
            trazo.rewind()
            trazo.moveTo(x - l, top); trazo.quadTo(x, top + 2 * h, x + l, top)
            trazo.moveTo(marco.left + 2 * d, y - l); trazo.quadTo(marco.left + 2 * d + 2 * h, y, marco.left + 2 * d, y + l)
            trazo.moveTo(marco.right - 2 * d, y - l); trazo.quadTo(marco.right - 2 * d - 2 * h, y, marco.right - 2 * d, y + l)
            c.drawPath(trazo, pincel)
            return
        }
        pincel.style = Paint.Style.FILL
        fun asa(x: Float, y: Float, w: Float, h: Float) = c.drawRoundRect(x - w / 2, y - h / 2, x + w / 2, y + h / 2, 4 * d, 4 * d, pincel)
        asa(marco.centerX(), marco.top + 3 * d, 56 * d, 8 * d)
        asa(marco.left + 3 * d, marco.centerY(), 8 * d, 56 * d)
        asa(marco.right - 3 * d, marco.centerY(), 8 * d, 56 * d)
    }

    // los botones van por delante: solo se agarra un borde cuando el dedo cae cerca de él
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val cerca = 40 * d
                agarrado = listOf(Borde.ARRIBA to e.y, Borde.IZQUIERDA to abs(e.x - marco.left), Borde.DERECHA to abs(e.x - marco.right))
                    .filter { it.second <= cerca }.minByOrNull { it.second }?.first
                val v = Settings.getValues()
                x0 = e.rawX; y0 = e.rawY
                alto0 = v.mKeyboardHeightScale; lado0 = v.mSidePaddingScale
                alto = alto0; lado = lado0
                altoPx = height.coerceAtLeast(1)
            }
            MotionEvent.ACTION_MOVE -> {
                val borde = agarrado ?: return true
                if (borde == Borde.ARRIBA) alto = altura(alto0, altoPx, y0 - e.rawY, horizontal())
                else lado = margen(lado0, margenPx(), if (borde == Borde.IZQUIERDA) e.rawX - x0 else x0 - e.rawX)
                // rehacer el teclado tarda unos 100 ms: no más de diez veces por segundo
                removeCallbacks(aplica)
                val espera = ultima + PASO - e.eventTime
                if (espera <= 0) aplicar() else postDelayed(aplica, espera)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { removeCallbacks(aplica); if (agarrado != null) aplicar(); agarrado = null }
        }
        return true
    }

    private fun aplicar() {
        ultima = android.os.SystemClock.uptimeMillis()
        val v = Settings.getValues()
        if (alto == v.mKeyboardHeightScale && lado == v.mSidePaddingScale) return
        // al cambiar el ajuste, los valores se vuelven a leer en el acto
        context.prefs().edit { if (alto != v.mKeyboardHeightScale) putFloat(claveAlto(), alto); if (lado != v.mSidePaddingScale) putFloat(claveLado(), lado) }
        recarga()
    }
    private fun recarga() {
        KeyboardSwitcher.getInstance().reloadKeyboard()
        rootView.findViewById<View>(R.id.keyboard_view_wrapper)?.requestLayout()
        requestLayout()
        invalidate()
    }

    companion object {
        private const val PASO = 100L
        const val MARGEN_MAX = 3f

        /** [subido]: cuánto subió el dedo, en píxeles. Nunca tan bajo que no se pueda escribir ni tan alto que tape la pantalla. */
        fun altura(antes: Float, altoPx: Int, subido: Float, horizontal: Boolean): Float =
            redondea(antes * (altoPx + subido) / altoPx).coerceIn(if (horizontal) .4f else .6f, if (horizontal) .9f else 1.4f)

        fun margen(antes: Float, unidadPx: Float, adentro: Float): Float = redondea(antes + adentro / unidadPx.coerceAtLeast(1f)).coerceIn(0f, MARGEN_MAX)
        private fun redondea(x: Float) = Math.round(x * 100) / 100f
    }
}
