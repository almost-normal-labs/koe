// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.net.Uri
import helium314.keyboard.latin.ai.AiResultChecks
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.InputTypeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

enum class Modo(val tag: String) {
    CORREGIR("CORREGIR"), DICTADO("DICTADO"), FORMAL("FORMAL"), CONCISO("CONCISO")
}

object CorrectorLocal {
    private val cola = Executors.newSingleThreadScheduledExecutor()
    private val hilo = cola.asCoroutineDispatcher()
    private val dictado by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private val generacion = AtomicLong()
    private var pausa: ScheduledFuture<*>? = null
    @Volatile private var cargado = false
    @Volatile var backend: Int? = null
        private set

    internal fun archivo(context: Context) = File(context.noBackupFilesDir, "gec/koe-gec-0.6b.gguf")
    internal fun valido(file: File): Boolean = runCatching {
        file.length() > 1024 * 1024 && DataInputStream(file.inputStream()).use {
            it.readInt() == 0x47475546 // GGUF
        }
    }.getOrDefault(false)

    fun listo(context: Context) = valido(archivo(context)) && CorrectorNativo.disponible
    internal fun prefs(context: Context) = context.getSharedPreferences("koe_gec", Context.MODE_PRIVATE)
    fun modo(context: Context) = Modo.entries.firstOrNull {
        it != Modo.DICTADO && it.tag == prefs(context).getString("modo_predeterminado", null)
    } ?: Modo.CORREGIR

    @JvmStatic fun privado(context: Context): Boolean {
        val valores = Settings.getValues()
        if (valores.mIncognitoModeEnabled || valores.mInputAttributes.mIsPasswordField) return true
        if (context !is InputMethodService) return false
        val editor = context.currentInputEditorInfo ?: return true
        return InputTypeUtils.isAnyPasswordInputType(editor.inputType)
    }

    @JvmStatic fun debeLimpiarDictado(context: Context) = !privado(context) &&
        prefs(context).getBoolean("limpiar_dictado", true) && listo(context)

    internal fun procesar(motor: MotorCorreccion, modo: Modo, texto: String,
                          secreto: Boolean, incognito: Boolean): String? {
        if (secreto || incognito || texto.isBlank()) return null
        val salida = motor.correct(modo.tag, texto, 512) ?: return null
        return with(AiResultChecks) {
            val respuesta = splitThoughts(salida).second.trim()
            val limpio = stripAddedQuotes(cutPromptTurns(cutReasoning(respuesta, texto), texto), texto)
            if (limpio.isBlank() || isCutOff(limpio, texto, MIN_PROOFREAD_SHARE) ||
                isFarTooLong(limpio, texto) || limpio.contains("<think>", true) ||
                limpio.contains("</think>", true)) return null
            if (modo == Modo.DICTADO && texto.startsWith(' ')) " $limpio" else limpio
        }
    }

    // El contexto de llama es global. Solo cancel() puede ejecutarse durante la inferencia.
    fun cancelar() {
        generacion.incrementAndGet()
        if (cargado) CorrectorNativo.cancel()
    }

    private fun descargar() {
        pausa?.cancel(false)
        if (cargado) CorrectorNativo.unload()
        cargado = false
    }

    suspend fun corregir(context: Context, modo: Modo, texto: String): String? {
        val turno = generacion.get()
        if (privado(context) || texto.isBlank()) return null
        val resultado = withContext(hilo) {
            if (turno != generacion.get() || privado(context) || !listo(context)) return@withContext null
            try {
                if (!cargado) {
                    val codigo = CorrectorNativo.load(archivo(context).absolutePath,
                        prefs(context).getBoolean("usar_npu", true))
                    backend = codigo
                    if (codigo < 0) return@withContext null
                    cargado = true
                }
                if (turno != generacion.get() || privado(context)) return@withContext null
                val valores = Settings.getValues()
                procesar(CorrectorNativo::correct, modo, texto,
                    valores.mInputAttributes.mIsPasswordField, valores.mIncognitoModeEnabled)
            } catch (_: UnsatisfiedLinkError) {
                null
            } finally {
                pausa?.cancel(false)
                if (cargado) pausa = cola.schedule(::descargar, 5, TimeUnit.MINUTES)
            }
        }
        return resultado?.takeIf { turno == generacion.get() && !privado(context) }
    }

    fun interface Resultado { fun recibir(texto: String) }

    @JvmStatic fun corregirAsync(context: Context, modo: Modo, texto: String, resultado: Resultado) {
        dictado.launch { corregir(context, modo, texto)?.let(resultado::recibir) }
    }

    suspend fun corregirPredeterminado(context: Context, texto: String): Result<String> =
        corregir(context, modo(context), texto)?.let { Result.success(it) }
            ?: Result.failure(IllegalStateException("No se pudo corregir el texto de forma segura."))

    suspend fun importarDesdeUri(context: Context, uri: Uri): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val destino = archivo(context)
            destino.parentFile!!.mkdirs()
            val parte = File.createTempFile("gec", ".part", destino.parentFile)
            try {
                requireNotNull(context.contentResolver.openInputStream(uri)).use { entrada ->
                    parte.outputStream().use { entrada.copyTo(it) }
                }
                require(valido(parte)) { "Se requiere un archivo GGUF de más de 1 MB." }
                cancelar()
                withContext(hilo) {
                    descargar()
                    backend = null
                    check(parte.renameTo(destino)) { "No se pudo instalar el modelo." }
                }
                destino
            } finally {
                parte.delete()
            }
        }
    }

    suspend fun eliminar(context: Context): Boolean {
        cancelar()
        return withContext(hilo) {
            descargar()
            backend = null
            archivo(context).delete()
        }
    }
}
