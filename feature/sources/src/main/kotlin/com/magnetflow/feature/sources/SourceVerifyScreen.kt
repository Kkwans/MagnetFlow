package com.magnetflow.feature.sources

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.magnetflow.core.designsystem.theme.MagnetTheme
import kotlinx.coroutines.delay

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SourceVerifyScreen(
    sourceId: String,
    onBack: () -> Unit,
    onVerified: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SourceVerifyViewModel = hiltViewModel(),
) {
    val colors = MagnetTheme.colors
    val context = LocalContext.current
    val source by viewModel.source.collectAsStateWithLifecycle()
    val verifying by viewModel.verifying.collectAsStateWithLifecycle()

    var loadProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var autoTriggered by remember { mutableStateOf(false) }

    LaunchedEffect(sourceId) {
        viewModel.load(sourceId)
    }

    val targetUrl = source?.activeMirror.orEmpty()

    fun checkAndSync(url: String, manual: Boolean = false) {
        if (autoTriggered && !manual) return
        val wv = webViewRef ?: return
        val cookieStr = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
        val hasCfCookie = cookieStr?.contains("cf_clearance=") == true || cookieStr?.contains("__cf_bm=") == true
        val ua = wv.settings.userAgentString
        if (manual) {
            viewModel.completeVerification(sourceId, url, cookieStr, ua) { ok, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                if (ok) onVerified()
            }
            return
        }
        wv.evaluateJavascript(
            "(function(){var t=(document.body?document.body.innerText:'').trim();var title=(document.title||'');var blocked=/just a moment|checking your browser|cf-challenge|verify you are human/i.test(title+' '+t.slice(0,400));return (!blocked && t.length>80)?'OK':'WAIT';})()",
        ) { result ->
            val domReady = result?.contains("OK") == true
            if (domReady && (hasCfCookie || !url.contains("challenge"))) {
                autoTriggered = true
                viewModel.completeVerification(sourceId, url, cookieStr, ua) { ok, msg ->
                    if (ok) {
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        onVerified()
                    } else {
                        autoTriggered = false
                    }
                }
            }
        }
    }

    // Dual-channel 600ms poll for automatic Cloudflare clearance detection
    LaunchedEffect(targetUrl) {
        if (targetUrl.isBlank()) return@LaunchedEffect
        while (!autoTriggered) {
            delay(600L)
            if (loadProgress >= 60) {
                checkAndSync(webViewRef?.url ?: targetUrl, manual = false)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgCanvas),
    ) {
        // Immediate themed top bar (0ms black screen)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.bgRecessed)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "返回", tint = colors.inkPrimary, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source?.name ?: "安全验证",
                    color = colors.inkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (verifying) "正在同步凭证…" else "通过后将自动返回",
                    color = colors.inkMuted,
                    fontSize = 11.sp,
                )
            }
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(colors.actionBg)
                    .clickable(enabled = !verifying && targetUrl.isNotBlank()) {
                        checkAndSync(webViewRef?.url ?: targetUrl, manual = true)
                    }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (verifying) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = colors.actionFg)
                } else {
                    Text("完成", color = colors.actionFg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = colors.inkPrimary,
                trackColor = colors.bgRecessed,
            )
        } else {
            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(colors.hairline))
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(colors.bgSurface)) {
            if (targetUrl.isNotBlank()) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(colors.bgSurface.toArgb())
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (!url.isNullOrBlank()) checkAndSync(url, manual = false)
                                }
                            }
                            loadUrl(targetUrl)
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // Themed loading skeleton overlay while initial page paints (prevents black/white flash)
            if (loadProgress < 25) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.bgCanvas)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(modifier = Modifier.fillMaxWidth(0.55f).height(18.dp).clip(RoundedCornerShape(8.dp)).background(colors.bgRecessed))
                    Box(modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(18.dp)).background(colors.bgRecessed))
                    Box(modifier = Modifier.fillMaxWidth(0.8f).height(14.dp).clip(RoundedCornerShape(8.dp)).background(colors.bgRecessed))
                }
            }
        }
    }
}
