// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe;

import android.content.Context;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;

import helium314.keyboard.event.HapticEvent;
import helium314.keyboard.keyboard.internal.KeyboardIconsSet;
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode;
import helium314.keyboard.latin.AudioAndHapticFeedbackManager;
import helium314.keyboard.latin.R;
import helium314.keyboard.latin.common.ColorType;
import helium314.keyboard.latin.common.Colors;
import helium314.keyboard.latin.settings.Settings;
import helium314.keyboard.latin.utils.ToolbarKey;

import java.util.function.IntConsumer;

/** La franja inferior: micrófono a la izquierda y ocultar a la derecha, sobre la barra de gestos. */
public final class Pie extends FrameLayout {
    private final ImageButton mic, ocultar;
    private IntConsumer codigo = c -> {};
    private int margen;

    public Pie(final Context c, final AttributeSet a) {
        super(c, a);
        mic = boton(null, R.string.spoken_description_mic, KeyCode.VOICE_INPUT);
        ponerFuncion(Boton.elegido(c));
        mic.setOnLongClickListener(v -> {
            final Panel panel = getRootView().findViewById(R.id.koe_panel);
            if (panel == null) return false;
            AudioAndHapticFeedbackManager.Companion.getInstance().performHapticFeedback(v, HapticEvent.KEY_LONG_PRESS);
            panel.elegir(R.string.koe_boton_que, Boton.OPCIONES, funcion, t -> {
                Boton.elige(getContext(), t); ponerFuncion(t); campo();
                return kotlin.Unit.INSTANCE;
            });
            return true;
        });
        ocultar = boton(c.getDrawable(R.drawable.koe_ocultar), R.string.koe_ocultar, KeyCode.IME_HIDE_UI);
        final Colors colores = Settings.Companion.getValues().getMColors();
        colores.setColor(mic, ColorType.KEY_ICON);
        colores.setColor(ocultar, ColorType.KEY_ICON);
        // Android avisa aquí del alto de la barra de gestos o de los tres botones.
        setOnApplyWindowInsetsListener((v, in) -> { margen(Math.min(in.getInsets(WindowInsets.Type.navigationBars()).bottom, gestos() ? dp(24) : dp(60))); return in; });
    }
    private ToolbarKey funcion = ToolbarKey.VOICE;
    private void ponerFuncion(final ToolbarKey t) {
        funcion = t;
        mic.setImageDrawable(KeyboardIconsSet.Companion.getInstance().getNewDrawable(t.name(), getContext()));
        Settings.Companion.getValues().getMColors().setColor(mic, ColorType.KEY_ICON);
        mic.setContentDescription(helium314.keyboard.latin.utils.ToolbarUtilsKt.nombreDeTecla(t, getContext()));
        pulsar(mic, helium314.keyboard.latin.utils.ToolbarUtilsKt.getCodeForToolbarKey(t));
    }
    private ImageButton boton(final android.graphics.drawable.Drawable d, final int nombre, final int code) {
        final ImageButton b = new ImageButton(getContext());
        b.setImageDrawable(d);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        b.setBackgroundResource(R.drawable.koe_pulsado);
        b.setContentDescription(getContext().getString(nombre));
        b.setHapticFeedbackEnabled(true);
        pulsar(b, code);
        addView(b);
        return b;
    }
    private void pulsar(final ImageButton b, final int code) {
        b.setOnClickListener(v -> {
            AudioAndHapticFeedbackManager.Companion.getInstance().performHapticAndAudioFeedback(code, v, HapticEvent.KEY_PRESS);
            final android.view.View panel = getRootView().findViewById(R.id.koe_panel);
            if (panel != null) panel.setVisibility(GONE);
            codigo.accept(code);
        });
    }
    private boolean gestos() {
        final int id = getResources().getIdentifier("config_navBarInteractionMode", "integer", "android");
        return id != 0 && getResources().getInteger(id) == 2;
    }
    /** Se apaga donde no sirve: por ejemplo, el micrófono en contraseñas y números. */
    public void campo() { Campo.aplica(mic, funcion); }
    public void alPulsar(final IntConsumer c) { codigo = c; }
    private void margen(final int px) { if (px != margen) { margen = px; requestLayout(); } }
    private int dp(final float x) { return Math.round(x * getResources().getDisplayMetrics().density); }

    /** En horizontal hay sitio a los lados de las teclas: los botones suben ahí y la franja casi desaparece, como en Samsung. */
    private boolean aLosLados;
    private final android.view.ViewTreeObserver.OnPreDrawListener vigia = () -> {
        final android.view.View teclas = getRootView().findViewById(R.id.keyboard_view);
        final boolean si = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE
                && teclas instanceof helium314.keyboard.keyboard.MainKeyboardView m && m.isShown() && m.getKeyboard() != null
                && m.getKeyboard().getMOccupiedWidth() == getWidth() && hueco(m.getKeyboard()) >= dp(52);
        if (si == aLosLados) return true;
        aLosLados = si;
        final android.widget.LinearLayout.LayoutParams p = (android.widget.LinearLayout.LayoutParams) getLayoutParams();
        p.topMargin = si ? -dp(48) : 0;
        setLayoutParams(p);
        return false;
    };
    private helium314.keyboard.keyboard.Keyboard medido;
    private int margenTeclas;
    private int hueco(final helium314.keyboard.keyboard.Keyboard k) {
        if (k == medido) return margenTeclas;
        medido = k;
        int x = Integer.MAX_VALUE;
        for (final helium314.keyboard.keyboard.Key t : k.getSortedKeys()) if (!t.isSpacer()) x = Math.min(x, t.getX());
        return margenTeclas = x;
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); getViewTreeObserver().addOnPreDrawListener(vigia); }
    @Override protected void onDetachedFromWindow() { getViewTreeObserver().removeOnPreDrawListener(vigia); super.onDetachedFromWindow(); }

    @Override protected void onMeasure(final int w, final int h) {
        final int ancho = MeasureSpec.getSize(w);
        if (aLosLados) {
            final int l = MeasureSpec.makeMeasureSpec(dp(44), MeasureSpec.EXACTLY);
            mic.measure(l, l); ocultar.measure(l, l);
            setMeasuredDimension(ancho, dp(48) + Math.max(margen, dp(20)));
            return;
        }
        final boolean horizontal = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        // Medidas del teclado de Samsung en el S26 Ultra: 143 de 923 partes del ancho.
        final int alto = Math.max(horizontal ? dp(34) : Math.min(dp(60), Math.round(ancho * 143 / 923f)), margen + dp(gestos() ? 12 : 36));
        final int lado = MeasureSpec.makeMeasureSpec(dp(44), MeasureSpec.EXACTLY);
        mic.measure(lado, lado); ocultar.measure(lado, lado);
        setMeasuredDimension(ancho, alto);
    }
    @Override protected void onLayout(final boolean c, final int l, final int t, final int r, final int b) {
        if (aLosLados) {
            final int n = dp(44), x = dp(32) - n / 2;
            mic.layout(x, 0, x + n, n);
            ocultar.layout(r - l - x - n, 0, r - l - x, n);
            return;
        }
        final int ancho = r - l, lado = dp(44), y = Math.max(0, Math.min(Math.round(gestos() ? (b - t) * 84 / 143f : (b - t - margen) / 2f) - lado / 2, b - t - lado));
        final int x1 = Math.round(ancho * 122 / 923f) - lado / 2, x2 = Math.round(ancho * 800 / 923f) - lado / 2;
        mic.layout(x1, y, x1 + lado, y + lado);
        ocultar.layout(x2, y, x2 + lado, y + lado);
    }
}
