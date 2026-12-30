// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.text.InputType
import android.view.View
import android.widget.ImageView
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.InputTypeUtils
import helium314.keyboard.latin.utils.ToolbarKey

/** Qué botones tienen sentido en el campo donde se escribe. Se apagan en los mismos casos que en Samsung. */
object Campo {
    private const val APAGADO = .3f

    fun permite(t: ToolbarKey): Boolean {
        val a = Settings.getValues().mInputAttributes
        val clase = a.mInputType and InputType.TYPE_MASK_CLASS
        val variante = a.mInputType and InputType.TYPE_MASK_VARIATION
        val texto = clase == InputType.TYPE_CLASS_TEXT || clase == InputType.TYPE_NULL
        val general = texto && !a.mIsPasswordField
        val correo = texto && InputTypeUtils.isEmailVariation(variante)
        return when (t) {
            ToolbarKey.PROOFREAD -> general && !correo && variante != InputType.TYPE_TEXT_VARIATION_URI
            ToolbarKey.EMOJI, ToolbarKey.GIF -> general && !correo
            ToolbarKey.TRANSLATE, ToolbarKey.VOICE, ToolbarKey.HANDWRITING, ToolbarKey.FONT_STYLE -> general
            else -> true
        }
    }

    @JvmStatic fun aplica(v: View, t: ToolbarKey) {
        val si = permite(t)
        v.isEnabled = si
        // en los botones se apaga el dibujo y el círculo queda, como en Samsung
        if (v is ImageView) v.imageAlpha = if (si) 255 else (255 * APAGADO).toInt()
        else v.alpha = if (si) 1f else APAGADO
    }
}
