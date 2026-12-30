// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import helium314.keyboard.event.HapticEvent;
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode;
import helium314.keyboard.latin.AudioAndHapticFeedbackManager;
import helium314.keyboard.latin.R;
import helium314.keyboard.latin.common.ColorType;
import helium314.keyboard.latin.common.Colors;
import helium314.keyboard.latin.settings.Settings;

/** Reemplaza a la barra superior mientras se dicta: cancelar, nivel de voz y terminar. */
public final class Barra extends LinearLayout {
    private final Onda onda;
    private final ImageButton cancelar, terminar;
    private Ko ko;

    public Barra(final Context c, final AttributeSet a) {
        super(c, a);
        final Colors k = Menus.colores();
        final Menus.Tono t = Menus.tono();
        setGravity(Gravity.CENTER_VERTICAL);
        setClickable(true);
        k.setBackground(this, ColorType.STRIP_BACKGROUND);
        cancelar = boton(R.drawable.ic_close_rounded, R.string.koe_cancelar, k);
        final int colorOnda = Menus.propios() ? (int) t.getOnda() : k.get(ColorType.GESTURE_TRAIL);
        onda = new Onda(c, colorOnda, k.get(ColorType.GESTURE_TRAIL));
        addView(onda, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        terminar = boton(R.drawable.sym_keyboard_done_rounded, R.string.koe_terminar, k);
        if (Menus.propios()) { // el logo escucha: se toca para terminar
            ko = new Ko(k.get(ColorType.GESTURE_TRAIL), (int) t.getSobre());
            terminar.clearColorFilter();
            terminar.setImageDrawable(ko);
            terminar.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            final int p = Math.round(6 * getResources().getDisplayMetrics().density);
            terminar.setPadding(p, p, p, p);
        }
        setVisibility(GONE);
    }
    private ImageButton boton(final int icono, final int nombre, final Colors k) {
        final ImageButton b = new ImageButton(getContext());
        b.setImageResource(icono);
        if (icono == R.drawable.ic_close_rounded) Iconos.pon(b, "cerrar");
        b.setBackgroundResource(R.drawable.koe_pulsado);
        b.setContentDescription(getContext().getString(nombre));
        k.setColor(b, ColorType.TOOL_BAR_KEY);
        addView(b, new LayoutParams(Math.round(52 * getResources().getDisplayMetrics().density), LayoutParams.MATCH_PARENT));
        return b;
    }
    void alPulsar(final Runnable c, final Runnable t) {
        cancelar.setOnClickListener(v -> { vibrar(v); c.run(); });
        terminar.setOnClickListener(v -> { vibrar(v); t.run(); });
    }
    private static void vibrar(final View v) {
        AudioAndHapticFeedbackManager.Companion.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, v, HapticEvent.KEY_PRESS);
    }
    void mostrar(final boolean si) { onda.borrar(); if (ko != null) ko.nivel(0); setVisibility(si ? VISIBLE : GONE); }
    void nivel(final float n) { onda.nivel(n); if (ko != null) ko.nivel(n); }

    private static final class Onda extends View {
        private final float[] v = new float[44];
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int color, reciente;
        Onda(final Context c, final int color, final int reciente) {
            super(c); this.color = color; this.reciente = reciente; p.setColor(color); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(3 * getResources().getDisplayMetrics().density);
        }
        void borrar() { java.util.Arrays.fill(v, 0); invalidate(); }
        void nivel(final float n) { System.arraycopy(v, 1, v, 0, v.length - 1); v[v.length - 1] = n; invalidate(); }
        @Override protected void onDraw(final Canvas c) {
            final float paso = getWidth() / (float) v.length, y = getHeight() / 2f;
            for (int i = 0; i < v.length; i++) { final float x = (i + .5f) * paso, k = 1 + v[i] * getHeight() * .36f; p.setColor(i >= v.length - 4 ? reciente : color); c.drawLine(x, y - k, x, y + k, p); }
        }
    }
}
