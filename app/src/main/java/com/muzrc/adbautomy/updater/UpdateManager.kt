package com.muzrc.adbautomy.updater

import android.content.Context
import com.muzrc.adbautomy.data.AppConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object UpdateManager {

    private const val UPDATES_SUBDIR = "updates"

    fun getUpdatesDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, UPDATES_SUBDIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun findSavedApk(context: Context): File? {
        val dir = getUpdatesDir(context)
        val apks = dir.listFiles { file ->
            file.isFile && file.name.endsWith(".apk", ignoreCase = true) && file.length() > 10_000L
        } ?: return null
        return apks.maxByOrNull { it.lastModified() }
    }

    fun cleanupOldFiles(context: Context, keepFileName: String? = null) {
        val dir = getUpdatesDir(context)
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.name != keepFileName) {
                runCatching { file.delete() }
            }
        }
    }

    suspend fun checkForUpdate(currentVersionCode: Int): UpdateCheckState =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val urlWithBust = "${AppConstants.VERSION_JSON_URL}?t=${System.currentTimeMillis()}"
                connection = (URL(urlWithBust).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12_000
                    readTimeout = 12_000
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("User-Agent", "ADBAutoMY-Updater")
                }

                val code = connection.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckState(
                        status = UpdateCheckStatus.ERROR,
                        message = "Fail version.json belum wujud di GitHub (tunggu binaan release pertama selesai).",
                        checkedAtMs = System.currentTimeMillis()
                    )
                }

                if (code !in 200..299) {
                    return@withContext UpdateCheckState(
                        status = UpdateCheckStatus.ERROR,
                        message = "Gagal menyemak kemas kini (HTTP $code).",
                        checkedAtMs = System.currentTimeMillis()
                    )
                }

                val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(body)

                val latestVersion = json.optString("latestVersion", "").trim()
                val remoteCode = json.optInt("versionCode", 0)
                val releaseNotes = json.optString("releaseNotes", "").trim()
                val downloadUrl = json.optString("downloadUrl", "").trim()

                if (latestVersion.isBlank() || remoteCode <= 0 || downloadUrl.isBlank()) {
                    return@withContext UpdateCheckState(
                        status = UpdateCheckStatus.ERROR,
                        message = "Format version.json tidak lengkap.",
                        checkedAtMs = System.currentTimeMillis()
                    )
                }

                val info = UpdateInfo(
                    latestVersion = latestVersion,
                    versionCode = remoteCode,
                    releaseNotes = releaseNotes.ifBlank { "- Penambahbaikan kestabilan dan prestasi ADBAutoMY." },
                    downloadUrl = downloadUrl
                )

                if (remoteCode > currentVersionCode) {
                    UpdateCheckState(
                        status = UpdateCheckStatus.UPDATE_AVAILABLE,
                        info = info,
                        message = "Versi baharu v$latestVersion (Build $remoteCode) tersedia.",
                        checkedAtMs = System.currentTimeMillis()
                    )
                } else {
                    UpdateCheckState(
                        status = UpdateCheckStatus.UP_TO_DATE,
                        info = info,
                        message = "Aplikasi sudah menggunakan versi terkini (v$latestVersion).",
                        checkedAtMs = System.currentTimeMillis()
                    )
                }
            } catch (e: Exception) {
                UpdateCheckState(
                    status = UpdateCheckStatus.ERROR,
                    message = "Tidak dapat menghubungi pelayan GitHub (${e.javaClass.simpleName}).",
                    checkedAtMs = System.currentTimeMillis()
                )
            } finally {
                connection?.disconnect()
            }
        }
}
