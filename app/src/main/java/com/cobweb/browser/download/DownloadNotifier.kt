package com.cobweb.browser.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.cobweb.browser.R
import com.cobweb.browser.data.model.DownloadItem
import java.io.File

/**
 * Progress + completion notifications for DownloadManager downloads, with
 * Open / Share / Manage actions via FileProvider.
 */
object DownloadNotifier {
    private const val CHANNEL_ID = "cobweb_downloads"
    private const val BASE_ID = 7100

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Downloads",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Download progress and completed files" }
        manager.createNotificationChannel(channel)
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun notificationId(item: DownloadItem): Int = BASE_ID + (item.id % 100_000L).toInt()

    fun notifyProgress(context: Context, item: DownloadItem) {
        if (!canPost(context)) return
        ensureChannel(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cobweb)
            .setContentTitle(item.fileName)
            .setContentText("Downloading…")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        if (item.sizeBytes > 0) {
            val pct = ((item.bytesDownloaded * 100) / item.sizeBytes).toInt().coerceIn(0, 100)
            builder.setProgress(100, pct, false)
            builder.setContentText("Downloading… $pct%")
        } else {
            builder.setProgress(0, 0, true)
        }
        val manage = Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        builder.setContentIntent(
            PendingIntent.getActivity(context, notificationId(item), manage, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        )
        builder.addAction(
            0, "Manage",
            PendingIntent.getActivity(context, notificationId(item) + 1, manage, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        )
        runCatching { NotificationManagerCompat.from(context).notify(notificationId(item), builder.build()) }
    }

    fun notifyComplete(context: Context, item: DownloadItem) {
        if (!canPost(context)) return
        ensureChannel(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cobweb)
            .setContentTitle(item.fileName)
            .setContentText("Download complete")
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
        val fileUri = resolveFileUri(context, item)
        if (fileUri != null) {
            val view = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(fileUri, item.mimeType ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val openPi = PendingIntent.getActivity(context, notificationId(item), view, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            builder.setContentIntent(openPi)
            builder.addAction(0, "Open", openPi)
            val share = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType ?: "*/*"
                putExtra(Intent.EXTRA_STREAM, fileUri)
                clipData = android.content.ClipData.newUri(context.contentResolver, item.fileName, fileUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(share, "Share ${item.fileName}").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            val sharePi = PendingIntent.getActivity(context, notificationId(item) + 1, chooser, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            builder.addAction(0, "Share", sharePi)
        }
        runCatching { NotificationManagerCompat.from(context).notify(notificationId(item), builder.build()) }
    }

    fun notifyFailed(context: Context, item: DownloadItem) {
        if (!canPost(context)) return
        ensureChannel(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cobweb)
            .setContentTitle(item.fileName)
            .setContentText("Download failed")
            .setAutoCancel(true)
        runCatching { NotificationManagerCompat.from(context).notify(notificationId(item), builder.build()) }
    }

    fun cancel(context: Context, item: DownloadItem) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId(item)) }
    }

    private fun resolveFileUri(context: Context, item: DownloadItem): Uri? {
        val local = item.localUri?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return null
        if (local.scheme == "content") return local
        val path = local.path ?: return null
        return runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
        }.getOrNull()
    }
}
