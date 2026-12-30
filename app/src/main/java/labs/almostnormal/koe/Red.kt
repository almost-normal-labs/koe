// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import java.io.IOException
import java.net.ProtocolException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

/**
 * «Trabajar sin internet»: toda conexión HTTP de la app pregunta aquí por dónde salir, y con el ajuste activo falla antes de salir.
 * No sirve responder con un proxy falso: cuando un proxy falla, Android prueba la conexión directa.
 */
object Red {
    @Volatile var cortada = false
    private var aviso = ""
    private var normal: ProxySelector? = null

    fun inicia(c: Context) {
        cortada = c.prefs().getBoolean(Settings.PREF_DISABLE_NETWORK, Defaults.PREF_DISABLE_NETWORK)
        aviso = c.getString(R.string.koe_sin_internet_aviso)
        if (normal != null) return
        normal = ProxySelector.getDefault()
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI?): List<Proxy> =
                if (cortada) throw ProtocolException(aviso) // de las pocas que Android no reintenta sin fin
                else normal?.select(uri) ?: listOf(Proxy.NO_PROXY)
            override fun connectFailed(uri: URI?, sa: SocketAddress?, e: IOException?) { if (!cortada) normal?.connectFailed(uri, sa, e) }
        })
    }
}
