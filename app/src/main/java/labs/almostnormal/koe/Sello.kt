// SPDX-License-Identifier: GPL-3.0-only
package labs.almostnormal.koe

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.latin.R

/** «Sello sereno», la identidad de hibi. y zeni: papel, tinta y un solo acento bermellón. */
object Sello {
    val claro = lightColorScheme(
        primary = Color(0xFFC23B22), onPrimary = Color.White,
        primaryContainer = Color(0xFFF9E3DE), onPrimaryContainer = Color(0xFFA8321C), inversePrimary = Color(0xFFFF8268),
        secondary = Color(0xFF34437F), onSecondary = Color.White,
        secondaryContainer = Color(0xFFEFE8DB), onSecondaryContainer = Color(0xFF1E1C20),
        tertiary = Color(0xFF23705F), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE3F1EE), onTertiaryContainer = Color(0xFF23705F),
        background = Color(0xFFF6F1E8), onBackground = Color(0xFF1E1C20),
        surface = Color(0xFFF6F1E8), onSurface = Color(0xFF1E1C20),
        surfaceVariant = Color(0xFFEFE8DB), onSurfaceVariant = Color(0xFF5A524A), surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFF1E1C20), inverseOnSurface = Color(0xFFF6F1E8),
        error = Color(0xFFA8321C), onError = Color.White,
        errorContainer = Color(0xFFF9E3DE), onErrorContainer = Color(0xFFA8321C),
        outline = Color(0xFF8F8475), outlineVariant = Color(0xFFE8DFCF), scrim = Color(0xFF1E1C20),
        surfaceBright = Color.White, surfaceDim = Color(0xFFEFE8DB),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFEFE8DB),
    )
    val oscuro = darkColorScheme(
        primary = Color(0xFFFF8268), onPrimary = Color(0xFF281814),
        primaryContainer = Color(0xFF502E2B), onPrimaryContainer = Color(0xFFFFAD98), inversePrimary = Color(0xFFC23B22),
        secondary = Color(0xFFB4BEFF), onSecondary = Color(0xFF242326),
        secondaryContainer = Color(0xFF333033), onSecondaryContainer = Color(0xFFF6F1E8),
        tertiary = Color(0xFF8EDACC), onTertiary = Color(0xFF203F3B),
        tertiaryContainer = Color(0xFF203F3B), onTertiaryContainer = Color(0xFF8EDACC),
        background = Color(0xFF19181B), onBackground = Color(0xFFF6F1E8),
        surface = Color(0xFF19181B), onSurface = Color(0xFFF6F1E8),
        surfaceVariant = Color(0xFF333033), onSurfaceVariant = Color(0xFFC9C0B5), surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFFF6F1E8), inverseOnSurface = Color(0xFF1E1C20),
        error = Color(0xFFFFAD98), onError = Color(0xFF281814),
        errorContainer = Color(0xFF502E2B), onErrorContainer = Color(0xFFFFAD98),
        outline = Color(0xFF948A81), outlineVariant = Color(0xFF454044), scrim = Color.Black,
        surfaceBright = Color(0xFF333033), surfaceDim = Color(0xFF19181B),
        surfaceContainerLowest = Color(0xFF19181B), surfaceContainerLow = Color(0xFF242326), surfaceContainer = Color(0xFF242326),
        surfaceContainerHigh = Color(0xFF242326), surfaceContainerHighest = Color(0xFF333033),
    )

    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
    private fun albert(w: Int) = Font(R.font.albert_sans, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    val texto = FontFamily(albert(400), albert(500), albert(600), albert(700), albert(800))
    val titulo = FontFamily(Font(R.font.dela_gothic_one, FontWeight.Normal))

    val tipografia: Typography = Typography().run {
        fun TextStyle.a(w: Int? = null) = copy(fontFamily = texto, fontWeight = w?.let { FontWeight(it) } ?: fontWeight, letterSpacing = 0.sp)
        Typography(
            displayLarge = displayLarge.a(800), displayMedium = displayMedium.a(800), displaySmall = displaySmall.a(800),
            headlineLarge = headlineLarge.a(800), headlineMedium = headlineMedium.a(800), headlineSmall = headlineSmall.a(800),
            titleLarge = titleLarge.a(800), titleMedium = titleMedium.a(700), titleSmall = titleSmall.a(700),
            bodyLarge = bodyLarge.a(), bodyMedium = bodyMedium.a(), bodySmall = bodySmall.a(),
            labelLarge = labelLarge.a(700), labelMedium = labelMedium.a(600), labelSmall = labelSmall.a(600),
        )
    }

    fun tarjeta(primera: Boolean = true, ultima: Boolean = true): Shape = RoundedCornerShape(
        if (primera) 12.dp else 0.dp, if (primera) 12.dp else 0.dp, if (ultima) 12.dp else 0.dp, if (ultima) 12.dp else 0.dp)
}

/** Papel con borde fino. Una tarjeta puede repartirse en varias filas de una lista: solo la primera y la última la cierran. */
@Composable
fun Modifier.papel(primera: Boolean = true, ultima: Boolean = true): Modifier {
    val linea = MaterialTheme.colorScheme.outlineVariant
    return clip(Sello.tarjeta(primera, ultima)).background(MaterialTheme.colorScheme.surfaceContainer).drawWithContent {
        drawContent()
        val g = 1.dp.toPx(); val r = 12.dp.toPx()
        val arriba = if (primera) g / 2 else -2 * r
        val abajo = if (ultima) size.height - g / 2 else size.height + 2 * r
        drawRoundRect(linea, Offset(g / 2, arriba), Size(size.width - g, abajo - arriba), CornerRadius(r - g / 2), Stroke(g))
    }
}

@Composable
fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().papel(), content = contenido)

@Composable
fun Raya() = HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .7f))

@Composable
fun TituloSeccion(texto: String, modifier: Modifier = Modifier) = Text(
    texto, modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
    style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 26.sp), color = MaterialTheme.colorScheme.onSurface,
)

@Composable
fun Marca() = Row(verticalAlignment = Alignment.CenterVertically) {
    Image(painterResource(R.drawable.koe_sello), null, Modifier.size(34.dp))
    Text("koe.", Modifier.padding(start = 10.dp), fontFamily = Sello.titulo, fontSize = 28.sp, lineHeight = 34.sp, color = MaterialTheme.colorScheme.onSurface)
}

/** Etiqueta con punto, como el estado de sincronización en zeni. */
@Composable
fun Estado(texto: String, bien: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val tinta = if (bien) c.onTertiaryContainer else c.onPrimaryContainer
    Row(Modifier.clip(CircleShape).background(if (bien) c.tertiaryContainer else c.primaryContainer).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(tinta))
        Text(texto, Modifier.padding(start = 7.dp), style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 18.sp), color = tinta)
    }
}
