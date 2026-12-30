// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.settings.Settings
import labs.almostnormal.koe.Sello

@Composable
fun Theme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Sello.oscuro else Sello.claro,
        typography = Sello.tipografia,
        //shapes = Shapes(),
        content = content
    )
}

/** Corner shape of the keyboard's keys, for fields that should match them. */
@Composable
fun keyCornerShape() = RoundedCornerShape((Settings.getValues().mKeyBorderRadius.takeIf { it >= 0f } ?: 8f).dp)
