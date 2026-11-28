package com.aero.voice

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AeroUpdateWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/Rdx690/Aero/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Aero-Android-Updater")
                .build()
            val client = OkHttpClient.Builder()
                .callTimeout(20, TimeUnit.SECONDS)
                .build()
            val json = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.retry()
                JSONObject(response.body?.string() ?: return Result.retry())
            }
            val tag = json.optString("tag_name")
            val latestCode = Regex("""v1\\.0\\.(\\d+)""").find(tag)
                ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return Result.success()
            val currentCode = if (Build.VERSION.SDK_INT >= 28) {
                applicationContext.packageManager.getPackageInfo(
                    applicationContext.packageName, 0
                ).longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                applicationContext.packageManager.getPackageInfo(
                    applicationContext.packageName, 0
                ).versionCode
            }
            if (latestCode <= currentCode) return Result.success()

            val assets = json.optJSONArray("assets") ?: return Result.success()
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            if (apkUrl.isNullOrBlank()) return Result.success()

            val prefs = applicationContext.getSharedPreferences("aero_updates", Context.MODE_PRIVATE)
            if (prefs.getString("available_tag", null) == tag) return Result.success()
            prefs.edit().putString("available_tag", tag).putString("apk_url", apkUrl).apply()
            showUpdateNotification(tag)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun showUpdateNotification(tag: String) {
        val context = applicationContext
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Aero updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val action = Intent(context, AeroUpdateReceiver::class.java).apply {
            this.action = AeroUpdateReceiver.ACTION_DOWNLOAD
        }
        val pending = PendingIntent.getBroadcast(
            context, 7101, action,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Aero update available")
            .setContentText("Version $tag is ready. Tap Update to download it.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, "Update", pending)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "aero_updates"
        const val NOTIFICATION_ID = 7101
    }
}
