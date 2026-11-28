package com.aero.voice

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import java.security.MessageDigest

class AeroUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("aero_updates", Context.MODE_PRIVATE)
        when (intent.action) {
            ACTION_DOWNLOAD -> {
                val url = prefs.getString("apk_url", null) ?: return
                val request = DownloadManager.Request(Uri.parse(url))
                    .setTitle("Aero update")
                    .setDescription("Downloading and verifying the latest Aero APK")
                    .setMimeType("application/vnd.android.package-archive")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(context, android.os.Environment.DIRECTORY_DOWNLOADS, "Aero-update.apk")
                val id = (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                prefs.edit().putLong("download_id", id).apply()
            }
            DownloadManager.ACTION_DOWNLOAD_COMPLETE -> {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id == -1L || id != prefs.getLong("download_id", -2L)) return
                val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val query = DownloadManager.Query().setFilterById(id)
                val cursor = manager.query(query) ?: return
                val successful = cursor.use {
                    it.moveToFirst() && it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
                }
                if (!successful) {
                    showMessage(context, "Aero download failed", "Please try downloading the update again.")
                    return
                }
                val uri = manager.getUriForDownloadedFile(id) ?: return
                val expected = prefs.getString("apk_sha256", null) ?: return
                val actual = runCatching {
                    val digest = MessageDigest.getInstance("SHA-256")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            digest.update(buffer, 0, count)
                        }
                    } ?: error("Could not read downloaded APK")
                    digest.digest().joinToString("") { "%02x".format(it) }
                }.getOrNull()
                if (actual == null || !actual.equals(expected, ignoreCase = true)) {
                    manager.remove(id)
                    prefs.edit().remove("apk_uri").remove("download_id").apply()
                    showMessage(context, "Aero update verification failed", "The APK did not match the release checksum. Download it again.")
                    return
                }
                prefs.edit().putString("apk_uri", uri.toString()).apply()
                showInstallNotification(context)
            }
            ACTION_INSTALL -> {
                val uri = prefs.getString("apk_uri", null)?.let(Uri::parse) ?: return
                if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                    val settings = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(settings)
                    showMessage(context, "Allow Aero to install updates", "Enable Allow from this source, return to Aero, then tap Install again.")
                    return
                }
                val install = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(install)
            }
        }
    }

    private fun showInstallNotification(context: Context) {
        val install = Intent(context, AeroUpdateReceiver::class.java).apply { action = ACTION_INSTALL }
        val pending = PendingIntent.getBroadcast(
            context, 7102, install,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, AeroUpdateWorker.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Aero update downloaded")
            .setContentText("APK verified. Tap Install to update Aero.")
            .setAutoCancel(true)
            .addAction(0, "Install", pending)
            .build()
        notify(context, AeroUpdateWorker.NOTIFICATION_ID + 1, notification)
    }

    private fun showMessage(context: Context, title: String, message: String) {
        val notification = NotificationCompat.Builder(context, AeroUpdateWorker.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()
        notify(context, AeroUpdateWorker.NOTIFICATION_ID + 2, notification)
    }

    private fun notify(context: Context, id: Int, notification: android.app.Notification) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(AeroUpdateWorker.CHANNEL_ID, "Aero updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        runCatching { manager.notify(id, notification) }
    }

    companion object {
        const val ACTION_DOWNLOAD = "com.aero.voice.UPDATE_DOWNLOAD"
        const val ACTION_INSTALL = "com.aero.voice.UPDATE_INSTALL"
    }
}
