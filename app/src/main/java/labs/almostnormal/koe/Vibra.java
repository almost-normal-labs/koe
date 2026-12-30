// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe;

import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;

import helium314.keyboard.event.HapticEvent;
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode;
import helium314.keyboard.latin.common.Constants;

/**
 * La misma vibración que el teclado de Samsung. One UI tiene un efecto distinto por tipo de tecla; estos números
 * se leyeron con «dumpsys vibrator_manager» pulsando el teclado original en un S26 Ultra (One UI 9).
 */
public final class Vibra {
    private static final int LETRA = 50025, FUNCION = 50075, BORRAR = 50076, REPETIR = 50065;
    public static final boolean SAMSUNG = "samsung".equalsIgnoreCase(Build.MANUFACTURER);

    private Vibra() {}

    /** Devuelve false si el teléfono no conoce estos efectos y hay que usar los de Android. */
    public static boolean tocar(final View v, final int code, final HapticEvent e, final boolean repetida) {
        if (!SAMSUNG || v == null) return false;
        final int efecto = repetida ? REPETIR : switch (e) {
            case KEY_PRESS -> switch (code) {
                case KeyCode.DELETE -> BORRAR;
                case Constants.CODE_SPACE, Constants.CODE_ENTER, KeyCode.SHIFT, KeyCode.SHIFT_ENTER, KeyCode.SYMBOL_ALPHA,
                     KeyCode.SYMBOL, KeyCode.ALPHA, KeyCode.LANGUAGE_SWITCH -> FUNCION;
                default -> LETRA;
            };
            case KEY_LONG_PRESS -> LETRA;
            case GESTURE_MOVE -> REPETIR;
            default -> 0;
        };
        return efecto != 0 && v.performHapticFeedback(efecto, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
    }
}
