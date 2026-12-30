package com.magnetflow.core.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.magnetflow.core.network.ProxyConfigProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface InAppUpdateState {
    data object Idle : InAppUpdateState
    data object Checking : InAppUpdateState
    data class UpToDate(val currentVersion: String) : InAppUpdateState
    data class UpdateAvailable(
        val candidates: List<ReleaseUpdateInfo>,
        val selected: ReleaseUpdateInfo,
    ) : InAppUpdateState

    data class Downloading(
        val info: ReleaseUpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
    ) : InAppUpdateState

    data class ReadyToInstall(
        val info: ReleaseUpdateInfo,
        val apkFile: File,
    ) : InAppUpdateState

    data class Error(
        val message: String,
        val fallbackUrl: String? = null,
    ) : InAppUpdateState
}

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object NeedsUnknownSourcesPermission : InstallLaunchResult
    data class VerificationFailed(val reason: String) : InstallLaunchResult
}

@Singleton
class InAppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gitHubUpdater: GitHubUpdater,
    private val proxyConfigProvider: ProxyConfigProvider,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<InAppUpdateState>(InAppUpdateState.Idle)
    val state: StateFlow<InAppUpdateState> = _state.asStateFlow()

    private var downloadJob: Job? = null
    private var activePartFile: File? = null

    private val updatesDir: File by lazy {
        File(context.cacheDir, "updates").apply { mkdirs() }
    }

    fun checkUpdates(currentVersion: String) {
        if (_state.value is InAppUpdateState.Downloading) return
        _state.value = InAppUpdateState.Checking
        scope.launch {
            gitHubUpdater.checkReleases(currentVersion)
                .onSuccess { result ->
                    val list = result.candidates
                    if (list.isEmpty()) {
                        _state.value = InAppUpdateState.UpToDate(currentVersion)
                    } else {
                        val selected = list.first()
                        val cachedApk = targetApkFile(selected)
                        if (cachedApk.exists() && selected.apkSizeBytes > 0L && cachedApk.length() == selected.apkSizeBytes) {
                            _state.value = InAppUpdateState.ReadyToInstall(selected, cachedApk)
                        } else {
                            _state.value = InAppUpdateState.UpdateAvailable(list, selected)
                        }
                    }
                }
                .onFailure { err ->
                    _state.value = InAppUpdateState.Error(
                        message = err.message ?: "检查更新失败，请检查网络或代理设置",
                    )
                }
        }
    }

    fun selectCandidate(info: ReleaseUpdateInfo) {
        val current = _state.value
        if (current is InAppUpdateState.UpdateAvailable) {
            _state.value = current.copy(selected = info)
        }
    }

    fun downloadUpdate(info: ReleaseUpdateInfo) {
        val url = info.apkDownloadUrl
        if (url.isNullOrBlank()) {
            _state.value = InAppUpdateState.Error(
                message = "该版本未附带可用 APK 文件",
                fallbackUrl = info.htmlUrl.ifBlank { null },
            )
            return
        }

        val targetFile = targetApkFile(info)
        if (targetFile.exists() && info.apkSizeBytes > 0L && targetFile.length() == info.apkSizeBytes) {
            _state.value = InAppUpdateState.ReadyToInstall(info, targetFile)
            return
        }

        downloadJob?.cancel()
        val partFile = File(updatesDir, "${targetFile.name}.part")
        activePartFile = partFile
        _state.value = InAppUpdateState.Downloading(
            info = info,
            downloadedBytes = 0L,
            totalBytes = info.apkSizeBytes.coerceAtLeast(0L),
            speedBytesPerSec = 0L,
        )

        downloadJob = scope.launch {
            val candidateUrls = buildDownloadCandidateUrls(url)
            var lastError: Throwable? = null
            var lastHttpCode: Int? = null
            val client = buildDownloadClient()
            val userAgent = "MagnetFlow/${currentAppVersionName()}"

            try {
                for (candidateUrl in candidateUrls) {
                    repeat(2) { attempt ->
                        try {
                            val request = Request.Builder()
                                .url(candidateUrl)
                                .header("User-Agent", userAgent)
                                .header("Accept", "application/octet-stream, */*")
                                .build()

                            client.newCall(request).execute().use { response ->
                                if (!response.isSuccessful) {
                                    lastHttpCode = response.code
                                    return@use
                                }

                                val body = response.body ?: throw IllegalStateException("空响应体")
                                val contentLength = body.contentLength().takeIf { it > 0L }
                                    ?: info.apkSizeBytes.coerceAtLeast(0L)
                                if (partFile.exists()) partFile.delete()

                                body.byteStream().use { input ->
                                    FileOutputStream(partFile).use { output ->
                                        val buffer = ByteArray(16 * 1024)
                                        var downloaded = 0L
                                        var lastReportTime = System.currentTimeMillis()
                                        var lastReportBytes = 0L

                                        while (true) {
                                            val read = input.read(buffer)
                                            if (read == -1) break
                                            output.write(buffer, 0, read)
                                            downloaded += read

                                            val now = System.currentTimeMillis()
                                            val elapsed = now - lastReportTime
                                            if (elapsed >= 150L) {
                                                val speed = ((downloaded - lastReportBytes) * 1000L / elapsed.coerceAtLeast(1L))
                                                    .coerceAtLeast(0L)
                                                _state.value = InAppUpdateState.Downloading(
                                                    info = info,
                                                    downloadedBytes = downloaded,
                                                    totalBytes = contentLength,
                                                    speedBytesPerSec = speed,
                                                )
                                                lastReportTime = now
                                                lastReportBytes = downloaded
                                            }
                                        }
                                        output.flush()
                                    }
                                }

                                if (partFile.length() < 1024L * 100L) {
                                    partFile.delete()
                                    throw IllegalStateException("下载内容过小，可能被镜像拦截")
                                }

                                if (targetFile.exists()) targetFile.delete()
                                if (!partFile.renameTo(targetFile)) {
                                    partFile.copyTo(targetFile, overwrite = true)
                                    partFile.delete()
                                }
                                activePartFile = null
                                _state.value = InAppUpdateState.ReadyToInstall(info, targetFile)
                                return@launch
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            lastError = t
                            partFile.delete()
                            if (attempt == 0) kotlinx.coroutines.delay(500L)
                        }
                    }
                }

                val errMsg = when {
                    lastHttpCode != null -> "下载失败（HTTP $lastHttpCode），已尝试直连与镜像回退"
                    lastError != null -> "${lastError?.message ?: "下载中断"}（已尝试直连与镜像）"
                    else -> "下载中断，请重试"
                }
                _state.value = InAppUpdateState.Error(
                    message = errMsg,
                    fallbackUrl = info.htmlUrl.ifBlank { url },
                )
            } catch (ce: CancellationException) {
                partFile.delete()
                throw ce
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        activePartFile?.delete()
        activePartFile = null
        _state.value = InAppUpdateState.Idle
    }

    fun installApk(activityContext: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return InstallLaunchResult.VerificationFailed("安装包文件缺失或损坏")
        }

        val pm = context.packageManager
        val archiveInfo = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
        } ?: return InstallLaunchResult.VerificationFailed("无法解析 APK 安装包")

        if (archiveInfo.packageName != context.packageName) {
            return InstallLaunchResult.VerificationFailed("包名不匹配：${archiveInfo.packageName}")
        }

        val currentVersionCode = currentAppVersionCode(pm)
        val archiveVersionCode = if (Build.VERSION.SDK_INT >= 28) archiveInfo.longVersionCode else @Suppress("DEPRECATION") archiveInfo.versionCode.toLong()
        if (archiveVersionCode < currentVersionCode) {
            return InstallLaunchResult.VerificationFailed("拒绝降级安装（目标 $archiveVersionCode < 当前 $currentVersionCode）")
        }

        if (Build.VERSION.SDK_INT >= 26 && !pm.canRequestPackageInstalls()) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { activityContext.startActivity(settingsIntent) }
            return InstallLaunchResult.NeedsUnknownSourcesPermission
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            activityContext.startActivity(installIntent)
            InstallLaunchResult.Launched
        }.getOrElse {
            InstallLaunchResult.VerificationFailed(it.message ?: "无法调起系统安装器")
        }
    }

    private fun currentAppVersionCode(pm: PackageManager): Long {
        val pkg = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        return if (Build.VERSION.SDK_INT >= 28) pkg.longVersionCode else @Suppress("DEPRECATION") pkg.versionCode.toLong()
    }

    private fun targetApkFile(info: ReleaseUpdateInfo): File {
        val safeName = info.apkFileName.ifBlank { "MagnetFlow-${info.versionTag}.apk" }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(updatesDir, safeName)
    }

    private fun buildDownloadCandidateUrls(originalUrl: String): List<String> {
        val proxyEnabled = proxyConfigProvider.current().enabled
        if (proxyEnabled || !originalUrl.startsWith("https://github.com/")) {
            return listOf(originalUrl)
        }
        return listOf(
            originalUrl,
            "https://ghfast.top/$originalUrl",
            "https://gh-proxy.com/$originalUrl",
        )
    }

    private fun currentAppVersionName(): String = runCatching {
        val pm = context.packageManager
        val pkg = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        pkg.versionName.orEmpty().ifBlank { "1.0.0" }
    }.getOrDefault("1.0.0")

    private fun buildDownloadClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)

        val proxyCfg = proxyConfigProvider.current()
        if (proxyCfg.enabled && proxyCfg.host.isNotBlank()) {
            val type = if (proxyCfg.type.equals("SOCKS5", ignoreCase = true)) {
                Proxy.Type.SOCKS
            } else {
                Proxy.Type.HTTP
            }
            builder.proxy(Proxy(type, InetSocketAddress(proxyCfg.host, proxyCfg.port)))
        }
        return builder.build()
    }
}
