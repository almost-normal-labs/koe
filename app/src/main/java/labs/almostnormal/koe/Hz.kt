// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.os.Build
import android.view.View

/**
 * Pide la frecuencia alta de la pantalla mientras algo del teclado cambia. Android 15 y posteriores no se la dan solos a un
 * teclado, ni al tocarlo ni al animarse. Solo cuenta en los cuadros en que la vista se dibuja: en reposo la pantalla descansa.
 */
object Hz {
    fun pide(v: View) {
        if (Build.VERSION.SDK_INT >= 35) v.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
    }
}
