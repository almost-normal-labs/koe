// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

object CorrectorNativo {
    val disponible = try {
        for (lib in listOf("ggml-base", "ggml", "llama", "koegec")) System.loadLibrary(lib)
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    @JvmStatic external fun load(path: String, preferNpu: Boolean): Int
    @JvmStatic external fun unload()
    @JvmStatic external fun cancel()
    @JvmStatic external fun correct(mode: String, text: String, maxTokens: Int): String?
}

internal fun interface MotorCorreccion {
    fun correct(mode: String, text: String, maxTokens: Int): String?
}
