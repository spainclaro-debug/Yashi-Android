package dev.spainclaro.tanoshi.updates

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Helpers for opening the companion Yashi client and installing it when it is
 * missing. Yashi is not bundled with the server (it is a separate APK); the
 * newest alpha asset is downloaded from this repository's GitHub release.
 */
class YashiClientManager(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    /** Returns the installed Yashi application id, preferring the debug build. */
    fun installedPackage(): String? = YASHI_PACKAGES.firstOrNull { pkg ->
        runCatching { packageManager.getPackageInfo(pkg, 0) }.isSuccess
    }

    /** Opens Yashi directly on [serverUrl] when it is installed. */
    fun open(serverUrl: String): Boolean {
        val pkg = installedPackage() ?: return false
        val intent = Intent().apply {
            component = ComponentName(pkg, YASHI_MAIN_ACTIVITY)
            putExtra(EXTRA_SERVER_URL, serverUrl)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        return try {
            appContext.startActivity(intent)
            true
        } catch (t: RuntimeException) {
            Log.w(TAG, "Could not launch Yashi", t)
            false
        }
    }

    /**
     * Downloads the latest Yashi client APK (`yashi-client-alpha-*` or the
     * current `yashi-client-beta-*`) from the repository's GitHub releases into
     * the app cache. No APK is installed here.
     */
    suspend fun downloadLatest(): Result<File> = withContext(Dispatchers.IO) {
        try {
            val assetUrl = findLatestAssetUrl()
            if (assetUrl.isBlank()) {
                return@withContext Result.failure(IOException("No Yashi alpha APK found in the latest releases"))
            }
            val directory = File(appContext.cacheDir, "yashi-client")
            if (!directory.isDirectory && !directory.mkdirs()) {
                return@withContext Result.failure(IOException("Could not create the Yashi download folder"))
            }
            directory.listFiles()?.forEach { it.delete() }
            val target = File(directory, assetUrl.substringAfterLast('/').substringBefore('?'))
            val part = File(target.absolutePath + ".part")
            val connection = openUrl(assetUrl).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = NETWORK_TIMEOUT_MS
                connection.readTimeout = NETWORK_TIMEOUT_MS
                connection.requestMethod = "GET"
                connection.instanceFollowRedirects = true
                connection.useCaches = false
                connection.setRequestProperty("User-Agent", USER_AGENT)
                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IOException("GitHub returned HTTP $code while downloading Yashi")
                }
                connection.inputStream.use { input ->
                    part.outputStream().use { output -> input.copyTo(output) }
                }
                if (part.length() < MIN_APK_BYTES) {
                    part.delete()
                    throw IOException("Downloaded Yashi APK is unexpectedly small")
                }
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    throw IOException("Could not finish the Yashi download")
                }
                Log.i(TAG, "Downloaded Yashi to ${target.absolutePath} (${target.length()} bytes)")
                Result.success(target)
            } finally {
                runCatching { connection.disconnect() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Could not download Yashi", t)
            Result.failure(t)
        }
    }

    private fun findLatestAssetUrl(): String {
        val connection = openUrl(RELEASES_URL).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = NETWORK_TIMEOUT_MS
            connection.readTimeout = NETWORK_TIMEOUT_MS
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = true
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("X-GitHub-Api-Version", GITHUB_API_VERSION)
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.use { it.readBytes().toString(Charsets.UTF_8) }
                .orEmpty()
            if (code !in 200..299) {
                throw IOException("GitHub API returned HTTP $code")
            }
            val releases = JSONArray(body)
            for (i in 0 until releases.length()) {
                val release = releases.optJSONObject(i) ?: continue
                if (release.optBoolean("draft", false)) continue
                val assets = release.optJSONArray("assets") ?: continue
                for (j in 0 until assets.length()) {
                    val asset = assets.optJSONObject(j) ?: continue
                    val name = asset.optString("name")
                    if (name.startsWith("yashi-client-") && name.endsWith(".apk")) {
                        return asset.optString("browser_download_url")
                    }
                }
            }
            return ""
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    private fun openUrl(rawUrl: String): URL = URI.create(rawUrl).toURL()

    companion object {
        const val EXTRA_SERVER_URL = "dev.spainclaro.yashi.extra.SERVER_URL"
        private const val TAG = "YashiClientManager"
        private const val RELEASES_URL =
            "https://api.github.com/repos/spainclaro-debug/Yakushi/releases?per_page=10"
        private const val USER_AGENT = "Yakushi-Server-Android"
        private const val GITHUB_API_VERSION = "2022-11-28"
        private const val NETWORK_TIMEOUT_MS = 20_000
        private const val MIN_APK_BYTES = 1_000_000L
        private const val YASHI_MAIN_ACTIVITY = "dev.spainclaro.yashi.MainActivity"
        private val YASHI_PACKAGES = listOf(
            "dev.spainclaro.yashi.debug",
            "dev.spainclaro.yashi",
        )
    }
}
