package com.rasya.appforrf

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rasya.appforrf.data.UiPreferencesStore
import com.rasya.appforrf.ui.AppForRfApp
import com.rasya.appforrf.ui.theme.AppForRFTheme

class MainActivity : ComponentActivity() {
    private val previewRefreshHandler = Handler(Looper.getMainLooper())
    private var previewRevision by mutableIntStateOf(0)
    private val delayedPreviewRefresh = Runnable { previewRevision++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferences = remember { UiPreferencesStore(applicationContext) }
            var darkMode by remember { mutableStateOf(preferences.darkMode) }
            AppForRFTheme(darkTheme = darkMode) {
                AppForRfApp(
                    darkMode = darkMode,
                    previewRevision = previewRevision,
                    onDarkModeChanged = { enabled ->
                        darkMode = enabled
                        preferences.darkMode = enabled
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        previewRevision++
        previewRefreshHandler.removeCallbacks(delayedPreviewRefresh)
        previewRefreshHandler.postDelayed(delayedPreviewRefresh, 600L)
    }

    override fun onDestroy() {
        previewRefreshHandler.removeCallbacks(delayedPreviewRefresh)
        super.onDestroy()
    }
}
