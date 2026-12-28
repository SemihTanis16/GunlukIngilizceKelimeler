package com.oxford3000.daily.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RemoteUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String = ""
)

sealed class UpdateCheckState {
    data object Idle : UpdateCheckState()
    data object Checking : UpdateCheckState()
    data class UpToDate(val currentVersionName: String) : UpdateCheckState()
    data class Available(val info: RemoteUpdateInfo) : UpdateCheckState()
    data class Downloading(val info: RemoteUpdateInfo, val progressPercent: Int) : UpdateCheckState()
    data class ReadyToInstall(val info: RemoteUpdateInfo, val filePath: String) : UpdateCheckState()
    data class Error(val message: String) : UpdateCheckState()
}

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED
}

object AppUpdater {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val DOWNLOAD_READ_TIMEOUT_MS = 60_000

    /**
     * Normalizes user-supplied update sources:
     * - "owner/repo" -> GitHub Releases latest API URL
     * - "https://github.com/owner/repo" -> GitHub Releases latest API URL
     * - Full URL to update.json or GitHub API -> preserved as-is
     */
    fun normalizeUpdateUrl(input: String): String {
        val trimmed = input.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""

        // Direct GitHub repo shorthand: owner/repo
        val shortRepoRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
        if (shortRepoRegex.matches(trimmed)) {
            return "https://api.github.com/repos/$trimmed/releases/latest"
        }

        // Standard GitHub repo URL: https://github.com/owner/repo(/releases...)
        val ghUrlRegex = Regex("^https?://(?:www\\.)?github\\.com/([A-Za-z0-9._-]+)/([A-Za-z0-9._-]+)(?:/releases.*)?$")
        ghUrlRegex.matchEntire(trimmed)?.let { match ->
            val owner = match.groupValues[1]
            val repo = match.groupValues[2].removeSuffix(".git")
            return "https://api.github.com/repos/$owner/$repo/releases/latest"
        }

        return trimmed
    }

    /**
     * Converts semantic version strings like "v1.2.3" or "1.2" into a comparable integer code (10203 / 10200).
     */
    fun parseVersionToCode(versionName: String): Int {
        val cleaned = versionName.trim().removePrefix("v").removePrefix("V")
        val parts = cleaned.split(Regex("[^0-9]+")).filter { it.isNotEmpty() }
        val major = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return major * 10_000 + minor.coerceIn(0, 99) * 100 + patch.coerceIn(0, 99)
    }

    fun isNewerVersion(
        remote: RemoteUpdateInfo,
        currentVersionCode: Int,
        currentVersionName: String
    ): Boolean {
        val remoteSemver = parseVersionToCode(remote.versionName)
        val currentSemver = parseVersionToCode(currentVersionName)
        return when {
            remote.versionCode > currentVersionCode && remoteSemver == 0 -> true
            remote.versionCode > currentVersionCode && remoteSemver >= currentSemver -> true
            remoteSemver > currentSemver -> true
            else -> false
        }
    }

    /**
     * Parses either:
     * 1) Custom update.json: { versionCode, versionName, apkUrl, releaseNotes }
     * 2) GitHub Releases latest API JSON: { tag_name, body, assets: [{ browser_download_url }] }
     */
    fun parseUpdateJson(rawJson: String): RemoteUpdateInfo {
        val obj = JSONObject(rawJson)

        if (obj.has("apkUrl") || obj.has("versionCode")) {
            val versionName = obj.optString("versionName", "").trim()
            val versionCode = obj.optInt("versionCode", parseVersionToCode(versionName))
            val apkUrl = obj.optString("apkUrl", "").trim()
            val notes = obj.optString("releaseNotes", "").trim()
            require(apkUrl.isNotEmpty()) { "update.json içinde 'apkUrl' alanı boş." }
            require(versionCode > 0 || versionName.isNotEmpty()) { "update.json sürüm bilgisi eksik." }
            return RemoteUpdateInfo(
                versionCode = versionCode,
                versionName = versionName.ifEmpty { versionCode.toString() },
                apkUrl = apkUrl,
                releaseNotes = notes
            )
        }

        if (obj.has("tag_name")) {
            val tagName = obj.optString("tag_name", "").trim()
            val cleanName = tagName.removePrefix("v").removePrefix("V")
            val body = obj.optString("body", "").trim()
            val assets = obj.optJSONArray("assets")
            var apkUrl = ""
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val dlUrl = asset.optString("browser_download_url", "").trim()
                    if (dlUrl.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = dlUrl
                        break
                    }
                }
            }
            require(apkUrl.isNotEmpty()) { "Bu sürümde indirilebilir .apk dosyası bulunamadı." }
            return RemoteUpdateInfo(
                versionCode = parseVersionToCode(cleanName),
                versionName = cleanName.ifEmpty { tagName },
                apkUrl = apkUrl,
                releaseNotes = body
            )
        }

        throw IllegalArgumentException("Geçersiz güncelleme dosyası biçimi.")
    }

    suspend fun checkForUpdate(
        urlInput: String,
        currentVersionCode: Int,
        currentVersionName: String
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        val normalized = normalizeUpdateUrl(urlInput)
        if (normalized.isEmpty()) {
            return@withContext UpdateCheckState.Error(
                "Lütfen güncelleme adresi (update.json bağlantısı veya GitHub kullanıcı/depo adı) girin."
            )
        }
        if (!normalized.startsWith("https://") && !normalized.startsWith("http://")) {
            return@withContext UpdateCheckState.Error("Geçerli bir http/https adresi veya kullanıcı/depo adı girin.")
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Oxford3000Gunluk-Android/$currentVersionName")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val msg = when (code) {
                    404 -> "Güncelleme bilgisi bulunamadı (404). Adresi kontrol edin."
                    403 -> "Sunucu isteği reddetti (403). Daha sonra tekrar deneyin."
                    else -> "Sunucu hatası (HTTP $code)."
                }
                return@withContext UpdateCheckState.Error(msg)
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val info = parseUpdateJson(body)
            if (isNewerVersion(info, currentVersionCode, currentVersionName)) {
                UpdateCheckState.Available(info)
            } else {
                UpdateCheckState.UpToDate(currentVersionName)
            }
        } catch (e: Exception) {
            val message = when (e) {
                is java.net.UnknownHostException -> "İnternet bağlantısı yok veya sunucu bulunamadı."
                is java.net.SocketTimeoutException -> "Bağlantı zaman aşımına uğradı. Tekrar deneyin."
                is org.json.JSONException -> "Sunucudan gelen yanıt JSON biçiminde değil."
                is IllegalArgumentException -> e.message ?: "Geçersiz güncelleme verisi."
                else -> "Güncelleme kontrol edilemedi: ${e.localizedMessage ?: "Bilinmeyen hata"}"
            }
            UpdateCheckState.Error(message)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: RemoteUpdateInfo,
        onProgress: (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "oxford3000-update.apk")
        val tempFile = File(updatesDir, "oxford3000-update.apk.part")

        var conn: HttpURLConnection? = null
        try {
            var currentUrl = info.apkUrl
            var redirects = 0
            while (redirects < 5) {
                conn?.disconnect()
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", "Oxford3000Gunluk-Android")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: break
                    currentUrl = loc
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException("APK indirilemedi (HTTP $code).")
                }
                break
            }

            val totalBytes = conn!!.contentLengthLong
            var downloaded = 0L
            var lastReported = -1
            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReported) {
                                lastReported = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }

            // Validate APK ZIP/PK header magic bytes (0x50, 0x4B)
            if (tempFile.length() < 4) {
                tempFile.delete()
                throw IllegalStateException("İndirilen dosya geçerli bir APK değil (çok küçük).")
            }
            val magic = ByteArray(2)
            tempFile.inputStream().use { it.read(magic) }
            if (magic[0] != 0x50.toByte() || magic[1] != 0x4B.toByte()) {
                tempFile.delete()
                throw IllegalStateException("İndirilen dosya geçerli bir APK paketi değil.")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(100)
            targetFile
        } finally {
            conn?.disconnect()
        }
    }

    fun launchApkInstall(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) return InstallLaunchResult.FAILED
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                return InstallLaunchResult.NEEDS_PERMISSION
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED
        }.getOrElse {
            InstallLaunchResult.FAILED
        }
    }
}
