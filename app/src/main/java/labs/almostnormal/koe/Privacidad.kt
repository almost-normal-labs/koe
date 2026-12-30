// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import helium314.keyboard.compat.AppQuirk
import helium314.keyboard.compat.AppQuirksManager
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.NextScreenIcon
import helium314.keyboard.settings.SearchScreen
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.SwitchPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Privacidad {
    const val PREF_AUTO = "koe_incognito_auto"
    const val APPS = "koe_incognito_apps"
    /** Si las ventanas privadas ponen el incógnito solas. Lo refresca SettingsValues en cada cambio de ajustes. */
    @Volatile var automatico = true

    /** Quita o pone el incógnito de una app sin tocar sus otros ajustes. */
    fun conIncognito(q: AppQuirk, si: Boolean) = q.copy(forceIncognito = si, forceNonIncognito = if (si) false else q.forceNonIncognito)
    fun apps() = AppQuirksManager.getAllUserQuirks().values.filter { it.forceIncognito }.map { it.packageName }.toSet()
}

@Composable
fun PantallaPrivacidad(alVolver: () -> Unit) = SearchSettingsScreen(
    onClickBack = alVolver,
    title = stringResource(R.string.koe_privacidad),
    headerContent = {
        Text(stringResource(R.string.koe_privacidad_que), Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    },
    settings = listOf(
        R.string.koe_incognito,
        Privacidad.PREF_AUTO, Privacidad.APPS, Settings.PREF_ALWAYS_INCOGNITO_MODE,
        R.string.koe_aprende,
        Settings.PREF_KEY_USE_PERSONALIZED_DICTS, Settings.PREF_LEARNED_WORDS,
        R.string.koe_internet,
        Settings.PREF_DISABLE_NETWORK,
    ),
)

fun ajustesPrivacidad(c: Context) = listOf(
    Setting(c, Privacidad.PREF_AUTO, R.string.koe_incognito_auto, R.string.koe_incognito_auto_d) { SwitchPreference(it, true) },
    Setting(c, Privacidad.APPS, R.string.koe_incognito_apps, R.string.koe_incognito_apps_d) {
        Preference(name = it.title, description = it.description, onClick = { SettingsDestination.navigateTo(SettingsDestination.IncognitoApps) }) { NextScreenIcon() }
    },
    Setting(c, Settings.PREF_ALWAYS_INCOGNITO_MODE, R.string.koe_incognito_siempre, R.string.koe_incognito_siempre_d) {
        SwitchPreference(it, Defaults.PREF_ALWAYS_INCOGNITO_MODE) { KeyboardSwitcher.getInstance().setThemeNeedsReload() }
    },
    Setting(c, Settings.PREF_DISABLE_NETWORK, R.string.koe_sin_internet, R.string.koe_sin_internet_d) {
        SwitchPreference(it, Defaults.PREF_DISABLE_NETWORK) { corta -> Red.cortada = corta }
    },
)

private class UnaApp(val paquete: String, val nombre: String, val icono: ImageBitmap?)

/** Las apps instaladas, cada una con su interruptor. Las que ya lo tienen puesto salen primero. */
@Composable
fun PantallaIncognitoApps(alVolver: () -> Unit) {
    val c = LocalContext.current
    var apps by remember { mutableStateOf<List<UnaApp>?>(null) }
    var puestas by remember { mutableStateOf(Privacidad.apps()) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = c.packageManager
            val primero = Privacidad.apps()
            val lado = (36 * c.resources.displayMetrics.density).toInt()
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.MATCH_ALL)
                .distinctBy { it.activityInfo.packageName }
                .filter { it.activityInfo.packageName != c.packageName }
                .map { UnaApp(it.activityInfo.packageName, it.loadLabel(pm).toString(),
                    runCatching { it.loadIcon(pm).toBitmap(lado, lado).asImageBitmap() }.getOrNull()) }
                .sortedWith(compareBy({ it.paquete !in primero }, { it.nombre.lowercase() }))
        }
    }
    val lista = apps.orEmpty() // leída aquí para que la pantalla se rehaga al cargar
    SearchScreen(
        onClickBack = alVolver,
        title = { Text(stringResource(R.string.koe_incognito_apps)) },
        filteredItems = { busca -> lista.filter { it.nombre.contains(busca.trim(), ignoreCase = true) } },
        itemContent = { app ->
            val si = app.paquete in puestas
            Row(Modifier.fillMaxWidth().toggleable(si, role = Role.Switch) { nuevo ->
                val q = AppQuirksManager.getEffectiveQuirk(app.paquete) ?: AppQuirk(app.paquete)
                AppQuirksManager.saveQuirk(Privacidad.conIncognito(q, nuevo))
                puestas = Privacidad.apps()
            }.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                app.icono?.let { Image(it, null, Modifier.size(36.dp)) }
                Text(app.nombre, Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.bodyLarge)
                Switch(checked = si, onCheckedChange = null)
            }
        },
    )
}
