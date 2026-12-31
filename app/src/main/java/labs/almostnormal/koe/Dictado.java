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
import java.util.Locale;

import helium314.keyboard.latin.R;
import helium314.keyboard.latin.common.ColorType;

/** Une Voz con el campo de texto. Mientras está activo, el resto del teclado no toca el texto. */
public final class Dictado {
    private static final int ALFA_RESALTADO = 68;
    /** Palabras finales que permanecen vivas en composición antes de fijarse definitivamente. */
    static final int MARGEN_FIJAR = 3;
    /** Límite máximo de palabras previas que pueden quedarse sin fijar si oscila la primera palabra de la cola. */
    static final int MAX_COLA_VIVA = 4;
    private final InputMethodService ime;
    private final Runnable alEmpezar, alTerminar;
    private Barra barra;
    private Voz voz;
    private int turno, revision;
    private final Bloque estado = new Bloque();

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
        estado.reiniciar();
        if (barra != null) barra.mostrar(true);
        voz = Voz.iniciar(ime, new Voz.Oyente() {
            @Override public void nivel(final float n) { if (yo == turno && barra != null) barra.nivel(n); }
            @Override public void texto(final String s, final boolean cerrado) {
                final InputConnection ic = ime.getCurrentInputConnection();
                if (yo != turno || ic == null) return;
                final String escritoTotal = estado.aplicar(ic, s, cerrado, colorResaltado());
                final int numero = ++revision;
                if (cerrado && escritoTotal != null && !privado && escritoTotal.length() >= 12
                        && CorrectorLocal.debeLimpiarDictado(ime)) {
                    final var editor = ime.getCurrentInputEditorInfo();
                    CorrectorLocal.corregirAsync(ime, Modo.DICTADO, escritoTotal, limpio -> {
                        if (numero != revision || limpio.equals(escritoTotal) || ime.getCurrentInputConnection() != ic
                                || ime.getCurrentInputEditorInfo() != editor || !CorrectorLocal.debeLimpiarDictado(ime)) return;
                        ic.beginBatchEdit();
                        try {
                            final CharSequence antes = ic.getTextBeforeCursor(escritoTotal.length(), 0);
                            final CharSequence seleccion = ic.getSelectedText(0);
                            if (antes == null || !escritoTotal.contentEquals(antes)
                                    || (seleccion != null && seleccion.length() > 0)) return;
                            if (ic.deleteSurroundingText(escritoTotal.length(), 0) && !ic.commitText(limpio, 1))
                                ic.commitText(escritoTotal, 1);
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
                if (ic != null) estado.consolidar(ic);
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
                && (estado.tieneTexto() || oldSelStart > 0 || oldSelEnd > 0);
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
        voz.cancelar();
        final InputConnection ic = ime.getCurrentInputConnection();
        if (ic != null) estado.consolidar(ic);
        cerrar();
    }
    private void cancelar() {
        ++revision;
        if (voz == null) return;
        voz.cancelar();
        final InputConnection ic = ime.getCurrentInputConnection();
        if (ic != null) estado.descartar(ic);
        cerrar();
    }
    private void cerrar() {
        voz = null; turno++;
        estado.reiniciar();
        if (barra != null) barra.mostrar(false);
        alTerminar.run();
    }

    /**
     * Estado incremental de un bloque de dictado:
     * - Lee el contexto previo UNA sola vez al iniciar el bloque (sin borrar la composición para consultarlo).
     * - Fija definitivamente con {@code commitText} las palabras ya estables, que nunca vuelven a tocarse ni moverse.
     * - Mantiene en {@code setComposingText} únicamente la cola viva corta, resaltando solo la parte nueva.
     */
    static final class Bloque {
        private CharSequence contextoAntes;
        private String bloqueFijo = "";
        private final List<String> palabrasFijas = new ArrayList<>();
        private List<String> colaPrevias = Collections.emptyList();
        private boolean borrador;
        private String borradorTexto = "";
        private int borradorCorte = -1;
        private String ultimoCrudo;

        boolean tieneTexto() { return borrador || !bloqueFijo.isEmpty(); }
        String textoFijo() { return bloqueFijo; }
        String textoBorrador() { return borradorTexto; }

        void reiniciar() {
            contextoAntes = null;
            bloqueFijo = "";
            palabrasFijas.clear();
            colaPrevias = Collections.emptyList();
            borrador = false;
            borradorTexto = "";
            borradorCorte = -1;
            ultimoCrudo = null;
        }

        /**
         * Aplica una actualización parcial o de cierre de bloque sobre {@code ic}.
         * Cuando {@code cerrado == true}, devuelve el texto total escrito en este bloque (o null si quedó vacío).
         */
        String aplicar(final InputConnection ic, final String s, final boolean cerrado, final int colorResaltado) {
            if (!cerrado && s.equals(ultimoCrudo)) return null;
            ultimoCrudo = s;

            // Enviar puede vaciar el campo antes de que llegue el aviso de selección.
            if (cerrado && tieneTexto()) {
                final CharSequence antes = ic.getTextBeforeCursor(1, 0);
                if (antes != null && antes.length() == 0) {
                    reiniciar();
                    return null;
                }
            }

            if (contextoAntes == null) {
                if (s.isEmpty()) {
                    if (cerrado) reiniciar();
                    return null;
                }
                final CharSequence antes = ic.getTextBeforeCursor(40, 0);
                contextoAntes = antes == null ? "" : antes;
            }

            final String x = s.isEmpty() ? "" : unir(contextoAntes, s);
            final List<Palabra> palabras = dividirPalabrasConPosicion(x);
            final int ancla = alinearPrefijoFijo(palabrasFijas, palabras);
            final int inicioCola = ancla == 0 ? 0 : palabras.get(ancla - 1).fin;
            final String resto = inicioCola < x.length() ? x.substring(inicioCola) : "";

            if (cerrado) {
                final boolean escrito;
                ic.beginBatchEdit();
                try {
                    if (!resto.isEmpty()) {
                        escrito = ic.commitText(resto, 1);
                    } else if (borrador) {
                        ic.setComposingText("", 1);
                        ic.finishComposingText();
                        escrito = !bloqueFijo.isEmpty();
                    } else {
                        escrito = !bloqueFijo.isEmpty();
                    }
                } finally {
                    ic.endBatchEdit();
                }
                final String total = escrito ? (bloqueFijo + resto) : null;
                reiniciar();
                return total != null && !total.isEmpty() ? total : null;
            }

            if (resto.isEmpty()) {
                if (borrador) {
                    ic.beginBatchEdit();
                    try {
                        ic.setComposingText("", 1);
                    } finally {
                        ic.endBatchEdit();
                    }
                    borrador = false;
                    borradorTexto = "";
                    borradorCorte = -1;
                }
                colaPrevias = Collections.emptyList();
                return null;
            }

            final List<String> colaActual = new ArrayList<>(palabras.size() - ancla);
            for (int i = ancla; i < palabras.size(); i++) colaActual.add(palabras.get(i).texto);

            final int iguales = prefijoComun(colaPrevias, colaActual);
            final int aFijarEstable = Math.max(0, Math.min(iguales, colaActual.size() - MARGEN_FIJAR));
            final int aFijarTope = Math.max(0, Math.min(colaPrevias.size(), colaActual.size() - MAX_COLA_VIVA));
            final int aFijar = Math.max(aFijarEstable, aFijarTope);

            final String nuevoFijo;
            final String colaFinal;
            final List<String> colaFinalPalabras;
            if (aFijar > 0) {
                final int finNuevoFijo = palabras.get(ancla + aFijar - 1).fin;
                nuevoFijo = x.substring(inicioCola, finNuevoFijo);
                colaFinal = x.substring(finNuevoFijo);
                colaFinalPalabras = new ArrayList<>(colaActual.subList(aFijar, colaActual.size()));
            } else {
                nuevoFijo = "";
                colaFinal = resto;
                colaFinalPalabras = colaActual;
            }

            final int igualesRestantes = aFijar <= colaPrevias.size()
                    ? prefijoComun(colaPrevias.subList(aFijar, colaPrevias.size()), colaFinalPalabras)
                    : 0;
            final int confirmadasEnCola = Math.min(igualesRestantes, Math.max(0, colaFinalPalabras.size() - 1));
            final int corteCola = indiceDeCorte(colaFinal, confirmadasEnCola);

            // Si nada cambió en absoluto (ni lo fijado ni la cola ni el corte del resaltado), evitar IPC innecesario.
            if (nuevoFijo.isEmpty() && borrador == !colaFinal.isEmpty()
                    && colaFinal.equals(borradorTexto) && corteCola == borradorCorte) {
                colaPrevias = colaFinalPalabras;
                return null;
            }

            ic.beginBatchEdit();
            try {
                if (!nuevoFijo.isEmpty()) {
                    if (ic.commitText(nuevoFijo, 1)) {
                        bloqueFijo += nuevoFijo;
                        for (int i = 0; i < aFijar; i++) palabrasFijas.add(colaActual.get(i));
                        borrador = false;
                        borradorTexto = "";
                        borradorCorte = -1;
                    }
                }
                if (!colaFinal.isEmpty()) {
                    final boolean ok = ic.setComposingText(resaltar(colaFinal, corteCola, colorResaltado), 1);
                    borrador = ok;
                    borradorTexto = ok ? colaFinal : "";
                    borradorCorte = ok ? corteCola : -1;
                }
            } finally {
                ic.endBatchEdit();
            }

            colaPrevias = colaFinalPalabras;
            return null;
        }

        /** Fija el borrador vivo restante sin resaltado y conserva todo lo dictado. */
        void consolidar(final InputConnection ic) {
            if (!borrador) return;
            ic.finishComposingText();
            borrador = false;
            borradorTexto = "";
            borradorCorte = -1;
        }

        /** Descarta tanto la cola viva como lo fijado en el bloque actual al pulsar ×. */
        void descartar(final InputConnection ic) {
            if (!borrador && bloqueFijo.isEmpty()) return;
            ic.beginBatchEdit();
            try {
                if (borrador) {
                    ic.setComposingText("", 1);
                    ic.finishComposingText();
                }
                if (!bloqueFijo.isEmpty()) {
                    final CharSequence antes = ic.getTextBeforeCursor(bloqueFijo.length(), 0);
                    if (antes != null && bloqueFijo.contentEquals(antes)) {
                        ic.deleteSurroundingText(bloqueFijo.length(), 0);
                    }
                }
            } finally {
                ic.endBatchEdit();
            }
            reiniciar();
        }
    }

    static final class Palabra {
        final int inicio, fin;
        final String texto;
        Palabra(final int inicio, final int fin, final String texto) {
            this.inicio = inicio; this.fin = fin; this.texto = texto;
        }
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

    static List<Palabra> dividirPalabrasConPosicion(final String texto) {
        final List<Palabra> out = new ArrayList<>();
        final int len = texto.length();
        int i = 0;
        while (i < len) {
            while (i < len && Character.isWhitespace(texto.charAt(i))) i++;
            final int ini = i;
            while (i < len && !Character.isWhitespace(texto.charAt(i))) i++;
            if (i > ini) out.add(new Palabra(ini, i, texto.substring(ini, i)));
        }
        return out;
    }

    static List<String> dividirPalabras(final String texto) {
        final List<Palabra> ps = dividirPalabrasConPosicion(texto);
        final List<String> out = new ArrayList<>(ps.size());
        for (int i = 0; i < ps.size(); i++) out.add(ps.get(i).texto);
        return out;
    }

    static int prefijoComun(final List<String> a, final List<String> b) {
        final int lim = Math.min(a.size(), b.size());
        int i = 0;
        while (i < lim && a.get(i).equals(b.get(i))) i++;
        return i;
    }

    /**
     * Localiza el índice de palabra en {@code actuales} donde termina el prefijo ya fijado {@code fijas}.
     * Tolera retoques menores de letras, puntuación o unión/separación de palabras en el prefijo antiguo
     * sin volver a tocar ni duplicar texto ya confirmado.
     */
    static int alinearPrefijoFijo(final List<String> fijas, final List<Palabra> actuales) {
        final int k = fijas.size();
        final int n = actuales.size();
        if (k == 0 || n == 0) return 0;

        // Vía rápida: la frontera coincide exactamente en k (95 % de las parciales).
        if (k <= n) {
            final int ventana = Math.min(3, k);
            boolean todoIgual = true;
            for (int j = 0; j < ventana; j++) {
                if (!normalizar(fijas.get(k - 1 - j)).equals(normalizar(actuales.get(k - 1 - j).texto))) {
                    todoIgual = false;
                    break;
                }
            }
            if (todoIgual) return k;
        }

        // Búsqueda difusa en una ventana corta alrededor de k para absorber saltos de ±1..3 palabras.
        final int ventana = Math.min(4, k);
        final int desde = Math.max(1, k - 3);
        final int hasta = Math.min(n, k + 3);
        int mejorPos = Math.min(k, n);
        int mejorScore = -1;
        for (int pos = desde; pos <= hasta; pos++) {
            int score = 0;
            for (int j = 0; j < ventana; j++) {
                final int idxAct = pos - 1 - j;
                if (idxAct < 0) break;
                final String fi = normalizar(fijas.get(k - 1 - j));
                final String ai = normalizar(actuales.get(idxAct).texto);
                final int peso = j == 0 ? 4 : (j == 1 ? 3 : 2);
                if (!fi.isEmpty() && fi.equals(ai)) score += 3 * peso;
                else if (parecidas(fi, ai)) score += 2 * peso;
            }
            final int dist = Math.abs(pos - k);
            final int bonus = dist == 0 ? 2 : (dist == 1 ? 1 : 0);
            final int total = score + bonus;
            if (score >= 6 && total > mejorScore) {
                mejorScore = total;
                mejorPos = pos;
            }
        }
        return mejorPos;
    }

    private static String normalizar(final String palabra) {
        final int len = palabra.length();
        int ini = 0;
        int fin = len;
        while (ini < fin && !Character.isLetterOrDigit(palabra.charAt(ini))) ini++;
        while (fin > ini && !Character.isLetterOrDigit(palabra.charAt(fin - 1))) fin--;
        return palabra.substring(ini, fin).toLowerCase(Locale.ROOT);
    }

    private static boolean parecidas(final String a, final String b) {
        final int la = a.length();
        final int lb = b.length();
        if (la < 3 || lb < 3) return false;
        if (a.equals(b)) return true;
        if (Math.abs(la - lb) > 2) return false;
        if (a.contains(b) || b.contains(a)) return true;
        final int maxDist = Math.max(la, lb) >= 6 ? 2 : 1;
        return distanciaEdicionAcotada(a, b, maxDist) <= maxDist;
    }

    private static int distanciaEdicionAcotada(final String a, final String b, final int limite) {
        final int la = a.length();
        final int lb = b.length();
        int[] prev = new int[lb + 1];
        int[] curr = new int[lb + 1];
        for (int j = 0; j <= lb; j++) prev[j] = j;
        for (int i = 1; i <= la; i++) {
            curr[0] = i;
            int minFila = curr[0];
            final char ca = a.charAt(i - 1);
            for (int j = 1; j <= lb; j++) {
                final int costo = ca == b.charAt(j - 1) ? 0 : 1;
                final int v = Math.min(Math.min(prev[j] + 1, curr[j - 1] + 1), prev[j - 1] + costo);
                curr[j] = v;
                if (v < minFila) minFila = v;
            }
            if (minFila > limite) return limite + 1;
            final int[] tmp = prev; prev = curr; curr = tmp;
        }
        return prev[lb];
    }

    /**
     * Una palabra se considera estable cuando coincide en dos parciales seguidos,
     * dejando al menos la última palabra como hipótesis viva resaltada.
     */
    static int palabrasConfirmadas(final List<String> previas, final List<String> actuales, final int confirmadasPrevias) {
        final int iguales = prefijoComun(previas, actuales);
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
