package com.sonorastream.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.data.worker.WeeklyRecapWorker
import com.sonorastream.app.domain.model.AudioPreferences
import com.sonorastream.app.domain.model.ThemePolarity
import com.sonorastream.app.presentation.navigation.Screen
import com.sonorastream.app.presentation.navigation.SonoraRootScreen
import com.sonorastream.app.presentation.theme.Cut33Theme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Activity única (Single-Activity Architecture) con Jetpack Compose y Dagger Hilt.
 * Configura Edge-to-Edge estricto para Android 16 (targetSdk 36), desactiva el contraste
 * forzado en barra de 3 botones, sincroniza la polaridad desde DataStore y calcula WindowSizeClass + bisagra plegable.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var audioPreferencesRepository: AudioPreferencesRepository

    private var pendingOpenWeeklyRecap by mutableStateOf(false)
    private var pendingOpenTabRoute by mutableStateOf<String?>(null)
    private var pendingOpenFullPlayer by mutableStateOf(false)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* La reproducción continúa aunque el usuario decida no mostrar la notificación */ }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        handleLaunchIntent(intent)
        requestNotificationPermissionIfNeeded()

        setContent {
            val prefs by audioPreferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = AudioPreferences()
            )
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (prefs.themePolarity) {
                ThemePolarity.ROOM -> true
                ThemePolarity.PAPER -> false
                ThemePolarity.SYSTEM -> systemDark
            }

            val windowSizeClass = calculateWindowSizeClass(this)
            val layoutInfoFlow = remember(this) {
                WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this)
            }
            val windowLayoutInfo by layoutInfoFlow.collectAsStateWithLifecycle(initialValue = null)
            val density = LocalDensity.current
            val hingeWidthDp = remember(windowLayoutInfo, density) {
                val verticalFold = windowLayoutInfo?.displayFeatures
                    ?.filterIsInstance<FoldingFeature>()
                    ?.firstOrNull {
                        it.orientation == FoldingFeature.Orientation.VERTICAL && it.isSeparating
                    }
                if (verticalFold != null) {
                    with(density) { verticalFold.bounds.width().toDp() }.coerceAtLeast(24.dp)
                } else {
                    0.dp
                }
            }

            LaunchedEffect(isDarkTheme) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDarkTheme
                controller.isAppearanceLightNavigationBars = !isDarkTheme
            }

            Cut33Theme(darkTheme = isDarkTheme) {
                SonoraRootScreen(
                    isDarkTheme = isDarkTheme,
                    windowSizeClass = windowSizeClass,
                    hingeWidthDp = hingeWidthDp,
                    openWeeklyRecapFromNotification = pendingOpenWeeklyRecap,
                    onWeeklyRecapHandled = { pendingOpenWeeklyRecap = false },
                    requestedTabRoute = pendingOpenTabRoute,
                    onRequestedTabHandled = { pendingOpenTabRoute = null },
                    openFullPlayerRequest = pendingOpenFullPlayer,
                    onFullPlayerRequestHandled = { pendingOpenFullPlayer = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            pendingOpenTabRoute = Screen.Catalog.route
        }
        if (intent.getBooleanExtra(WeeklyRecapWorker.EXTRA_OPEN_WEEKLY_RECAP, false)) {
            pendingOpenWeeklyRecap = true
            intent.removeExtra(WeeklyRecapWorker.EXTRA_OPEN_WEEKLY_RECAP)
        }
        intent.getStringExtra(EXTRA_OPEN_TAB)?.takeIf { it.isNotBlank() }?.let { tab ->
            pendingOpenTabRoute = tab
            intent.removeExtra(EXTRA_OPEN_TAB)
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_FULL_PLAYER, false)) {
            pendingOpenFullPlayer = true
            intent.removeExtra(EXTRA_OPEN_FULL_PLAYER)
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

    companion object {
        const val EXTRA_OPEN_TAB = "cut33_open_tab"
        const val EXTRA_OPEN_FULL_PLAYER = "cut33_open_full_player"
    }
}
