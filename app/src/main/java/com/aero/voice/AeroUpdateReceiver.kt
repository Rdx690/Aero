package com.aero.voice

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.app.NotificationCompat
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.os.Build

class AeroUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("aero_updates", Context.MODE_PRIVATE)
        when (intent.action) {
            ACTION_DOWNLOAD -> {
                val url = prefs.getString("apk_url", null) ?: return
                val request = DownloadManager.Request(Uri.parse(url))
                    .setTitle("Aero update")
                    .setDescription("Downloading the latest Aero APK")
                    .setMimeType("application/vnd.android.package-archive")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "Aero-update.apk")
                val id = (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                prefs.edit().putLong("download_id", id).apply()
            }
            DownloadManager.ACTION_DOWNLOAD_COMPLETE -> {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id == -1L || id != prefs.getLong("download_id", -2L)) return
                val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val uri = manager.getUriForDownloadedFile(id) ?: return
                prefs.edit().putString("apk_uri", uri.toString()).apply()
                showInstallNotification(context)
            }
            ACTION_INSTALL -> {
                val uri = prefs.getString("apk_uri", null)?.let(Uri::parse) ?: return
                val install = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(install)
            }
        }
    }

    private fun showInstallNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(AeroUpdateWorker.CHANNEL_ID, "Aero updates", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val install = Intent(context, AeroUpdateReceiver::class.java).apply { action = ACTION_INSTALL }
        val pending = PendingIntent.getBroadcast(
            context, 7102, install,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, AeroUpdateWorker.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Aero update downloaded")
            .setContentText("Tap Install to finish updating Aero.")
            .setAutoCancel(true)
            .addAction(0, "Install", pending)
            .build()
        manager.notify(AeroUpdateWorker.NOTIFICATION_ID + 1, notification)
    }

    companion object {
        const val ACTION_DOWNLOAD = "com.aero.voice.UPDATE_DOWNLOAD"
        const val ACTION_INSTALL = "com.aero.voice.UPDATE_INSTALL"
    }
}
