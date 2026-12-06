package dev.spainclaro.tanoshi.ui

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import dev.spainclaro.tanoshi.extensions.ExtensionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Bridge exposed to the embedded Tanoshi web UI as `window.TanoshiApp`.
 *
 * The web UI is served from the loopback server and cannot reach Android APIs
 * on its own. The backup/restore page uses this bridge to save a backup file in
 * the phone's Downloads folder and to install missing sources through the app's
 * extension catalog (then hot-reloads the server so the new plugins load).
 */
class WebAppBridge(
    context: Context,
    private val webViewProvider: () -> WebView?,
) {
    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Writes the backup JSON to the shared Downloads folder (MediaStore on
     * Android 10+, the app's external Downloads folder on older releases) and
     * returns `OK|<location>` or `ERROR|<message>`.
     */
    @JavascriptInterface
    fun saveBackup(fileName: String, json: String): String {
        val safeName = sanitizeFileName(fileName)
        return try {
            val location = writeToDownloads(safeName, json)
            Log.i(TAG, "Saved backup to $location")
            "OK|$location"
        } catch (t: Throwable) {
            Log.w(TAG, "Could not save the backup", t)
            "ERROR|${t.message ?: "unknown error"}"
        }
    }

    // -----------------------------------------------------------------------
    // Sources (extensions) management, consumed by the web UI Sources tab
    // -----------------------------------------------------------------------

    @Volatile
    private var cachedState: String = ""
    @Volatile
    private var stateSeq: Int = 0
    @Volatile
    private var lastMessage: String = ""

    /**
     * Rebuilds the extension state JSON (installed sources, catalog, repositories)
     * and caches it for [extensionsState]. Called by the web UI on load and after
     * every action.
     */
    @JavascriptInterface
    fun requestExtensions() {
        scope.launch {
            val manager = ExtensionManager(appContext)
            refreshExtensionsState(manager)
        }
    }

    /** Last state JSON built by [requestExtensions]. */
    @JavascriptInterface
    fun extensionsState(): String = cachedState

    /**
     * Installs the extensions named in [sourcesJson] (`[{"name":"..."}]`).
     * Matching uses the catalog's name/displayName. The server is hot-reloaded
     * afterwards so the new sources are immediately usable.
     */
    @JavascriptInterface
    fun installExtensions(sourcesJson: String) {
        scope.launch {
            val manager = ExtensionManager(appContext)
            val requested = runCatching { JSONArray(sourcesJson) }.getOrDefault(JSONArray())
            val requestedNames = (0 until requested.length()).mapNotNull { index ->
                requested.optJSONObject(index)
                    ?.optString("name")
                    ?.takeIf { it.isNotBlank() }
            }.distinct()
            if (requestedNames.isEmpty()) {
                return@launch
            }

            val catalogs = runCatching { manager.fetchCatalogs() }.getOrNull()
            val entries = catalogs?.entries ?: emptyList()
            val installed = ArrayList<String>()
            val failed = ArrayList<String>()
            for (name in requestedNames) {
                val wanted = normalizeSourceName(name)
                val entry = entries.firstOrNull {
                    normalizeSourceName(it.name) == wanted ||
                        normalizeSourceName(it.displayName) == wanted
                }
                if (entry == null) {
                    failed.add(name)
                    continue
                }
                manager.install(entry) { _, _ -> }.fold(
                    onSuccess = { installed.add(entry.displayName) },
                    onFailure = {
                        Log.w(TAG, "Could not install ${entry.displayName}", it)
                        failed.add(entry.displayName)
                    },
                )
            }

            lastMessage = when {
                installed.isNotEmpty() && failed.isEmpty() ->
                    "Installed ${installed.joinToString(", ")}"
                installed.isNotEmpty() ->
                    "Installed ${installed.joinToString(", ")}; failed: ${failed.joinToString(", ")}"
                else -> "Could not install ${failed.joinToString(", ")}"
            }
            if (installed.isNotEmpty()) {
                runCatching { manager.reloadRunningServer().getOrThrow() }
                    .onFailure { Log.w(TAG, "Could not hot-reload extensions", it) }
            }
            refreshExtensionsState(manager)
        }
    }

    @JavascriptInterface
    fun removeExtension(name: String) {
        runExtensionAction("Removed $name") { it.remove(name) }
    }

    @JavascriptInterface
    fun setExtensionEnabled(name: String, enabled: Boolean) {
        runExtensionAction(if (enabled) "Enabled $name" else "Disabled $name") {
            it.setExtensionEnabled(name, enabled)
        }
    }

    @JavascriptInterface
    fun addRepository(url: String) {
        runExtensionAction("Added repository") {
            it.addRepositoryAsync(url).map { }
        }
    }

    @JavascriptInterface
    fun removeRepository(url: String) {
        runExtensionAction("Removed repository") { it.removeRepository(url) }
    }

    private fun runExtensionAction(
        successMessage: String,
        action: suspend (ExtensionManager) -> Result<Unit>,
    ) {
        scope.launch {
            val manager = ExtensionManager(appContext)
            val result = try {
                action(manager)
            } catch (t: Throwable) {
                Result.failure(t)
            }
            result.fold(
                onSuccess = {
                    lastMessage = successMessage
                    runCatching { manager.reloadRunningServer() }
                        .onFailure { Log.w(TAG, "Could not hot-reload extensions", it) }
                },
                onFailure = {
                    Log.w(TAG, "Extension action failed", it)
                    lastMessage = "Error: ${it.message ?: it.javaClass.simpleName}"
                },
            )
            refreshExtensionsState(manager)
        }
    }

    private suspend fun refreshExtensionsState(manager: ExtensionManager) {
        val catalogs = runCatching { manager.fetchCatalogs() }.getOrNull()
        val entries = catalogs?.entries ?: emptyList()
        val installed = runCatching { manager.listInstalledAsync(entries) }
            .getOrDefault(emptyList())

        val state = JSONObject()
        synchronized(this) {
            stateSeq += 1
            state.put("seq", stateSeq)
        }
        state.put("message", lastMessage)

        val installedJson = JSONArray()
        for (extension in installed) {
            installedJson.put(JSONObject().apply {
                put("name", extension.name)
                put("displayName", extension.displayName)
                put("bundled", extension.bundled)
                put("userInstalled", extension.userInstalled)
                put("disabled", extension.disabled)
                put("updateAvailable", extension.updateAvailable)
                put("sizeBytes", extension.file.length())
            })
        }
        state.put("installed", installedJson)

        val catalogJson = JSONArray()
        for (entry in entries) {
            catalogJson.put(JSONObject().apply {
                put("name", entry.name)
                put("displayName", entry.displayName)
                put("description", entry.description ?: "")
                put("ported", entry.ported)
                put("sizeBytes", entry.sizeBytes)
                put("repoLabel", entry.repoLabel)
            })
        }
        state.put("catalog", catalogJson)

        val repositoriesJson = JSONArray()
        for (repository in manager.repositories()) {
            repositoriesJson.put(JSONObject().apply {
                put("url", repository.catalogUrl)
                put("label", repository.label)
                put("isDefault", repository.isDefault)
            })
        }
        state.put("repositories", repositoriesJson)

        val failuresJson = JSONArray()
        catalogs?.failures?.forEach {
            failuresJson.put("${it.repository.label}: ${it.message}")
        }
        state.put("failures", failuresJson)

        cachedState = state.toString()
    }

    private fun writeToDownloads(name: String, json: String): String =
        writeBytesToDownloads(name, MIME_TYPE, json.toByteArray(Charsets.UTF_8))

    private fun writeBytesToDownloads(name: String, mimeType: String, bytes: ByteArray): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val uri = resolver.insert(collection, values)
                ?: error("could not create the download entry")
            try {
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(bytes)
                } ?: error("could not open the download file")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
            return "${Environment.DIRECTORY_DOWNLOADS}/$name"
        }

        // Android 7-9: no scoped MediaStore.Downloads yet and writing the shared
        // Downloads folder would need the storage permission; the app's external
        // downloads folder is visible from a file manager without it.
        val directory = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: appContext.filesDir
        if (!directory.isDirectory && !directory.mkdirs()) {
            error("could not create the download folder")
        }
        val file = File(directory, name)
        file.writeBytes(bytes)
        return file.absolutePath
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_', '.')
        return if (cleaned.isBlank()) "tanoshi-backup.json" else cleaned
    }

    private fun normalizeSourceName(name: String): String =
        name.lowercase(Locale.US).filter { it.isLetterOrDigit() }

    private companion object {
        const val TAG = "WebAppBridge"
        const val MIME_TYPE = "application/json"
    }
}
