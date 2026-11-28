package com.aero.voice

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AeroUpdateWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/Rdx690/Aero/releases?per_page=30")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Aero-Android-Updater")
                .build()
            val client = OkHttpClient.Builder().callTimeout(25, TimeUnit.SECONDS).build()
            val releases = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (response.code >= 500 || response.code == 429) return Result.retry()
                    return Result.success()
                }
                JSONArray(response.body?.string() ?: return Result.retry())
            }

            val packageInfo = applicationContext.packageManager.getPackageInfo(applicationContext.packageName, 0)
            val installedVersion = packageInfo.versionName ?: "0"
            val installedNumber = Regex("^1\\.0\\.(\\d+)$").matchEntire(installedVersion)
                ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

            var chosenRelease: JSONObject? = null
            var chosenNumber = installedNumber
            for (i in 0 until releases.length()) {
                val release = releases.optJSONObject(i) ?: continue
                if (release.optBoolean("draft") || release.optBoolean("prerelease")) continue
                val number = Regex("^v1\\.0\\.(\\d+)$").matchEntire(release.optString("tag_name"))
                    ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: continue
                if (number > chosenNumber) {
                    val assets = release.optJSONArray("assets") ?: continue
                    var hasVerifiedApk = false
                    for (a in 0 until assets.length()) {
                        val asset = assets.optJSONObject(a) ?: continue
                        val name = asset.optString("name")
                        val digest = asset.optString("digest")
                        if (name.endsWith(".apk", ignoreCase = true) && digest.startsWith("sha256:")) {
                            hasVerifiedApk = true
                            break
                        }
                    }
                    if (hasVerifiedApk) {
                        chosenRelease = release
                        chosenNumber = number
                    }
                }
            }
            val release = chosenRelease ?: return Result.success()
            val tag = release.optString("tag_name")
            val assets = release.optJSONArray("assets") ?: return Result.success()
            var apkUrl: String? = null
            var sha256: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    val digest = asset.optString("digest")
                    if (digest.startsWith("sha256:")) {
                        apkUrl = asset.optString("browser_download_url")
                        sha256 = digest.removePrefix("sha256:").lowercase()
                        break
                    }
                }
            }
            if (apkUrl.isNullOrBlank() || sha256.isNullOrBlank()) return Result.success()

            val prefs = applicationContext.getSharedPreferences("aero_updates", Context.MODE_PRIVATE)
            if (prefs.getString("available_tag", null) == tag) return Result.success()
            prefs.edit().putString("available_tag", tag)
                .putString("apk_url", apkUrl)
                .putString("apk_sha256", sha256).apply()
            showUpdateNotification(tag)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun showUpdateNotification(tag: String) {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Aero updates", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val action = Intent(context, AeroUpdateReceiver::class.java).apply {
            this.action = AeroUpdateReceiver.ACTION_DOWNLOAD
        }
        val pending = PendingIntent.getBroadcast(context, 7101, action,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Aero update available")
            .setContentText("Version $tag is ready to download.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, "Download update", pending)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notification permission may change between checking and posting.
        }
    }

    companion object {
        const val CHANNEL_ID = "aero_updates"
        const val NOTIFICATION_ID = 7101
    }
}
