// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.inputmethodservice.InputMethodService;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.view.View;
import android.view.inputmethod.InputConnection;
import android.widget.Toast;

import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import helium314.keyboard.latin.R;
import helium314.keyboard.latin.common.ColorType;

/** Une Voz con el campo de texto. Mientras está activo, el resto del teclado no toca el texto. */
public final class Dictado {
    private static final int ALFA_RESALTADO = 68;
    private final InputMethodService ime;
    private final Runnable alEmpezar, alTerminar;
    private Barra barra;
    private Voz voz;
    private int turno, revision;
    private boolean borrador;
    private String borradorTexto = "";
    private List<String> palabrasPrevias = Collections.emptyList();
    private int confirmadas;

    public Dictado(final InputMethodService ime, final Runnable alEmpezar, final Runnable alTerminar) {
        this.ime = ime; this.alEmpezar = alEmpezar; this.alTerminar = alTerminar;
    }
    public void vista(final View v) {
        barra = v.findViewById(R.id.koe_barra);
        if (barra != null) { barra.alPulsar(this::cancelar, () -> { if (voz != null) voz.terminar(); }); barra.mostrar(voz != null); }
    }
    public boolean activo() { return voz != null; }

    public void alternar(final boolean secreto) {
        if (voz != null) { voz.terminar(); return; }
        if (secreto) { Toast.makeText(ime, R.string.koe_sin_contrasenas, Toast.LENGTH_SHORT).show(); return; }
        if (ime.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ime.requestHideSelf(0);
            ime.startActivity(new Intent(ime, AjustesVoz.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        if (ime.getCurrentInputConnection() == null) return;
        alEmpezar.run();
        final int yo = ++turno;
        final boolean privado = secreto || CorrectorLocal.privado(ime);
        ++revision;
        limpiarBorradorEstado();
        if (barra != null) barra.mostrar(true);
        voz = Voz.iniciar(ime, new Voz.Oyente() {
            @Override public void nivel(final float n) { if (yo == turno && barra != null) barra.nivel(n); }
            @Override public void texto(final String s, final boolean cerrado) {
                final InputConnection ic = ime.getCurrentInputConnection();
                if (yo != turno || ic == null) return;
                ic.beginBatchEdit();
                // Quitar cualquier borrador previo para saber qué hay antes y decidir espacio y mayúscula.
                if (borrador) ic.setComposingText("", 1);
                final String x = s.isEmpty() ? "" : unir(ic.getTextBeforeCursor(40, 0), s);
                final boolean escrito;
                if (cerrado) {
                    escrito = !x.isEmpty() && ic.commitText(x, 1);
                    limpiarBorradorEstado();
                } else if (x.isEmpty()) {
                    escrito = false;
                    limpiarBorradorEstado();
                } else {
                    final List<String> palabras = dividirPalabras(s);
                    confirmadas = palabrasConfirmadas(palabrasPrevias, palabras, confirmadas);
                    palabrasPrevias = palabras;
                    final int corte = indiceDeCorte(x, confirmadas);
                    escrito = ic.setComposingText(resaltar(x, corte, colorResaltado()), 1);
                    borrador = escrito;
                    borradorTexto = escrito ? x : "";
                }
                ic.endBatchEdit();
                final int numero = ++revision;
                if (cerrado && escrito && !privado && x.length() >= 12 && CorrectorLocal.debeLimpiarDictado(ime)) {
                    final var editor = ime.getCurrentInputEditorInfo();
                    CorrectorLocal.corregirAsync(ime, Modo.DICTADO, x, limpio -> {
                        if (numero != revision || limpio.equals(x) || ime.getCurrentInputConnection() != ic
                                || ime.getCurrentInputEditorInfo() != editor || !CorrectorLocal.debeLimpiarDictado(ime)) return;
                        ic.beginBatchEdit();
                        try {
                            final CharSequence antes = ic.getTextBeforeCursor(x.length(), 0);
                            final CharSequence seleccion = ic.getSelectedText(0);
                            if (antes == null || !x.contentEquals(antes) || (seleccion != null && seleccion.length() > 0)) return;
                            if (ic.deleteSurroundingText(x.length(), 0) && !ic.commitText(limpio, 1))
                                ic.commitText(x, 1);
                        } finally {
                            ic.endBatchEdit();
                        }
                    });
                }
            }
            @Override public void fin(final String error) {
                if (yo != turno) return;
                if (error != null) Toast.makeText(ime, error, Toast.LENGTH_LONG).show();
                final InputConnection ic = ime.getCurrentInputConnection();
                if (ic != null && borrador) {
                    if (!borradorTexto.isEmpty()) ic.commitText(borradorTexto, 1);
                    else ic.finishComposingText();
                }
                cerrar();
            }
        });
    }
    /**
     * Si la app huésped vacía el campo mientras se dicta (p. ej. al pulsar Enviar en Telegram),
     * se cancela el dictado sin volver a escribir el texto ya enviado.
     */
    public void seleccion(final int oldSelStart, final int oldSelEnd, final int newSelStart, final int newSelEnd,
                          final int composingSpanStart, final int composingSpanEnd) {
        if (voz == null) return;
        final boolean borradoExterno = newSelStart == 0 && newSelEnd == 0
                && composingSpanStart == -1 && composingSpanEnd == -1
                && (borrador || oldSelStart > 0 || oldSelEnd > 0);
        if (borradoExterno) {
            ++revision;
            voz.cancelar();
            cerrar();
        }
    }
    /** Escribir a mano durante el dictado lo termina y conserva lo que ya se ve sin resaltado. */
    public void parar() {
        ++revision;
        if (voz == null) return;
        final String sobrante = borrador ? borradorTexto : "";
        final boolean habiaBorrador = borrador;
        voz.cancelar();
        final InputConnection ic = ime.getCurrentInputConnection();
        if (ic != null && habiaBorrador) {
            if (!sobrante.isEmpty()) ic.commitText(sobrante, 1);
            else ic.finishComposingText();
        }
        cerrar();
    }
    private void cancelar() {
        ++revision;
        if (voz == null) return;
        final boolean habiaBorrador = borrador;
        voz.cancelar();
        final InputConnection ic = ime.getCurrentInputConnection();
        if (ic != null && habiaBorrador) { ic.setComposingText("", 1); ic.finishComposingText(); }
        cerrar();
    }
    private void cerrar() {
        voz = null; turno++;
        limpiarBorradorEstado();
        if (barra != null) barra.mostrar(false);
        alTerminar.run();
    }
    private void limpiarBorradorEstado() {
        borrador = false;
        borradorTexto = "";
        palabrasPrevias = Collections.emptyList();
        confirmadas = 0;
    }

    private static int colorResaltado() {
        int acento;
        if (Menus.propios()) {
            final Menus.Tono t = Menus.tono();
            acento = (int) t.getAcento();
            if (ColorUtils.calculateLuminance(acento | 0xFF000000) > 0.85) {
                acento = (int) t.getSobre();
            }
        } else {
            acento = Menus.colores().get(ColorType.GESTURE_TRAIL);
        }
        return ColorUtils.setAlphaComponent(acento, ALFA_RESALTADO);
    }

    static List<String> dividirPalabras(final String texto) {
        final List<String> out = new ArrayList<>();
        final int len = texto.length();
        int i = 0;
        while (i < len) {
            while (i < len && Character.isWhitespace(texto.charAt(i))) i++;
            final int ini = i;
            while (i < len && !Character.isWhitespace(texto.charAt(i))) i++;
            if (i > ini) out.add(texto.substring(ini, i));
        }
        return out;
    }

    /**
     * Una palabra se considera estable cuando coincide en dos parciales seguidos,
     * dejando al menos la última palabra como hipótesis viva resaltada.
     */
    static int palabrasConfirmadas(final List<String> previas, final List<String> actuales, final int confirmadasPrevias) {
        int iguales = 0;
        final int lim = Math.min(previas.size(), actuales.size());
        while (iguales < lim && previas.get(iguales).equals(actuales.get(iguales))) iguales++;
        final int tope = Math.max(0, actuales.size() - 1);
        if (actuales.size() < confirmadasPrevias) return Math.min(iguales, tope);
        return Math.max(Math.min(confirmadasPrevias, iguales), Math.min(iguales, tope));
    }

    /** Posición del primer carácter de la hipótesis viva en «texto» (saltando espacios iniciales). */
    static int indiceDeCorte(final String texto, final int nPalabras) {
        final int len = texto.length();
        int i = 0;
        int vistas = 0;
        while (i < len && vistas < nPalabras) {
            while (i < len && Character.isWhitespace(texto.charAt(i))) i++;
            if (i >= len) break;
            while (i < len && !Character.isWhitespace(texto.charAt(i))) i++;
            vistas++;
        }
        while (i < len && Character.isWhitespace(texto.charAt(i))) i++;
        return i;
    }

    /** Resalta solo el tramo vivo con SPAN_COMPOSING para que Android siempre lo limpie al confirmar. */
    static CharSequence resaltar(final String texto, final int corte, final int colorFondo) {
        if (corte < 0 || corte >= texto.length()) return texto;
        final SpannableString sp = new SpannableString(texto);
        sp.setSpan(new BackgroundColorSpan(colorFondo), corte, texto.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE | Spanned.SPAN_COMPOSING);
        return sp;
    }

    static String unir(final CharSequence antes, String s) {
        if (antes == null || antes.length() == 0) return s;
        final char u = antes.charAt(antes.length() - 1);
        final String previo = antes.toString().stripTrailing();
        final char fin = previo.isEmpty() ? '\n' : previo.charAt(previo.length() - 1);
        // A mitad de una frase el modelo pone mayúscula inicial de más. Las siglas se respetan.
        if ((Character.isLetterOrDigit(fin) || fin == ',' || fin == ';') && antes.toString().lastIndexOf('\n') < previo.length()
                && s.length() > 1 && Character.isUpperCase(s.charAt(0)) && !Character.isUpperCase(s.charAt(1)))
            s = Character.toLowerCase(s.charAt(0)) + s.substring(1);
        return Character.isWhitespace(u) || "¿¡([\"“«".indexOf(u) >= 0 ? s : " " + s;
    }
}
