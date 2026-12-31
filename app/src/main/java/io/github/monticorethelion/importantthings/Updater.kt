package io.github.monticorethelion.importantthings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.withResumed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Self-updater: installs new versions from this repo's GitHub Releases. */
object Updater {
    private const val REPO = "Monticorethelion/ImportantThings"

    data class Release(val version: String, val apkUrl: String, val notes: String)

    /** The latest release, if it is newer than [current]. Throws if it couldn't check. */
    suspend fun newerRelease(current: String): Release? = withContext(Dispatchers.IO) {
        val conn = URL("https://api.github.com/repos/$REPO/releases/latest")
            .openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        try {
            if (conn.responseCode != 200) throw IOException("GitHub answered ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val version = json.getString("tag_name").removePrefix("v")
            val assets = json.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") }
                ?: return@withContext null
            if (!isNewer(version, current)) return@withContext null
            Release(version, apk.getString("browser_download_url"), json.optString("body"))
        } finally {
            conn.disconnect()
        }
    }

    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** The complete APK from [url]. If this phone already has it, it isn't downloaded again. */
    suspend fun download(context: Context, url: String, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Named after its URL, which contains the version, so a newer version never gets an older file.
            val file = File(dir, "${url.hashCode()}.apk")
            if (file.exists()) return@withContext file
            dir.listFiles()?.forEach { it.delete() }
            val part = File(dir, "update.part")
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = true
            // Without these a lost connection would leave the download hanging forever.
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            try {
                if (conn.responseCode != 200) throw IOException("GitHub answered ${conn.responseCode}")
                val total = conn.contentLengthLong
                conn.inputStream.use { input ->
                    part.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var lastPct = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            done += n
                            if (total > 0) {
                                val pct = (done * 100 / total).toInt()
                                if (pct != lastPct) {
                                    lastPct = pct
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                        }
                        if (total > 0 && done < total) throw IOException("The download stopped early")
                    }
                }
            } finally {
                conn.disconnect()
            }
            if (!part.renameTo(file)) throw IOException("Couldn't save the update")
            file
        }

    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Opens the "Install unknown apps" switch for this app. */
    fun openInstallPermission(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    /** Hands the APK to Android's installer, which asks the user to confirm. */
    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/**
 * One update being downloaded and installed. It belongs to the main screen, so
 * opening Settings doesn't stop the download.
 */
class UpdateInstall(
    private val context: Context,
    private val scope: CoroutineScope,
    private val lifecycle: Lifecycle,
) {
    /** What to tell the user, or null if there's nothing to say yet. */
    var status by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** What is being downloaded. The card stays on it, also if a check finds a newer version meanwhile. */
    var release by mutableStateOf<Updater.Release?>(null)
        private set

    /** How far the download is, 0 to 1, or null while that's unknown. */
    var progress by mutableStateOf<Float?>(null)
        private set

    private var askedPermission = false

    /** The last finished download and its address, so another tap on Update doesn't fetch it again. */
    private var downloaded: Pair<String, File>? = null

    /** Goes on where [start] stopped to ask for permission, if it was given. */
    fun resume(release: Updater.Release) {
        if (askedPermission && Updater.canInstall(context)) start(release)
    }

    /** The card that asked for permission is gone, so a later one starts with a tap on Update again. */
    fun forgetRequest() {
        if (!askedPermission) return
        askedPermission = false
        status = null
    }

    fun start(release: Updater.Release) {
        if (busy) return
        askedPermission = !Updater.canInstall(context)
        if (askedPermission) {
            status = "Allow installs from this app, then come back here."
            Updater.openInstallPermission(context)
            return
        }
        busy = true
        this.release = release
        progress = null
        status = "Downloading…"
        scope.launch {
            try {
                var apk = downloaded?.takeIf { (url, file) -> url == release.apkUrl && file.exists() }?.second
                if (apk == null) {
                    downloaded = null // the new download overwrites that file
                    apk = Updater.download(context, release.apkUrl) {
                        progress = it / 100f
                        status = "Downloading $it%"
                    }
                    downloaded = release.apkUrl to apk
                }
                // Android blocks the installer while another app is in front, so wait until you're back.
                lifecycle.withResumed { Updater.install(context, apk) }
                status = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Couldn't download the update. Check your connection and tap Update to try again."
            } finally {
                busy = false
                this@UpdateInstall.release = null
            }
        }
    }
}
