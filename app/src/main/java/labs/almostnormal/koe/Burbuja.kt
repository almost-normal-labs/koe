// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import kotlin.math.max
import kotlin.math.min

/**
 * Hoja flotante de dos líneas sobre la barra de voz (propuesta «Burbuja»).
 * Mantiene estable el texto ya confirmado y anima suavemente el resaltado coral sobre las palabras pendientes.
 */
class Burbuja @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : FrameLayout(c, a) {
    private val tarjeta = FrameLayout(c)
    private val texto = TextoBurbuja(c)
    private var visible = false
    private var alCambiarAltura: Runnable? = null

    init {
        val d = resources.displayMetrics.density
        setPadding((10 * d).toInt(), (4 * d).toInt(), (10 * d).toInt(), (6 * d).toInt())
        clipToPadding = false
        clipChildren = false
        tarjeta.setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
        tarjeta.addView(texto, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(tarjeta, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        aplicaTema()
        visibility = GONE
    }

    fun alCambiarAltura(r: Runnable?) { alCambiarAltura = r }

    private fun aplicaTema() {
        val d = resources.displayMetrics.density
        val k = Menus.colores()
        val t = Menus.tono()
        val fondoBase = if (Menus.propios()) t.fondo.toInt() else k.get(ColorType.MAIN_BACKGROUND)
        val teclaBase = if (Menus.propios()) t.tecla.toInt() else k.get(ColorType.KEY_BACKGROUND)
        val acento = if (Menus.propios()) t.acento.toInt() else k.get(ColorType.GESTURE_TRAIL)
        val tinta = if (Menus.propios()) t.tinta.toInt() else k.get(ColorType.KEY_TEXT)
        val claro = ColorUtils.calculateLuminance(fondoBase or 0xFF000000.toInt()) > .4
        val fondoTarjeta = if (claro) ColorUtils.blendARGB(teclaBase, fondoBase, .18f)
            else ColorUtils.blendARGB(fondoBase, teclaBase, .62f)
        val borde = ColorUtils.setAlphaComponent(acento, if (claro) 64 else 78)

        tarjeta.background = GradientDrawable().apply {
            cornerRadius = 18f * d
            setColor(fondoTarjeta)
            setStroke(max(1, d.toInt()), borde)
        }
        tarjeta.elevation = 4f * d
        texto.colores(tinta, acento, claro)
    }

    /** Actualiza el texto parcial en vivo; muestra la hoja en cuanto hay contenido. */
    fun actualizar(parcial: String) {
        val limpio = parcial.trim()
        if (limpio.isEmpty()) {
            if (visible) ocultar(animar = true)
            return
        }
        if (!visible) {
            aplicaTema()
            visible = true
            animate().cancel()
            val d = resources.displayMetrics.density
            alpha = 0f
            translationY = 6f * d
            visibility = VISIBLE
            post { alCambiarAltura?.run() }
            animate().alpha(1f).translationY(0f).setDuration(150L).setInterpolator(DecelerateInterpolator()).start()
        }
        texto.actualiza(limpio, final = false)
    }

    /** Confirma visualmente la frase (recoge el resaltado coral) y desvanece la hoja. */
    fun confirmar(frase: String) {
        if (!visible) return
        val limpio = frase.trim()
        if (limpio.isNotEmpty()) texto.actualiza(limpio, final = true)
        visible = false
        animate().cancel()
        animate().alpha(0f).setStartDelay(90L).setDuration(150L).withEndAction {
            if (!visible) {
                texto.limpia()
                visibility = GONE
                alCambiarAltura?.run()
            }
        }.start()
    }

    /** Oculta la hoja al cancelar o al terminar sin texto. */
    fun ocultar(animar: Boolean) {
        animate().cancel()
        visible = false
        if (!animar || visibility != VISIBLE) {
            texto.limpia()
            alpha = 1f
            translationY = 0f
            visibility = GONE
            alCambiarAltura?.run()
            return
        }
        animate().alpha(0f).setDuration(120L).withEndAction {
            if (!visible) {
                texto.limpia()
                alpha = 1f
                translationY = 0f
                visibility = GONE
                alCambiarAltura?.run()
            }
        }.start()
    }

    private class TextoBurbuja(c: Context) : View(c) {
        private val d = resources.displayMetrics.density
        private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 15f, resources.displayMetrics)
            typeface = ResourcesCompat.getFont(c, R.font.albert_sans)
        }
        private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private val curvo = DecelerateInterpolator()

        private var tinta = 0xFFF6F1E8.toInt()
        private var acento = 0xFFE45735.toInt()
        private var claro = false

        private var completo = ""
        private var palabrasPrevias = emptyList<String>()
        private var confirmadas = 0
        private var corteConfirmado = 0
        private var layout: StaticLayout? = null

        // Animación suave de opacidad de lo pendiente y scroll vertical de 2 líneas
        private var cambioT = 0L
        private var scrollActual = 0f
        private var scrollMeta = 0f
        private var scrollDesde = 0f
        private var scrollT = 0L

        // Animación suave del resaltado coral (por última línea / bloque pendiente)
        private var pillAlpha = 0f
        private var pillAlphaMeta = 0f
        private var pillAlphaDesde = 0f
        private var pillT = 0L

        private val altoLinea: Int get() = (paint.fontMetricsInt.let { it.descent - it.ascent } + (4 * d).toInt())

        init {
            Hz.pide(this)
        }

        fun colores(tinta: Int, acento: Int, claro: Boolean) {
            this.tinta = tinta
            this.acento = acento
            this.claro = claro
            paint.color = tinta
            invalidate()
        }

        fun limpia() {
            completo = ""
            palabrasPrevias = emptyList()
            confirmadas = 0
            corteConfirmado = 0
            layout = null
            scrollActual = 0f
            scrollMeta = 0f
            pillAlpha = 0f
            pillAlphaMeta = 0f
            invalidate()
        }

        fun actualiza(nuevo: String, final: Boolean) {
            val ahora = AnimationUtils.currentAnimationTimeMillis()
            val palabras = nuevo.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (final) {
                confirmadas = palabras.size
            } else {
                // Una palabra se confirma solo cuando dos resultados seguidos coinciden,
                // dejando al menos la última palabra como hipótesis viva.
                var iguales = 0
                val lim = min(palabrasPrevias.size, palabras.size)
                while (iguales < lim && palabrasPrevias[iguales] == palabras[iguales]) iguales++
                val tope = max(0, palabras.size - 1)
                confirmadas = if (palabras.size < confirmadas) min(iguales, tope)
                    else max(min(confirmadas, iguales), min(iguales, tope))
            }
            palabrasPrevias = palabras
            completo = nuevo
            corteConfirmado = indiceDeCorte(nuevo, confirmadas)

            cambioT = ahora
            val quierePill = if (corteConfirmado < completo.length) 1f else 0f
            if (quierePill != pillAlphaMeta) {
                pillAlphaDesde = pillAlpha
                pillAlphaMeta = quierePill
                pillT = ahora
            }

            construyeLayout(width)
            ajustaScroll(ahora)
            postInvalidateOnAnimation()
        }

        private fun indiceDeCorte(texto: String, nPalabras: Int): Int {
            if (nPalabras <= 0) return 0
            var i = 0
            var vistas = 0
            val len = texto.length
            while (i < len && vistas < nPalabras) {
                while (i < len && texto[i].isWhitespace()) i++
                if (i >= len) break
                while (i < len && !texto[i].isWhitespace()) i++
                vistas++
            }
            while (i < len && texto[i].isWhitespace()) i++
            return i
        }

        private fun construyeLayout(ancho: Int) {
            if (ancho <= 0 || completo.isEmpty()) {
                layout = null
                return
            }
            layout = StaticLayout.Builder.obtain(completo, 0, completo.length, paint, ancho)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f * d, 1f)
                .setIncludePad(false)
                .build()
        }

        private fun ajustaScroll(ahora: Long) {
            val l = layout ?: return
            val altoVisible = altoLinea * 2
            val meta = max(0f, (l.height - altoVisible).toFloat())
            if (meta != scrollMeta) {
                scrollDesde = scrollActual
                scrollMeta = meta
                scrollT = ahora
            }
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val w = MeasureSpec.getSize(widthMeasureSpec)
            setMeasuredDimension(w, altoLinea * 2)
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w != oldw) {
                construyeLayout(w)
                ajustaScroll(AnimationUtils.currentAnimationTimeMillis())
            }
        }

        override fun onDraw(canvas: Canvas) {
            val l = layout ?: return
            val ahora = AnimationUtils.currentAnimationTimeMillis()
            val anim = ValueAnimator.areAnimatorsEnabled()
            var sigue = false

            // 1. Scroll vertical suave hacia las 2 últimas líneas
            if (!anim || scrollT == 0L) {
                scrollActual = scrollMeta
            } else {
                val p = ((ahora - scrollT) / 200f).coerceIn(0f, 1f)
                scrollActual = scrollDesde + (scrollMeta - scrollDesde) * curvo.getInterpolation(p)
                if (p < 1f) sigue = true
            }

            // 2. Opacidad del resaltado coral
            if (!anim || pillT == 0L) {
                pillAlpha = pillAlphaMeta
            } else {
                val p = ((ahora - pillT) / 160f).coerceIn(0f, 1f)
                pillAlpha = pillAlphaDesde + (pillAlphaMeta - pillAlphaDesde) * curvo.getInterpolation(p)
                if (p < 1f) sigue = true
            }

            // 3. Fundido corto al aparecer/corregir la parte pendiente
            val fadePendiente = if (!anim) 1f else {
                val p = ((ahora - cambioT) / 150f).coerceIn(0f, 1f)
                if (p < 1f) sigue = true
                0.55f + 0.45f * curvo.getInterpolation(p)
            }

            canvas.save()
            canvas.clipRect(0, 0, width, height)
            canvas.translate(0f, -scrollActual)

            val padX = 4f * d
            val padY = 1.5f * d
            val radio = 6f * d

            // Dibujar resaltado coral suave detrás del tramo pendiente (puede cruzar 1 o 2 líneas)
            if (pillAlpha > 0.01f && corteConfirmado < completo.length) {
                val alphaBase = if (claro) 44 else 62
                pillPaint.color = ColorUtils.setAlphaComponent(acento, (alphaBase * pillAlpha).toInt().coerceIn(0, 255))
                val lineaIni = l.getLineForOffset(corteConfirmado)
                val lineaFin = l.getLineForOffset(completo.length)
                for (ln in lineaIni..lineaFin) {
                    val ini = if (ln == lineaIni) corteConfirmado else l.getLineStart(ln)
                    val fin = if (ln == lineaFin) completo.length else l.getLineEnd(ln)
                    if (fin <= ini) continue
                    val x0 = max(0f, l.getPrimaryHorizontal(ini) - padX)
                    val x1 = min(width.toFloat(), l.getPrimaryHorizontal(fin) + padX)
                    if (x1 <= x0) continue
                    val top = l.getLineTop(ln).toFloat() + padY
                    val bot = l.getLineBottom(ln).toFloat() - padY
                    rect.set(x0, top, x1, bot)
                    canvas.drawRoundRect(rect, radio, radio, pillPaint)
                }
            }

            // Dibujar texto línea por línea: confirmado inmóvil en tinta pura; pendiente con fundido suave
            val colorPendiente = ColorUtils.blendARGB(tinta, acento, if (claro) .18f else .14f)
            for (ln in 0 until l.lineCount) {
                val ini = l.getLineStart(ln)
                val fin = l.getLineEnd(ln)
                val base = l.getLineBaseline(ln).toFloat()
                if (fin <= corteConfirmado) {
                    paint.color = tinta
                    paint.alpha = 255
                    canvas.drawText(completo, ini, fin, l.getLineLeft(ln), base, paint)
                } else if (ini >= corteConfirmado) {
                    paint.color = colorPendiente
                    paint.alpha = (255 * fadePendiente).toInt().coerceIn(0, 255)
                    canvas.drawText(completo, ini, fin, l.getLineLeft(ln), base, paint)
                } else {
                    // Línea mixta: prefijo confirmado + sufijo pendiente
                    paint.color = tinta
                    paint.alpha = 255
                    canvas.drawText(completo, ini, corteConfirmado, l.getLineLeft(ln), base, paint)
                    paint.color = colorPendiente
                    paint.alpha = (255 * fadePendiente).toInt().coerceIn(0, 255)
                    canvas.drawText(completo, corteConfirmado, fin, l.getPrimaryHorizontal(corteConfirmado), base, paint)
                }
            }
            paint.alpha = 255
            canvas.restore()

            if (sigue) postInvalidateOnAnimation()
        }
    }
}
