// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.dialogs

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R

/** Shown once per app version on the first settings open after an update. */
@Composable
fun WhatsNewDialog(onDismissRequest: () -> Unit) {
    PreferenceDialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.updates_whats_new_title, BuildConfig.VERSION_NAME),
        scrollContent = true,
    ) {
        Text(
            text = stringResource(R.string.koe_novedades),
            style = MaterialTheme.typography.bodyMedium,
            lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.4f,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
