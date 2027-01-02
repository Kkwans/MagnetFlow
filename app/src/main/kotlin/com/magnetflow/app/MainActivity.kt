package com.magnetflow.app

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.magnetflow.app.navigation.MagnetDetailRoute
import com.magnetflow.app.navigation.MagnetFlowNavHost
import com.magnetflow.core.database.preferences.AppPreferencesRepository
import com.magnetflow.core.designsystem.adaptive.LocalMagnetWindowLayout
import com.magnetflow.core.designsystem.adaptive.rememberMagnetWindowLayout
import com.magnetflow.core.designsystem.glass.MagnetGlassBottomSheet
import com.magnetflow.core.designsystem.theme.MagnetFlowTheme
import com.magnetflow.core.designsystem.theme.MagnetTheme
import com.magnetflow.core.model.AppPreferences
import com.magnetflow.core.model.ClipboardMonitor
import com.magnetflow.core.model.MagnetNavPayloadStore
import com.magnetflow.core.model.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var preferencesRepository: AppPreferencesRepository

    private var clipboardPrompt by mutableStateOf<ClipboardMonitor.DetectedMagnet?>(null)
    private var clipboardAutoDetectEnabled: Boolean = true

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || !clipboardAutoDetectEnabled) return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clipText = runCatching {
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        }.getOrNull()
        val detected = ClipboardMonitor.detectExternalMagnet(clipText)
        if (detected != null) {
            clipboardPrompt = detected
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val prefs by preferencesRepository.state.collectAsStateWithLifecycle()
            LaunchedEffect(prefs.clipboardAutoDetect) {
                clipboardAutoDetectEnabled = prefs.clipboardAutoDetect
            }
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
            val navController = rememberNavController()
            CompositionLocalProvider(LocalMagnetWindowLayout provides windowLayout) {
                MagnetFlowTheme(
                    themeMode = prefs.themeMode,
                    skinId = prefs.skinId,
                    glassStyle = prefs.glassStyle,
                    glassCustomOpacity = prefs.glassCustomOpacity,
                    glassCustomBlur = prefs.glassCustomBlur,
                    ambientGlow = prefs.ambientGlow,
                    coverFallbackStyle = prefs.coverFallbackStyle,
                    coverIconStyle = prefs.coverIconStyle,
                    coverIconBackdrop = prefs.coverIconBackdrop,
                    reducedMotion = prefs.reducedMotion,
                    hazeState = null,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MagnetTheme.colors.bgCanvas,
                        contentColor = MagnetTheme.colors.inkPrimary,
                    ) {
                        val prompt = clipboardPrompt
                        MagnetFlowNavHost(
                            currentThemeMode = prefs.themeMode,
                            navBarStyle = prefs.navBarStyle,
                            predictiveBackEnabled = prefs.predictiveBackEnabled,
                            onSetThemeMode = { mode -> preferencesRepository.setThemeMode(mode) },
                            navController = navController,
                            clipboardPrompt = prompt,
                            onDismissClipboard = {
                                prompt?.let { ClipboardMonitor.dismissHash(it.infoHash) }
                                clipboardPrompt = null
                            },
                            onOpenClipboardMagnet = { detected ->
                                ClipboardMonitor.dismissHash(detected.infoHash)
                                MagnetNavPayloadStore.put(
                                    infoHash = detected.infoHash,
                                    magnetUri = detected.magnetUri,
                                )
                                clipboardPrompt = null
                                navController.navigate(
                                    MagnetDetailRoute(infoHash = detected.infoHash),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
