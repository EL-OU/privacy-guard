package com.privacyguard.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privacyguard.app.appContainer
import com.privacyguard.app.ui.navigation.PrivacyGuardRoot
import com.privacyguard.app.ui.screens.ConsentScreen
import com.privacyguard.app.ui.theme.PrivacyGuardTheme

/** AppCompatActivity (not ComponentActivity) so in-app language switching works on Android 10-12. */
class MainActivity : AppCompatActivity() {

    private var pendingPackage by mutableStateOf<String?>(null)
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        pendingPackage = intent?.getStringExtra(EXTRA_PACKAGE)
        pendingRoute = intent?.getStringExtra(EXTRA_ROUTE)
        val settings = appContainer.settings

        setContent {
            val s by settings.state.collectAsStateWithLifecycle()
            PrivacyGuardTheme(s.themeMode) {
                if (!s.consentAccepted) {
                    ConsentScreen(onAccept = { settings.update { it.copy(consentAccepted = true) } })
                } else {
                    PrivacyGuardRoot(
                        openPackage = pendingPackage,
                        openRoute = pendingRoute,
                        onOpened = { pendingPackage = null; pendingRoute = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_PACKAGE)?.let { pendingPackage = it }
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute = it }
    }

    companion object {
        const val EXTRA_PACKAGE = "com.privacyguard.app.extra.PACKAGE"
        const val EXTRA_ROUTE = "com.privacyguard.app.extra.ROUTE"
        const val ROUTE_ALERTS = "alerts"
    }
}
