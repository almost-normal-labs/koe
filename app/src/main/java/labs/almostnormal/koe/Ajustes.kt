// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.SubtypeLocaleUtils.displayName
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.UncachedInputMethodManagerUtils
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.NextScreenIcon
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.dialogs.ListPickerDialog
import helium314.keyboard.settings.dialogs.WhatsNewDialog
import helium314.keyboard.settings.preferences.ListPreference
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.updates.AppUpdatesManager
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Los ajustes de koe.: ocho entradas y, en cada una, solo lo que se cambia a menudo.
 * Todo lo demás de la base sigue en las pantallas «a detalle» y en el buscador.
 */
object Ajustes {
    const val ESCRITURA = "koe_escritura"
    const val ASPECTO = "koe_aspecto"
    const val TECLAS = "koe_teclas"
    const val BARRA = "koe_barra"
    const val MAS = "koe_mas"

    const val CORRECCION = "koe_correccion"
    private const val IR = "koe_ir_"

    val escritura = listOf(
        R.string.settings_screen_correction,
        CORRECCION, Settings.PREF_AUTO_CAP, Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD,
        R.string.settings_screen_suggestions,
        Settings.PREF_SHOW_SUGGESTIONS, Settings.PREF_BIGRAM_PREDICTIONS, Settings.PREF_SUGGEST_EMOJIS,
        R.string.koe_s_deslizar,
        Settings.PREF_GESTURE_INPUT, Settings.PREF_DELETE_SWIPE,
        R.string.koe_s_palabras,
        IR + SettingsDestination.TextExpander, IR + SettingsDestination.PersonalDictionaries, IR + SettingsDestination.BlockedWords,
        R.string.koe_detalle,
        IR + SettingsDestination.TextCorrection, IR + SettingsDestination.Suggestions, IR + SettingsDestination.GestureTyping,
    )
    val aspecto = listOf(
        R.string.koe_s_tamano,
        Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, Settings.PREF_FONT_SCALE,
        R.string.koe_detalle,
        IR + SettingsDestination.AppearanceTheme, IR + SettingsDestination.Appearance,
    )
    val teclas = listOf(
        R.string.koe_s_cuales,
        Settings.PREF_SHOW_NUMBER_ROW, Settings.PREF_SHOW_LANGUAGE_SWITCH_KEY, Settings.PREF_SHOW_EMOJI_KEY,
        Punto.PREF, Settings.PREF_SPACE_LONG_PRESS,
        R.string.koe_s_tocar,
        Settings.PREF_VIBRATE_ON, SettingsWithoutKey.KEYPRESS_AUDIO, Settings.PREF_POPUP_ON,
        Settings.PREF_KEY_LONGPRESS_TIMEOUT, Settings.PREF_BACKSPACE_INTERVAL,
        R.string.koe_detalle,
        IR + SettingsDestination.Preferences,
    )
    val barra = listOf(
        R.string.koe_s_barra,
        Settings.PREF_TOOLBAR_KEYS, Boton.PREF,
        R.string.koe_s_portapapeles,
        Settings.PREF_ENABLE_CLIPBOARD_HISTORY, Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME,
        Settings.PREF_SUGGEST_CLIPBOARD_CONTENT, Settings.PREF_CLIPBOARD_SKIP_SENSITIVE,
        R.string.koe_detalle,
        IR + SettingsDestination.Toolbar,
    )
    val mas = listOf(
        R.string.koe_s_funciones,
        IR + SettingsDestination.AIIntegration, IR + SettingsDestination.Libraries, SettingsWithoutKey.APP_QUIRKS,
        R.string.koe_s_datos,
        SettingsWithoutKey.BACKUP_RESTORE, IR + SettingsDestination.Storage, IR + SettingsDestination.Updates,
        R.string.koe_s_app,
        IR + SettingsDestination.Advanced, IR + SettingsDestination.About,
    )

    /** En qué página de koe. está cada ajuste: ahí lleva el buscador, y no se repite en las listas a detalle. */
    val donde: Map<String, String> = listOf(ESCRITURA to escritura, ASPECTO to aspecto, TECLAS to teclas, BARRA to barra, MAS to mas)
        .flatMap { (pagina, lista) -> lista.filterIsInstance<String>().map { it to pagina } }.toMap()

    /** Reunidos en un solo control: no salen por separado ni en las listas ni en el buscador. */
    val reunidos = setOf(Settings.PREF_AUTO_CORRECTION, Settings.PREF_AUTO_CORRECT_AGGRESSIVENESS,
        Settings.PREF_AUTO_CORRECT_THRESHOLD, Settings.PREF_MORE_AUTO_CORRECTION)

    fun enDetalle(clave: Any?) = clave !in donde && clave !in reunidos

    /** Cuánto corrige: 0 es nada; de 1 a 4, los niveles de la base. */
    fun correccion(p: SharedPreferences) =
        if (p.getBoolean(Settings.PREF_AUTO_CORRECTION, Defaults.PREF_AUTO_CORRECTION)) Settings.readAutoCorrectAggressiveness(p) else 0
    fun corrige(p: SharedPreferences, nivel: Int) {
        p.edit { putBoolean(Settings.PREF_AUTO_CORRECTION, nivel > 0) }
        if (nivel > 0) Settings.applyAutoCorrectAggressivenessPreset(p, nivel)
    }

    enum class Modo(val nombre: Int) { TELEFONO(R.string.koe_modo_auto), CLARO(R.string.koe_modo_claro), OSCURO(R.string.koe_modo_oscuro) }

    /** null si el teclado lleva otro tema de colores. */
    fun modo(p: SharedPreferences): Modo? {
        val dia = p.getString(Settings.PREF_THEME_COLORS, Defaults.PREF_THEME_COLORS)
        val noche = p.getString(Settings.PREF_THEME_COLORS_NIGHT, Defaults.PREF_THEME_COLORS_NIGHT)
        val alterna = p.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT)
        return when {
            alterna && dia == KeyboardTheme.THEME_LIGHT && noche == KeyboardTheme.THEME_DARK -> Modo.TELEFONO
            !alterna && dia == KeyboardTheme.THEME_LIGHT -> Modo.CLARO
            !alterna && dia == KeyboardTheme.THEME_DARK -> Modo.OSCURO
            else -> null
        }
    }
    fun modo(p: SharedPreferences, m: Modo) {
        p.edit {
            putBoolean(Settings.PREF_THEME_DAY_NIGHT, m == Modo.TELEFONO)
            putString(Settings.PREF_THEME_COLORS, if (m == Modo.OSCURO) KeyboardTheme.THEME_DARK else KeyboardTheme.THEME_LIGHT)
            putString(Settings.PREF_THEME_COLORS_NIGHT, KeyboardTheme.THEME_DARK)
        }
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    /** Elegir un estilo deja también sus colores, por si había otro tema puesto. */
    fun estilo(p: SharedPreferences, cual: String) {
        p.edit {
            putString(Menus.PREF, cual)
            if (cual == Menus.SAMSUNG) {
                putString(Menus.PREF_DIA, Menus.SAMSUNG)
                putString(Menus.PREF_NOCHE, Menus.SAMSUNG)
            } else {
                if (p.getString(Menus.PREF_DIA, null) == Menus.SAMSUNG) putString(Menus.PREF_DIA, Menus.PAPEL.clave)
                if (p.getString(Menus.PREF_NOCHE, null) == Menus.SAMSUNG) putString(Menus.PREF_NOCHE, Menus.NEGRO.clave)
            }
        }
        modo(p, modo(p) ?: Modo.TELEFONO)
    }

    fun tema(p: SharedPreferences, noche: Boolean, t: Menus.Tono) {
        p.edit {
            putString(if (noche) Menus.PREF_NOCHE else Menus.PREF_DIA, t.clave)
            putString(Menus.PREF, if (t.marca) Menus.KOE else Menus.SAMSUNG)
        }
        val actual = modo(p)
        val destino = when {
            actual == Modo.TELEFONO -> Modo.TELEFONO
            actual == null -> Modo.TELEFONO
            noche -> Modo.OSCURO
            else -> Modo.CLARO
        }
        modo(p, destino)
    }

    private fun enlace(c: Context, destino: String, nombre: Int, que: Int? = null) = Setting(c, IR + destino, nombre, que) {
        Preference(name = it.title, description = it.description, onClick = { SettingsDestination.navigateTo(destino) }) { NextScreenIcon() }
    }

    fun ajustes(c: Context) = listOf(
        Setting(c, CORRECCION, R.string.autocorrect) { s ->
            val p = LocalContext.current.prefs()
            cambios()
            var abierto by rememberSaveable { mutableStateOf(false) }
            val niveles = listOf(R.string.koe_corr_0, R.string.koe_corr_1, R.string.koe_corr_2, R.string.koe_corr_3, R.string.koe_corr_4)
                .mapIndexed { i, n -> stringResource(n) to i }
            val actual = niveles[correccion(p).coerceIn(0, 4)]
            Preference(name = s.title, description = actual.first, onClick = { abierto = true })
            if (abierto) ListPickerDialog(
                onDismissRequest = { abierto = false }, items = niveles, selectedItem = actual, getItemName = { it.first },
                onItemSelected = { abierto = false; corrige(p, it.second) }, title = { Text(s.title) })
        },
        Setting(c, Boton.PREF, R.string.koe_boton) { s ->
            val ctx = LocalContext.current
            ListPreference(s, Boton.OPCIONES.map { Menus.nombre(it, ctx) to it.name }, ToolbarKey.VOICE.name) { KeyboardSwitcher.getInstance().setThemeNeedsReload() }
        },
        enlace(c, SettingsDestination.TextExpander, R.string.koe_atajos, R.string.koe_d_atajos),
        enlace(c, SettingsDestination.PersonalDictionaries, R.string.koe_mis_palabras, R.string.koe_d_mis_palabras),
        enlace(c, SettingsDestination.BlockedWords, R.string.edit_blocked_words, R.string.koe_d_bloqueadas),
        enlace(c, SettingsDestination.TextCorrection, R.string.koe_det_correccion),
        enlace(c, SettingsDestination.Suggestions, R.string.settings_screen_suggestions),
        enlace(c, SettingsDestination.GestureTyping, R.string.koe_det_gestos),
        enlace(c, SettingsDestination.AppearanceTheme, R.string.koe_det_colores),
        enlace(c, SettingsDestination.Appearance, R.string.koe_det_aspecto),
        enlace(c, SettingsDestination.Preferences, R.string.koe_det_teclas),
        enlace(c, SettingsDestination.Toolbar, R.string.koe_det_barra),
        enlace(c, SettingsDestination.AIIntegration, R.string.koe_ia, R.string.koe_d_ia),
        enlace(c, SettingsDestination.Libraries, R.string.koe_complementos, R.string.koe_d_complementos),
        enlace(c, SettingsDestination.Storage, R.string.koe_espacio, R.string.koe_d_espacio),
        enlace(c, SettingsDestination.Updates, R.string.koe_actualizar, R.string.koe_d_actualizar),
        enlace(c, SettingsDestination.Advanced, R.string.koe_avanzado, R.string.koe_d_avanzado2),
        enlace(c, SettingsDestination.About, R.string.koe_acerca),
    )
}

/** Vuelve a dibujar cuando cambia cualquier preferencia. */
@Composable
private fun cambios(): Int {
    val a = LocalContext.current.getActivity() as? SettingsActivity
    return remember(a) { a?.prefChanged ?: MutableStateFlow(0) }.collectAsState().value
}

@Composable
private fun Pagina(titulo: Int, lista: List<Any?>, alVolver: () -> Unit, cabecera: (@Composable () -> Unit)? = null) =
    SearchSettingsScreen(onClickBack = alVolver, title = stringResource(titulo), settings = lista, headerContent = cabecera)

@Composable fun PantallaEscritura(alVolver: () -> Unit) {
    val p = LocalContext.current.prefs()
    val n = cambios()
    val lista = remember(n) {
        if (p.getBoolean(Settings.PREF_SHOW_SUGGESTIONS, Defaults.PREF_SHOW_SUGGESTIONS)) Ajustes.escritura
        else Ajustes.escritura - setOf(Settings.PREF_BIGRAM_PREDICTIONS, Settings.PREF_SUGGEST_EMOJIS)
    }
    Pagina(R.string.koe_escritura, lista, alVolver)
}
@Composable fun PantallaTeclas(alVolver: () -> Unit) = Pagina(R.string.koe_teclas, Ajustes.teclas, alVolver)
@Composable fun PantallaBarra(alVolver: () -> Unit) {
    val p = LocalContext.current.prefs()
    val n = cambios()
    val lista = remember(n) {
        if (p.getBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, Defaults.PREF_ENABLE_CLIPBOARD_HISTORY)) Ajustes.barra
        else Ajustes.barra - setOf(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, Settings.PREF_CLIPBOARD_SKIP_SENSITIVE)
    }
    Pagina(R.string.koe_barra, lista, alVolver)
}
@Composable fun PantallaMas(alVolver: () -> Unit) = Pagina(R.string.koe_mas_opciones, Ajustes.mas, alVolver)
@Composable fun PantallaAspecto(alVolver: () -> Unit) = Pagina(R.string.koe_aspecto, Ajustes.aspecto, alVolver) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Modos()
        Temas()
    }
}

/** Selector de temas de día y de noche en Aspecto. */
@Composable
private fun Temas() {
    val p = LocalContext.current.prefs()
    cambios()
    val modo = Ajustes.modo(p)
    val diaActual = if (modo == null) null else Menus.temaDia(p).clave
    val nocheActual = if (modo == null) null else Menus.temaNoche(p).clave
    val c = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.koe_tema_dia), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (t in Menus.TEMAS_DIA) {
                Muestra(stringResource(t.nombre), t, t.marca, diaActual == t.clave, Modifier.weight(1f), compacto = true) {
                    Ajustes.tema(p, noche = false, t = t)
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
        }
        Text(stringResource(R.string.koe_tema_noche), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
        for (fila in Menus.TEMAS_NOCHE.chunked(3)) {
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (t in fila) {
                    Muestra(stringResource(t.nombre), t, t.marca, nocheActual == t.clave, Modifier.weight(1f), compacto = true) {
                        Ajustes.tema(p, noche = true, t = t)
                    }
                }
            }
        }
    }
}

/** koe. o parecido a Samsung, cada uno con su muestra. */
@Composable
fun Estilos() {
    val ctx = LocalContext.current
    val p = ctx.prefs()
    cambios()
    val modo = Ajustes.modo(p)
    val noche = modo == Ajustes.Modo.OSCURO || modo != Ajustes.Modo.CLARO && ResourceUtils.isNight(ctx.resources)
    val elegido = if (modo == null) null else if (Menus.sonPropios(p)) Menus.KOE else Menus.SAMSUNG
    val koeTono = if (noche) Menus.temaNoche(p).takeIf { it.marca } ?: Menus.NEGRO else Menus.PAPEL
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Muestra(stringResource(R.string.koe_menus_koe), koeTono, true, elegido == Menus.KOE, Modifier.weight(1f)) { Ajustes.estilo(p, Menus.KOE) }
        Muestra(stringResource(R.string.koe_menus_samsung), if (noche) Menus.SAMSUNG_OSCURO else Menus.SAMSUNG_CLARO, false, elegido == Menus.SAMSUNG, Modifier.weight(1f)) { Ajustes.estilo(p, Menus.SAMSUNG) }
    }
}

@Composable
private fun Muestra(nombre: String, t: Menus.Tono, marca: Boolean, elegido: Boolean, modifier: Modifier, compacto: Boolean = false, alTocar: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier.clip(RoundedCornerShape(if (compacto) 14.dp else 16.dp)).background(c.surfaceContainer)
        .border(if (elegido) 2.dp else 1.dp, if (elegido) c.primary else c.outlineVariant, RoundedCornerShape(if (compacto) 14.dp else 16.dp))
        .selectable(elegido, role = Role.RadioButton, onClick = alTocar).padding(if (compacto) 7.dp else 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.35f).clip(RoundedCornerShape(if (compacto) 7.dp else 9.dp))) {
            val u = size.width / 100f
            val alto = size.height / 6f
            fun tecla(x: Float, fila: Int, ancho: Float, color: Long) = drawRoundRect(Color(color), Offset(x * u, alto * fila + 2 * u),
                Size(ancho * u, alto - 3.5f * u), CornerRadius(1.8f * u))
            drawRect(Color(t.fondo))
            drawRect(Color(t.barra), size = Size(size.width, alto))
            for (i in 0..4) drawCircle(Color(t.gris).copy(alpha = .55f), 2.2f * u, Offset((9 + 17.5f * i) * u, alto / 2))
            for (fila in 1..3) for (i in 0..9) tecla(2 + 9.7f * i, fila, 8.2f, t.tecla)
            tecla(2f, 4, 12f, t.funcion)
            for (i in 0..6) tecla(16.5f + 9.7f * i, 4, 8.2f, t.tecla)
            tecla(86f, 4, 11.8f, t.funcion)
            tecla(2f, 5, 12f, t.funcion); tecla(15.6f, 5, 8.2f, t.funcion); tecla(25.3f, 5, 8.2f, t.tecla)
            tecla(35f, 5, 38.5f, t.tecla); tecla(75f, 5, 8.2f, t.tecla)
            tecla(84.7f, 5, 13.1f, if (marca) t.acento else t.funcion)
            drawCircle(if (marca) Color(t.sobre) else Color(t.acento), 1.8f * u, Offset(91.2f * u, alto * 5.5f + .2f * u))
        }
        Text(nombre, Modifier.padding(top = if (compacto) 7.dp else 10.dp, bottom = 2.dp), textAlign = TextAlign.Center, maxLines = 1,
            style = if (compacto) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
            color = if (elegido) c.primary else c.onSurface)
    }
}

/** Como el teléfono, claro u oscuro. */
@Composable
private fun Modos() {
    val p = LocalContext.current.prefs()
    cambios()
    val actual = Ajustes.modo(p)
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().papel().padding(4.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // Android 9 y anteriores no tienen modo oscuro del sistema
        for (m in Ajustes.Modo.entries) if (m != Ajustes.Modo.TELEFONO || Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val si = m == actual
            Text(stringResource(m.nombre), Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                .background(if (si) c.primary else Color.Transparent)
                .selectable(si, role = Role.RadioButton) { Ajustes.modo(p, m) }
                .heightIn(min = 44.dp).padding(vertical = 12.dp),
                textAlign = TextAlign.Center, maxLines = 1, style = MaterialTheme.typography.labelLarge, color = if (si) c.onPrimary else c.onSurface)
        }
    }
}

/** Una caja para escribir ahí mismo y ver cómo queda. */
@Composable
fun Prueba(modifier: Modifier = Modifier) {
    var texto by rememberSaveable { mutableStateOf("") }
    val c = MaterialTheme.colorScheme
    OutlinedTextField(texto, { texto = it }, modifier.fillMaxWidth(), shape = CircleShape, maxLines = 3,
        placeholder = { Text(stringResource(R.string.koe_prueba), Modifier.padding(start = 4.dp)) },
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = c.surfaceContainer, unfocusedContainerColor = c.surfaceContainer,
            unfocusedBorderColor = c.outlineVariant))
}

/** La portada de los ajustes. */
@Composable
fun PantallaPrincipal(alVolver: () -> Unit) = SearchSettingsScreen(
    onClickBack = alVolver, title = stringResource(R.string.ime_settings), settings = emptyList(), marca = true,
) {
    val ctx = LocalContext.current
    val p = ctx.prefs()
    val n = cambios()
    val asistente = (ctx.getActivity() as? SettingsActivity)?.welcomeWizardShowing == true
    Novedades(asistente)
    val novedad by AppUpdatesManager.updateState.collectAsState()
    val hayNuevo = remember(novedad) { AppUpdatesManager.hasAnyUpdate(ctx) }
    val idiomas = remember(n) { SubtypeSettings.getEnabledSubtypes(true).joinToString(", ") { it.displayName() } }
    val imm = remember { ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager }
    val activo = UncachedInputMethodManagerUtils.isThisImeEnabled(ctx, imm) && UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm)

    @Composable fun Fila(nombre: Int, que: String, icono: Int, destino: String? = null, aviso: Boolean = false, alTocar: () -> Unit = { SettingsDestination.navigateTo(destino!!) }) =
        Preference(name = stringResource(nombre), description = que, onClick = alTocar, icon = icono) { NextScreenIcon(hasUpdateBadge = aviso) }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (activo) Prueba()
        else Tarjeta { Fila(R.string.koe_activar, stringResource(R.string.koe_d_activar), R.drawable.ic_ime_switcher) { (ctx.getActivity() as? SettingsActivity)?.reopenWelcomeWizard() } }
        Tarjeta {
            Fila(R.string.koe_idiomas, idiomas, R.drawable.ic_settings_languages, SettingsDestination.Languages)
            Raya()
            Fila(R.string.koe_escritura, stringResource(R.string.koe_d_escritura), R.drawable.ic_settings_correction, Ajustes.ESCRITURA)
            Raya()
            Fila(R.string.koe_dictado, stringResource(R.string.koe_d_dictado), R.drawable.koe_micro) { ctx.startActivity(Intent(ctx, AjustesVoz::class.java)) }
        }
        Tarjeta {
            Fila(R.string.koe_aspecto, stringResource(R.string.koe_d_aspecto), R.drawable.ic_settings_appearance, Ajustes.ASPECTO)
            Raya()
            Fila(R.string.koe_teclas, stringResource(R.string.koe_d_teclas), R.drawable.ic_settings_preferences, Ajustes.TECLAS)
            Raya()
            Fila(R.string.koe_barra, stringResource(R.string.koe_d_barra), R.drawable.koe_portapapeles, Ajustes.BARRA)
        }
        Tarjeta {
            Fila(R.string.koe_privacidad, stringResource(R.string.koe_d_privacidad), R.drawable.ic_incognito_final, SettingsDestination.Privacy)
            Raya()
            Fila(R.string.koe_mas_opciones, stringResource(R.string.koe_d_mas_opciones), R.drawable.ic_settings_advanced, Ajustes.MAS, aviso = hayNuevo)
            if (ctx.packageName == "labs.almostnormal.koe") {
                Raya()
                Fila(R.string.koe_actualizar, AppUpdatesManager.getAppLatestVersion(ctx)
                    ?.takeIf { AppUpdatesManager.hasAppUpdate(ctx) } ?: BuildConfig.VERSION_NAME,
                    R.drawable.ic_settings_updates, SettingsDestination.Updates,
                    aviso = AppUpdatesManager.hasAppUpdate(ctx))
            }
        }
    }
}

/** Qué cambió, una vez por versión y nunca en una instalación nueva. */
@Composable
private fun Novedades(asistente: Boolean) {
    val ctx = LocalContext.current
    val p = ctx.prefs()
    var ver by rememberSaveable { mutableStateOf(false) }
    var available by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val veces = p.getInt("settings_open_count", 0)
        if (p.getInt(Settings.PREF_LAST_WHATS_NEW_VERSION, 0) < BuildConfig.VERSION_CODE && veces > 0) ver = true
        p.edit { putInt(Settings.PREF_LAST_WHATS_NEW_VERSION, BuildConfig.VERSION_CODE); putInt("settings_open_count", veces + 1) }
    }
    LaunchedEffect(asistente, ver) {
        if (asistente || ver || !p.getBoolean(AppUpdatesManager.PREF_AUTO_CHECK, true)) return@LaunchedEffect
        AppUpdatesManager.checkUpdatesIfNeeded(ctx)
        val tag = AppUpdatesManager.getAppLatestVersion(ctx)
        if (tag != null && AppUpdatesManager.hasAppUpdate(ctx) &&
            System.currentTimeMillis() >= p.getLong("koe_snooze_$tag", 0L)) available = tag
    }
    if (ver && !asistente) WhatsNewDialog(onDismissRequest = { ver = false })
    if (!ver && !asistente) available?.let { tag ->
        fun close() {
            p.edit { putLong("koe_snooze_$tag", System.currentTimeMillis() + 86_400_000L) }
            available = null
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { close() },
            title = { Text(stringResource(R.string.koe_new_release, tag)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { close(); AppUpdatesManager.download(ctx, tag) }) {
                    Text(stringResource(R.string.koe_install_update))
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { close() }) { Text(stringResource(R.string.koe_later)) }
            }
        )
    }
}
