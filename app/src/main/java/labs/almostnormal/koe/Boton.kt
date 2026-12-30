// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import androidx.core.content.edit
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.prefs

/** El botón de abajo a la izquierda: dicta, salvo que se elija otra cosa manteniéndolo. */
object Boton {
    const val PREF = "koe_boton_pie"
    @JvmField val OPCIONES = listOf(ToolbarKey.VOICE, ToolbarKey.EMOJI, ToolbarKey.CLIPBOARD, ToolbarKey.TRANSLATE,
        ToolbarKey.PROOFREAD, ToolbarKey.ONE_HANDED, ToolbarKey.UNDO, ToolbarKey.SETTINGS)

    @JvmStatic fun elegido(c: Context): ToolbarKey =
        c.prefs().getString(PREF, null)?.let { n -> OPCIONES.firstOrNull { it.name == n } } ?: ToolbarKey.VOICE

    @JvmStatic fun elige(c: Context, t: ToolbarKey) = c.prefs().edit { putString(PREF, t.name) }
}
