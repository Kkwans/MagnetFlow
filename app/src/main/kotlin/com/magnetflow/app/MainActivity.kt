package com.magnetflow.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.magnetflow.app.navigation.MagnetFlowNavHost
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.adaptive.rememberMagnetWindowLayout
import com.magnetflow.core.designsystem.theme.MagnetFlowTheme
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.model.AppPreferences
import com.magnetflow.core.model.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var preferencesRepository: AppPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val prefs by preferencesRepository.preferences.collectAsStateWithLifecycle(
                initialValue = AppPreferences(),
            )
            val systemDark = isSystemInDarkTheme()
            val isDark = when (prefs.themeMode) {
                ThemeMode.FOLLOW_SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            val windowLayout = rememberMagnetWindowLayout()
            CompositionLocalProvider(LocalMagnetWindowLayout provides windowLayout) {
                MagnetFlowTheme(
                    themeMode = prefs.themeMode,
                    skinId = prefs.skinId,
                    glassStyle = prefs.glassStyle,
                    ambientGlow = prefs.ambientGlow,
                    reducedMotion = prefs.reducedMotion,
                    hazeState = null,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MagnetTheme.colors.bgCanvas,
                        contentColor = MagnetTheme.colors.inkPrimary,
                    ) {
                        MagnetFlowNavHost(
                            currentThemeMode = prefs.themeMode,
                            onSetThemeMode = { mode -> preferencesRepository.setThemeMode(mode) },
                        )
                    }
                }
            }
        }
    }
}
