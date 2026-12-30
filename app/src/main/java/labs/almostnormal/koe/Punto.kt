// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.dialogs.ThreeButtonAlertDialog
import helium314.keyboard.settings.preferences.Preference

/** Los símbolos que salen al mantener el punto. Se guardan separados por espacios, en el orden en que aparecen. */
object Punto {
    const val PREF = "koe_punto"
    const val COLUMNAS = 6
    /** Los de Samsung; donde ellos ponen el lápiz de editar, aquí va «¿». */
    const val INICIALES = "… @ ' ! ? , ¿ & ^ % $ #"
    val PARA_ELEGIR = ("… @ ' ! ? , ¿ ¡ & ^ % $ # - _ / \\ : ; \" ( ) [ ] { } < > = + * ~ | ° € £ ¥ « » “ ” ‘ ’ – — • · × ÷ ± § © ® ™ ¢ № ¶ ← → ↑ ↓ √ ≈ ≠ ≤ ≥ ∞ π").split(' ')

    fun lee(guardado: String?): List<String> =
        (guardado ?: INICIALES).split(' ').filter { it.isNotEmpty() }.distinct().take(12).ifEmpty { INICIALES.split(' ') }

    /** Pone [nuevo] en la casilla [i]. Si ya estaba en otra, las dos se intercambian: nunca hay repetidos. */
    fun cambia(lista: List<String>, i: Int, nuevo: String): List<String> {
        val otra = lista.indexOf(nuevo)
        return lista.mapIndexed { j, s -> if (j == i) nuevo else if (j == otra) lista[i] else s }
    }

    /** Como los espera el teclado: los signos que para él significan otra cosa llevan una barra delante. */
    fun teclas(lista: List<String>): List<String> =
        listOf("${Key.POPUP_KEYS_FIXED_ORDER}${minOf(COLUMNAS, lista.size)}") + lista.map { if (it.length == 1 && it[0] in "\\,@%#|!") "\\" + it else it }
}

/** La ventana imita la que sale al mantener el punto: se toca una casilla y después el símbolo que va ahí. */
@Composable
fun AjustePunto(ajuste: Setting) {
    val prefs = LocalContext.current.prefs()
    var abierta by rememberSaveable { mutableStateOf(false) }
    Preference(name = ajuste.title, description = Punto.lee(prefs.getString(ajuste.key, null)).joinToString("  "), onClick = { abierta = true })
    if (!abierta) return
    var texto by rememberSaveable { mutableStateOf(Punto.lee(prefs.getString(ajuste.key, null)).joinToString(" ")) }
    var casilla by rememberSaveable { mutableIntStateOf(0) }
    val lista = Punto.lee(texto)
    fun recarga() { KeyboardLayoutSet.onSystemLocaleChanged(); KeyboardSwitcher.getInstance().setThemeNeedsReload() }
    ThreeButtonAlertDialog(
        onDismissRequest = { abierta = false },
        onConfirmed = { prefs.edit { if (texto == Punto.INICIALES) remove(ajuste.key) else putString(ajuste.key, texto) }; recarga() },
        title = { Text(ajuste.title) },
        cancelButtonText = stringResource(android.R.string.cancel),
        neutralButtonText = if (texto != Punto.INICIALES) stringResource(R.string.button_default) else null,
        onNeutral = { texto = Punto.INICIALES; casilla = 0 },
        scrollContent = true,
        content = {
            Column {
                Text(stringResource(R.string.koe_punto_como), Modifier.padding(bottom = 12.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Rejilla(lista, Punto.COLUMNAS, casilla) { casilla = it }
                Text(stringResource(R.string.koe_punto_cambiar, lista[casilla]), Modifier.padding(top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
                Rejilla(Punto.PARA_ELEGIR, 8, null) { texto = Punto.cambia(lista, casilla, Punto.PARA_ELEGIR[it]).joinToString(" ") }
            }
        }
    )
}

@Composable
private fun Rejilla(simbolos: List<String>, columnas: Int, elegida: Int?, alTocar: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        simbolos.chunked(columnas).forEachIndexed { f, fila ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fila.forEachIndexed { k, s ->
                    val i = f * columnas + k
                    val forma = RoundedCornerShape(8.dp)
                    Box(Modifier.weight(1f).height(if (elegida != null) 48.dp else 40.dp).clip(forma)
                        .background(if (i == elegida) c.primaryContainer else c.secondaryContainer)
                        .then(if (i == elegida) Modifier.border(2.dp, c.primary, forma) else Modifier)
                        .semantics { contentDescription = s; selected = i == elegida }
                        .clickable(role = Role.Button) { alTocar(i) }, contentAlignment = Alignment.Center) {
                        Text(s, fontSize = if (elegida != null) 20.sp else 17.sp, textAlign = TextAlign.Center,
                            color = if (i == elegida) c.onPrimaryContainer else c.onSecondaryContainer)
                    }
                }
                repeat(columnas - fila.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
