package app.huecast.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import app.huecast.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** update.json on main, written by release.py with each APK. */
@Serializable
data class AppUpdate(val versionCode: Int, val versionName: String, val size: Long, val sha256: String, val changes: List<String> = emptyList())

enum class UpdateStep { Offer, Loading, Ready, Stopped, NotAllowed, NotInstalled }

/** What touching "Check for updates" led to; a version it finds goes to [Updates.state]. */
enum class UpdateCheck(val label: String) { None(""), Checking("Checking"), UpToDate("Up to date"), Failed("Could not check") }

data class UpdateState(val update: AppUpdate, val step: UpdateStep = UpdateStep.Offer, val loaded: Long = 0)

private const val MAIN = "https://raw.githubusercontent.com/ffmc/huecast-weather/main"
private const val PAGE = "https://github.com/ffmc/huecast-weather/blob/main/Huecast.apk"
private const val CHECK_EVERY = 24 * 3600L

/** Finds a newer version on main, downloads it and hands it to Android's installer, which only accepts an APK with this app's signing key. */
class Updates(private val context: Context, private val http: OkHttpClient, private val settings: SettingsStore, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<UpdateState?>(null)
    val state: StateFlow<UpdateState?> = _state
    private val _checked = MutableStateFlow(UpdateCheck.None)
    val checked: StateFlow<UpdateCheck> = _checked
    private val folder = File(context.cacheDir, "update")
    private var download: Job? = null
    private var installing = false

    private fun file(update: AppUpdate) = File(folder, "${update.versionCode}.apk")

    /** Looks for a new version at most once a day. Without a connection, the next time the app opens tries again. */
    fun check(now: Long = System.currentTimeMillis() / 1000) = scope.launch {
        if (_state.value != null) return@launch
        val (known, checkedAt) = settings.update()
        val update = if (now - checkedAt in 0 until CHECK_EVERY) known else runCatching { latest(now) }.getOrDefault(known)
        if (update != null && update.versionCode > BuildConfig.VERSION_CODE) _state.compareAndSet(null, UpdateState(update))
        else withContext(Dispatchers.IO) { folder.deleteRecursively() }
    }

    fun checkNow() {
        if (_checked.value == UpdateCheck.Checking) return
        _checked.value = UpdateCheck.Checking
        scope.launch {
            val update = runCatching { latest() }.getOrNull()
            val newer = update != null && update.versionCode > BuildConfig.VERSION_CODE
            if (newer) _state.compareAndSet(null, UpdateState(update!!))
            _checked.value = if (update == null) UpdateCheck.Failed else if (newer) UpdateCheck.None else UpdateCheck.UpToDate
        }
    }

    private suspend fun latest(now: Long = System.currentTimeMillis() / 1000): AppUpdate =
        AppJson.decodeFromString(AppUpdate.serializer(), http.getString("$MAIN/update.json".toHttpUrl())).also { settings.setUpdate(it, now) }

    fun download() {
        val offered = _state.value?.update ?: return
        if (download?.isActive == true) return
        _state.value = UpdateState(offered, UpdateStep.Loading)
        download = scope.launch {
            try {
                // The version offered may be a day old, and main only has the newest APK.
                val update = latest()
                _state.value = UpdateState(update, UpdateStep.Loading)
                withContext(Dispatchers.IO) { if (file(update).let { !it.exists() || it.sha256() != update.sha256 }) fetch(update) }
                _state.value = UpdateState(update, UpdateStep.Ready, update.size)
            } catch (e: IOException) {
                _state.value = UpdateState(offered, UpdateStep.Stopped)
            } catch (e: IllegalArgumentException) {
                _state.value = UpdateState(offered, UpdateStep.Stopped)
            }
        }
    }

    private suspend fun fetch(update: AppUpdate) {
        folder.deleteRecursively()
        folder.mkdirs()
        val part = File(folder, "part")
        http.newCall(Request.Builder().url("$MAIN/Huecast.apk").build()).execute().use { response ->
            if (!response.isSuccessful) throw HttpException("HTTP ${response.code} for the update")
            val body = response.body ?: throw IOException("Empty update")
            part.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                val input = body.byteStream()
                var loaded = 0L
                while (true) {
                    val n = input.read(buffer)
                    coroutineContext.ensureActive()
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    loaded += n
                    _state.value = UpdateState(update, UpdateStep.Loading, loaded)
                }
            }
        }
        if (part.sha256() != update.sha256 || !part.renameTo(file(update))) throw IOException("The update is not complete")
    }

    fun cancel() {
        download?.cancel()
        _state.value = _state.value?.let { if (it.step == UpdateStep.Loading) UpdateState(it.update) else it }
    }

    /** Opens Android's installer. The first time, it asks to allow installs from Huecast. */
    fun install(from: Context) {
        val update = _state.value?.update ?: return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.update", file(update))
        installing = true
        from.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    /** A finished install restarts the app, so coming back to this one means it did not happen. */
    fun onReturn() {
        if (_checked.value != UpdateCheck.Checking) _checked.value = UpdateCheck.None
        val state = _state.value ?: return
        val allowed = context.packageManager.canRequestPackageInstalls()
        if (installing) _state.value = state.copy(step = if (allowed) UpdateStep.NotInstalled else UpdateStep.NotAllowed)
        else if (state.step == UpdateStep.NotAllowed && allowed) _state.value = state.copy(step = UpdateStep.Ready)
        installing = false
    }

    fun openPermission(from: Context) = from.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))

    fun openPage(from: Context) = from.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PAGE)))
}

private fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}
