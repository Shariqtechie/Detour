package fe.linksheet.module.update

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
import fe.linksheet.R
import fe.linksheet.activity.main.MainActivity

private const val NOTIFICATION_ID = 7101

object UpdateNotifications {
    fun ensureChannel(context: Context) {
        runCatching {
            val manager = NotificationManagerCompat.from(context)
            val channel = NotificationChannel(
                UPDATE_NOTIFICATION_CHANNEL,
                context.getString(R.string.update_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.update_notification_channel_description)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun notifyAvailable(context: Context, candidate: UpdateCandidate): Boolean {
        val textRes = if (candidate.channel == UpdateChannel.BETA) {
            R.string.update_notification_available_text_beta
        } else {
            R.string.update_notification_available_text
        }

        return notify(
            context = context,
            id = NOTIFICATION_ID,
            title = context.getString(R.string.update_notification_available_title),
            text = context.getString(textRes, candidate.versionName),
            ongoing = false,
        )
    }

    fun notifyReady(context: Context, candidate: UpdateCandidate): Boolean {
        return notify(
            context = context,
            id = NOTIFICATION_ID,
            title = context.getString(R.string.update_notification_ready_title),
            text = context.getString(R.string.update_notification_ready_text, candidate.versionName),
            ongoing = false,
        )
    }

    fun notifyProgress(context: Context, candidate: UpdateCandidate, progress: Float): Boolean {
        if (!canNotify(context)) return false

        val notification = NotificationCompat.Builder(context, UPDATE_NOTIFICATION_CHANNEL)
            .setSmallIcon(R.drawable.ic_download_monochrome)
            .setContentTitle(context.getString(R.string.update_notification_downloading_title))
            .setContentText(context.getString(R.string.update_notification_downloading_text, candidate.versionName))
            .setProgress(100, (progress.coerceIn(0f, 1f) * 100).toInt(), progress <= 0f)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openSheetIntent(context, NOTIFICATION_ID))
            .addAction(
                0,
                context.getString(R.string.update_cancel_download),
                cancelDownloadIntent(context),
            )
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    fun notifyInstalling(context: Context, candidate: UpdateCandidate): Boolean {
        if (!canNotify(context)) return false

        val notification = NotificationCompat.Builder(context, UPDATE_NOTIFICATION_CHANNEL)
            .setSmallIcon(R.drawable.ic_download_monochrome)
            .setContentTitle(context.getString(R.string.update_notification_installing_title))
            .setContentText(context.getString(R.string.update_notification_installing_text, candidate.versionName))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.update_notification_installing_text, candidate.versionName)),
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openSheetIntent(context, NOTIFICATION_ID))
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    fun notifyError(context: Context, candidate: UpdateCandidate): Boolean {
        return notify(
            context = context,
            id = NOTIFICATION_ID,
            title = context.getString(R.string.update_notification_error_title),
            text = context.getString(R.string.update_notification_error_text, candidate.versionName),
            ongoing = false,
        )
    }

    fun cancelProgress(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    private fun notify(
        context: Context,
        id: Int,
        title: String,
        text: String,
        ongoing: Boolean,
    ): Boolean {
        if (!canNotify(context)) return false

        val notification = NotificationCompat.Builder(context, UPDATE_NOTIFICATION_CHANNEL)
            .setSmallIcon(R.drawable.ic_download_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setOngoing(ongoing)
            .setContentIntent(openSheetIntent(context, id))
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        }.getOrDefault(false)
    }

    private fun openSheetIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(OPEN_UPDATE_SHEET_EXTRA, true)
        }

        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun cancelDownloadIntent(context: Context): PendingIntent {
        val intent = Intent(context, UpdateCancelReceiver::class.java)
            .setAction(UPDATE_CANCEL_ACTION)

        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
