// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

/** Lo útil dentro de un texto copiado: números, correos y enlaces, para pegar solo eso. */
object Recorte {
    enum class Tipo { NUMERO, CORREO, ENLACE }
    data class Dato(val tipo: Tipo, val valor: String)

    private val CORREO = Regex("""[\w.+-]+@[\w-]+(?:\.[\w-]+)+""")
    private val ENLACE = Regex("""(?:https?://|www\.)[^\s<>"«»]+""", RegexOption.IGNORE_CASE)
    // cuatro dígitos o más, con los separadores de teléfonos, tarjetas, cuentas y cantidades
    private val NUMERO = Regex("""(?<![\p{L}\d_])\+?\(?\d(?:[ \u00A0.,()-]{0,2}\d){3,}(?![\p{L}\d_])""")
    private val FECHA = Regex("""\d{4}-\d{1,2}-\d{1,2}|\d{1,2}[-.]\d{1,2}[-.]\d{2,4}""")
    private const val LARGO = 5000

    fun datos(texto: CharSequence, max: Int = 3): List<Dato> {
        var resto = texto.take(LARGO).toString()
        val salida = mutableListOf<Pair<Int, Dato>>()
        fun saca(tipo: Tipo, r: Regex, arregla: (String) -> String?) {
            for (m in r.findAll(resto)) arregla(m.value)?.let { salida += m.range.first to Dato(tipo, it) }
            resto = r.replace(resto) { " ".repeat(it.value.length) } // un número dentro de un enlace no cuenta aparte
        }
        saca(Tipo.ENLACE, ENLACE) { it.trimEnd('.', ',', ';', ':', ')', '!', '?', '\'') }
        saca(Tipo.CORREO, CORREO) { it }
        saca(Tipo.NUMERO, NUMERO) { if (FECHA.matches(it)) null else it }
        return salida.sortedBy { it.first }.map { it.second }.distinct().take(max)
    }

    /** Para un campo que solo acepta números: sin espacios ni guiones. Coma decimal o de miles según dónde esté. */
    fun soloNumero(valor: String): String {
        val s = valor.filter { it.isDigit() || it == '.' || it == ',' || it == '+' }
        val decimal = maxOf(s.lastIndexOf('.'), s.lastIndexOf(',')).takeIf { it >= 0 && s.length - it - 1 in 1..2 }
        return s.filterIndexed { i, c -> c.isDigit() || i == decimal || c == '+' && i == 0 }.replace(',', '.')
    }

    /** Vista previa corta, en un solo renglón. */
    fun vista(texto: CharSequence, max: Int = 60): String =
        texto.take(max * 4).toString().trim().replace(Regex("""\s+"""), " ").let { if (it.length > max) it.take(max).trimEnd() + "…" else it }
}
