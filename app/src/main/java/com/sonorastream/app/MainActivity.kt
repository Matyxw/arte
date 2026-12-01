package com.sonorastream.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.sonorastream.app.presentation.navigation.SonoraRootScreen
import com.sonorastream.app.presentation.theme.SonoraTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Activity única (Single-Activity Architecture) con Jetpack Compose y Dagger Hilt.
 * Habilita modo Edge-to-Edge oscuro y solicita POST_NOTIFICATIONS en Android 13+
 * para garantizar la visualización de los controles multimedia del Foreground Service.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* La reproducción continúa aunque el usuario decida no mostrar la notificación */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        requestNotificationPermissionIfNeeded()

        setContent {
            SonoraTheme {
                SonoraRootScreen()
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
