package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdMobManager
import com.example.data.UserPreferences
import com.example.firebase.FirestoreProvider
import com.example.firebase.configureAppCheck
import com.example.ui.AppNavigation
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.FdtProTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)
        // Configure Firestore persistent disk cache before any queries or listeners attach
        FirestoreProvider.getInstance(this)
        enableEdgeToEdge()
        setContent {
            val prefs = remember { UserPreferences(applicationContext) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
            FdtProTheme(themeMode = themeMode) {
                AppNavigation()
            }
        }

        // Defer Google UMP privacy consent and Mobile Ads initialization until after
        // the window content container is created and attached.
        window.decorView.post {
            if (!isFinishing && !isDestroyed) {
                AdMobManager.requestConsentAndInitialize(this)
            }
        }
    }
}
