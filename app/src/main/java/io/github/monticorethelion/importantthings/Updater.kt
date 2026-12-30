package io.github.monticorethelion.importantthings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Self-updater: installs new versions from this repo's GitHub Releases. */
object Updater {
    private const val REPO = "Monticorethelion/ImportantThings"

    data class Release(val version: String, val apkUrl: String)

    /** Lets [read] use the answer from [url]. Without the timeouts a lost connection would leave it hanging forever. */
    private inline fun <T> request(url: String, connectMs: Int, readMs: Int, accept: String? = null, read: (HttpURLConnection) -> T): T {
        val conn = URL(url).openConnection() as HttpURLConnection
        if (accept != null) conn.setRequestProperty("Accept", accept)
        conn.connectTimeout = connectMs
        conn.readTimeout = readMs
        try {
            if (conn.responseCode != 200) throw IOException("GitHub answered ${conn.responseCode}")
            return read(conn)
        } finally {
            conn.disconnect()
        }
    }

    /** The latest release, if it is newer than [current]. Throws if it couldn't check. */
    suspend fun newerRelease(current: String): Release? = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/repos/$REPO/releases/latest"
        request(url, 10_000, 10_000, accept = "application/vnd.github+json") { conn ->
            val json = JSONObject(conn.inputStream.bufferedReader().readText())
            val version = json.getString("tag_name").removePrefix("v")
            val assets = json.getJSONArray("assets")
            (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") }
                ?.takeIf { isNewer(version, current) }
                ?.let { Release(version, it.getString("browser_download_url")) }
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
            request(url, 15_000, 30_000) { conn ->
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
                            if (total <= 0) continue
                            val pct = (done * 100 / total).toInt()
                            if (pct != lastPct) {
                                lastPct = pct
                                withContext(Dispatchers.Main) { onProgress(pct) }
                            }
                        }
                        if (total > 0 && done < total) throw IOException("The download stopped early")
                    }
                }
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
