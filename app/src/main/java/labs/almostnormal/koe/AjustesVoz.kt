// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.latin.R
import helium314.keyboard.settings.Theme
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


class AjustesVoz : ComponentActivity() {
    private var pedido = false
    private var pulso by mutableIntStateOf(0)
    private val permiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) { pulso++ }
    private fun hayMicro() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    private fun pedirMicro() {
        // Tras un rechazo definitivo Android ya no pregunta: hay que ir a los ajustes de la app.
        if (pedido && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        else { pedido = true; permiso.launch(Manifest.permission.RECORD_AUDIO) }
    }
    override fun onResume() { super.onResume(); pulso++ }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Theme { Surface(Modifier.fillMaxSize()) { Pantalla() } } }
    }

    @Composable private fun Pantalla() {
        pulso
        val micro = hayMicro()
        val bajando = Modelo.bajando
        val parakeet = Modelo.parakeet(this)
        val extra = Modelo.ampliado(this)
        var avanzados by rememberSaveable { mutableStateOf(false) }
        var dialogo by rememberSaveable { mutableStateOf(false) }
        var descarga by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(bajando) {
            while (bajando && Modelo.bajando) { delay(500); pulso++ }
            if (bajando) pulso++
        }
        val nombres = listOf("Español", "English", "Italiano", "Português", "Français", "Deutsch")
        val opciones = listOf(stringResource(R.string.koe_auto)) + nombres.take(if (extra) 6 else 4)
        val actual = Modelo.idioma(this) + 1
        if (dialogo) AlertDialog(
            onDismissRequest = { dialogo = false },
            title = { Text(stringResource(R.string.koe_idioma_voz)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    opciones.forEachIndexed { i, nombre ->
                        TextButton({
                            Modelo.idioma(this@AjustesVoz, i - 1)
                            dialogo = false
                            pulso++
                        }, Modifier.fillMaxWidth()) { Text(if (actual == i) "✓  $nombre" else nombre) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton({ dialogo = false }) { Text(stringResource(android.R.string.cancel)) } }
        )
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp)) {
            Text(stringResource(R.string.koe_dictado), fontFamily = Sello.titulo, fontSize = 28.sp, lineHeight = 34.sp)
            Text(stringResource(R.string.koe_dictado_que), Modifier.padding(top = 8.dp, bottom = 24.dp),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Tarjeta {
                Column(Modifier.padding(20.dp)) {
                    if (micro) Estado(stringResource(R.string.koe_micro_listo))
                    else Boton(stringResource(R.string.koe_micro)) { pedirMicro() }
                    val motor = if (parakeet) "Parakeet" else "TinyASR"
                    Text(stringResource(R.string.koe_motor, motor), Modifier.padding(top = 16.dp),
                        style = MaterialTheme.typography.titleMedium)
                    if (!parakeet) {
                        TextButton({ dialogo = true }) {
                            Text(stringResource(R.string.koe_idioma_valor, opciones[actual]))
                        }
                        Text(stringResource(R.string.koe_voz_lista))
                        if (extra) Text(stringResource(R.string.koe_extra_listo))
                        else {
                            TextButton({ descarga = !descarga }) { Text(stringResource(R.string.koe_otros)) }
                            if (descarga) TextButton({
                                Modelo.bajar(this@AjustesVoz, true)
                                pulso++
                            }, enabled = !bajando) { Text(stringResource(R.string.koe_pack)) }
                        }
                    } else Text(stringResource(R.string.koe_para_auto))
                    TextButton({ avanzados = !avanzados }) {
                        Text(stringResource(R.string.koe_avanzados) + if (avanzados) "  −" else "  +")
                    }
                    if (avanzados) {
                        if (Modelo.listo(this@AjustesVoz)) {
                            TextButton({
                                Modelo.seleccionar(this@AjustesVoz, !parakeet)
                                pulso++
                            }) { Text(stringResource(if (parakeet) R.string.koe_usar_tiny else R.string.koe_usar_para)) }
                        } else TextButton({
                            Modelo.bajar(this@AjustesVoz, false)
                            pulso++
                        }, enabled = !bajando) { Text(stringResource(R.string.koe_bajar)) }
                    }
                    if (bajando) {
                        Text(stringResource(R.string.koe_bajando, Modelo.porcentaje()))
                        LinearProgressIndicator({ Modelo.porcentaje() / 100f }, Modifier.fillMaxWidth())
                    } else Modelo.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (micro) Text(stringResource(R.string.koe_todo_listo), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
            SeccionCorrector()
        }
    }

    @Composable private fun SeccionCorrector() {
        val contexto = this@AjustesVoz
        val scope = rememberCoroutineScope()
        val prefs = remember { CorrectorLocal.prefs(contexto) }
        var limpiar by remember { mutableStateOf(prefs.getBoolean("limpiar_dictado", true)) }
        var modo by remember { mutableStateOf(CorrectorLocal.modo(contexto)) }
        var ocupado by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var disponible by remember { mutableStateOf<Boolean?>(null) }
        var mb by remember { mutableStateOf<Long?>(null) }
        LaunchedEffect(pulso, ocupado) {
            if (!ocupado) {
                disponible = withContext(Dispatchers.IO) { CorrectorNativo.disponible }
                mb = withContext(Dispatchers.IO) {
                    CorrectorLocal.archivo(contexto).takeIf(CorrectorLocal::valido)?.length()?.div(1024 * 1024)
                }
            }
        }
        val importar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch {
                ocupado = true
                error = null
                val resultado = CorrectorLocal.importarDesdeUri(contexto, uri)
                pulso++
                if (resultado.isFailure) error = "No se pudo importar. Elige un modelo GGUF de más de 1 MB."
                ocupado = false
            }
        }
        Tarjeta(Modifier.padding(top = 16.dp)) {
            Column(Modifier.padding(20.dp)) {
                Text("Corrector de texto local (sin internet)", style = MaterialTheme.typography.titleMedium)
                val motor = when (CorrectorLocal.backend) {
                    2 -> "Hexagon NPU"
                    1 -> "CPU (respaldo de NPU)"
                    0 -> "CPU"
                    null -> "Hexagon NPU o CPU al primer uso"
                    else -> "No se pudo cargar"
                }
                Text(if (mb != null) "Instalado · $mb MB · $motor" else "No instalado",
                    Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (disponible == false) Text("El motor local no está disponible en esta versión.")
                Button({ importar.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = disponible == true && !ocupado, shape = RoundedCornerShape(10.dp)) {
                    Text("Importar modelo (.gguf)")
                }
                if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (mb != null) TextButton({
                    scope.launch {
                        ocupado = true
                        error = if (CorrectorLocal.eliminar(contexto)) null else "No se pudo eliminar el modelo."
                        pulso++
                        ocupado = false
                    }
                }, enabled = !ocupado) { Text("Eliminar modelo", color = MaterialTheme.colorScheme.error) }
                Row(Modifier.fillMaxWidth().toggleable(limpiar, role = Role.Switch) {
                    limpiar = it
                    prefs.edit().putBoolean("limpiar_dictado", it).apply()
                }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Limpiar dictado automáticamente", Modifier.weight(1f))
                    Switch(limpiar, onCheckedChange = null)
                }
                Text("Modo predeterminado", style = MaterialTheme.typography.titleSmall)
                for ((opcion, nombre) in listOf(Modo.CORREGIR to "Corregir", Modo.FORMAL to "Más formal",
                    Modo.CONCISO to "Más corto")) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(modo == opcion, role = Role.RadioButton) {
                        modo = opcion
                        prefs.edit().putString("modo_predeterminado", opcion.tag).apply()
                    }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(modo == opcion, onClick = null)
                        Text(nombre, Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
    }

    @Composable private fun Boton(texto: String, alTocar: () -> Unit) =
        Button(alTocar, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(10.dp)) { Text(texto) }
}
