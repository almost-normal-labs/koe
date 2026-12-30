// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import android.content.Intent
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.UncachedInputMethodManagerUtils
import helium314.keyboard.latin.utils.getActivity
import kotlinx.coroutines.delay

/**
 * La configuración inicial: activar koe., elegirlo y escribir. Los idiomas y sus diccionarios ya se ponen solos,
 * y el micrófono se pide la primera vez que se dicta.
 */
@Composable
fun Inicio(cerrar: () -> Unit, terminar: () -> Unit) {
    val ctx = LocalContext.current
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    fun va() = when {
        !UncachedInputMethodManagerUtils.isThisImeEnabled(ctx, imm) -> 0
        !UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm) -> 1
        else -> 2
    }
    var paso by rememberSaveable { mutableIntStateOf(va()) }
    LaunchedEffect(Unit) {
        while (true) {
            val ahora = va()
            // al encender koe. en los ajustes del teléfono, vuelve solo
            if (paso == 0 && ahora > 0) ctx.getActivity()?.let {
                runCatching { it.startActivity(Intent(it, it.javaClass).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
            }
            paso = ahora
            delay(300)
        }
    }
    BackHandler { cerrar() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f).widthIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.koe_sello), null, Modifier.size(if (paso == 2) 64.dp else 96.dp))
                Text(stringResource(when (paso) { 0 -> R.string.koe_ini_0; 1 -> R.string.koe_ini_1; else -> R.string.koe_ini_2 }),
                    Modifier.padding(top = 24.dp), fontFamily = Sello.titulo, fontSize = 30.sp, lineHeight = 38.sp, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground)
                Text(stringResource(when (paso) { 0 -> R.string.koe_ini_d0; 1 -> R.string.koe_ini_d1; else -> R.string.koe_ini_d2 }),
                    Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (paso == 2) {
                    Box(Modifier.padding(top = 24.dp)) { Estilos() }
                    Prueba(Modifier.padding(top = 16.dp))
                }
            }
            if (paso < 2) Row(Modifier.padding(vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0..1) Box(Modifier.size(if (i == paso) 24.dp else 8.dp, 8.dp).clip(CircleShape)
                    .background(if (i <= paso) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
            }
            Button({
                when (paso) {
                    0 -> ctx.startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS))
                    1 -> imm.showInputMethodPicker()
                    else -> terminar()
                }
            }, Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(top = if (paso == 2) 12.dp else 0.dp).heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) {
                Text(stringResource(when (paso) { 0 -> R.string.koe_ini_b0; 1 -> R.string.koe_ini_b1; else -> R.string.koe_listo }),
                    style = MaterialTheme.typography.titleMedium)
            }
            TextButton(cerrar, Modifier.padding(top = 4.dp)) {
                Text(stringResource(if (paso == 2) R.string.koe_ini_ajustes else R.string.koe_ini_luego), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
