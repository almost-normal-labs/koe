// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import androidx.core.os.UserManagerCompat
import helium314.keyboard.latin.gesture.SwipeDecoder
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.dictionarypack.DictionaryPackConstants
import helium314.keyboard.latin.dictionary.DictPackInstaller
import helium314.keyboard.latin.dictionary.LeanTypeDictionaries
import helium314.keyboard.latin.utils.DictionaryInfoUtils
import helium314.keyboard.latin.utils.getSecondaryLocales
import java.io.File
import java.util.Locale
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.common.Constants.Subtype.ExtraValue
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.utils.ScriptUtils.script
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.prefs

object Idiomas {
    /** El país del teléfono para este idioma, si el teclado no lo dice. */
    private fun pais(l: Locale) = l.country.ifEmpty { SubtypeSettings.getSystemLocales().firstOrNull { it.language == l.language }?.country.orEmpty() }

    @JvmStatic
    fun nombre(l: Locale): String? {
        val idioma = l.getDisplayLanguage(l).ifEmpty { return null }.replaceFirstChar { it.titlecase(l) }
        val p = pais(l)
        return if (p.isEmpty()) idioma else "$idioma ($p)"
    }

    /** México, EE. UU., Argentina…: la moneda se escribe con $ aunque el teclado sea «español» a secas. */
    @JvmStatic
    fun usaPesos(l: Locale) = pais(l).let { p ->
        p.isNotEmpty() && runCatching { "$" in java.util.Currency.getInstance(Locale("", p)).getSymbol(Locale(l.language, p)) }.getOrDefault(false)
    }

    /**
     * koe. trae dentro lo que LeanType descarga aparte: el motor abierto de deslizamiento (LeanType Swipe Plugin, MIT)
     * y los diccionarios completos de español e inglés. Se instalan solos la primera vez.
     */
    @JvmStatic
    fun incluidos(c: Context) {
        if (!UserManagerCompat.isUserUnlocked(c)) return
        val locales = SubtypeSettings.getEnabledSubtypes(true).flatMap { listOf(it.locale()) + getSecondaryLocales(it.extraValue) }.distinct()
        Thread {
            for (l in locales) if (l.language == "es" || l.language == "en" && l.country in listOf("US", "")) diccionario(c, l)
            if (SwipeDecoder.available && c.prefs().getInt("koe_motor_deslizar", 0) != MOTOR) intentar("motor") {
                if (SwipeDecoder.installPlugin(c, sacar(c, "deslizar.apk"))) c.prefs().edit { putInt("koe_motor_deslizar", MOTOR) }
            }
        }.start()
    }
    private fun diccionario(c: Context, l: Locale) = intentar("diccionario $l") {
        val dir = File(DictionaryInfoUtils.getCacheDirectoryForLocale(l, c) ?: return@intentar)
        val marca = LeanTypeDictionaries.versionKey(dir.name)
        if (c.prefs().contains(marca) || c.prefs().getBoolean("koe_dic_${dir.name}", false)) return@intentar
        val zip = sacar(c, "${l.language}.zip")
        val taller = File(c.cacheDir, "koe_dic")
        try {
            val main = DictPackInstaller.unpackLanguagePack(zip, taller) ?: return@intentar
            DictPackInstaller.installLanguagePack(main, dir) ?: return@intentar
            c.prefs().edit { putString(marca, "3:full"); putBoolean("koe_dic_${dir.name}", true) } // si luego se borra, no vuelve
            c.sendBroadcast(Intent(DictionaryPackConstants.NEW_DICTIONARY_INTENT_ACTION))
        } finally {
            zip.delete(); taller.deleteRecursively()
        }
    }
    private fun sacar(c: Context, nombre: String) = File(c.cacheDir, "koe_$nombre").also { f ->
        c.assets.open("koe/$nombre").use { e -> f.outputStream().use { e.copyTo(it) } }
    }
    private inline fun intentar(que: String, f: () -> Unit) = try { f() } catch (e: Exception) { Log.e("koe", "no se pudo instalar: $que", e) }
    private const val MOTOR = 111 // versión 1.1.1

    /** La primera vez, activa los idiomas del teléfono y deja que se mezclen: cada teclado reconoce también los demás. */
    @JvmStatic
    fun primeraVez(c: Context) {
        val prefs = c.prefs()
        if (prefs.getBoolean("koe_idiomas", false)) return
        prefs.edit { putBoolean("koe_idiomas", true) }
        val orden = SubtypeSettings.getSystemLocales().map { it.language }
        val bases = SubtypeSettings.getEnabledSubtypes(true).map { it.toSettingsSubtype() }
            .distinctBy { it.locale.language }.sortedBy { orden.indexOf(it.locale.language) }
        if (bases.size < 2) return
        val mezclados = bases.map { b ->
            val otros = bases.filter { it !== b && it.locale.script() == b.locale.script() }.joinToString(Separators.KV) { it.locale.toLanguageTag() }
            if (otros.isEmpty()) b else b.with(ExtraValue.SECONDARY_LOCALES, otros)
        }
        val nuevos = mezclados.filter { it !in bases }
        val adicionales = SubtypeSettings.createSettingsSubtypes(prefs.getString(Settings.PREF_ADDITIONAL_SUBTYPES, Defaults.PREF_ADDITIONAL_SUBTYPES)!!)
        prefs.edit {
            putString(Settings.PREF_ADDITIONAL_SUBTYPES, SubtypeSettings.createPrefSubtypes(adicionales + nuevos))
            putString(Settings.PREF_ENABLED_SUBTYPES, SubtypeSettings.createPrefSubtypes(mezclados))
            putString(Settings.PREF_SELECTED_SUBTYPE, mezclados.first().toPref())
        }
        SubtypeSettings.reloadEnabledSubtypes(c)
    }
}
