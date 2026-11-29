package com.privacyguard.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.privacyguard.app.R
import com.privacyguard.app.ui.components.IconBubble
import com.privacyguard.app.ui.components.SpeechBubble
import com.privacyguard.app.ui.components.Wardrion
import com.privacyguard.app.ui.components.WardrionMood
import com.privacyguard.app.ui.theme.PgColors

/** First-launch consent: states exactly what the app reads, and that nothing leaves the device. */
@Composable
fun ConsentScreen(onAccept: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Wardrion(WardrionMood.CHEER, Modifier.align(Alignment.CenterHorizontally), size = 170.dp)
            Text(stringResource(R.string.consent_title), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
            SpeechBubble(stringResource(R.string.msg_intro), Modifier.fillMaxWidth())
            Text(stringResource(R.string.consent_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ConsentPoint(Icons.Outlined.PhoneAndroid, R.string.consent_local_title, R.string.consent_local_text)
            ConsentPoint(Icons.Outlined.CloudOff, R.string.consent_no_internet_title, R.string.consent_no_internet_text)
            ConsentPoint(Icons.Outlined.Visibility, R.string.consent_reads_title, R.string.consent_reads_text)
            ConsentPoint(Icons.Outlined.ToggleOn, R.string.consent_optional_title, R.string.consent_optional_text)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onAccept, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.consent_accept)) }
        }
    }
}

@Composable
private fun ConsentPoint(icon: ImageVector, title: Int, text: Int) {
    Row(verticalAlignment = Alignment.Top) {
        IconBubble(icon, PgColors.Green400, 36.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
