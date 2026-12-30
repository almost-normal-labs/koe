// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.view.inputmethod.InputConnection
import helium314.keyboard.latin.utils.ToolbarKey

/**
 * Enganche opcional para una compilación propia (`-Ppersonal`): lo que haya en `app/src/personal`, que no se publica,
 * puede hacerse cargo de un botón de la barra. Sin esa carpeta no hay extra y todo sigue igual.
 */
interface Extra {
    /** true si se hizo cargo del botón. */
    fun atiende(tecla: ToolbarKey, campo: InputConnection): Boolean

    companion object {
        private val extra: Extra? by lazy {
            runCatching { Class.forName("labs.almostnormal.personal.Personal").getDeclaredConstructor().newInstance() as Extra }.getOrNull()
        }
        @JvmStatic fun prueba(tecla: ToolbarKey, campo: InputConnection?): Boolean =
            campo != null && runCatching { extra?.atiende(tecla, campo) }.getOrNull() == true
    }
}
