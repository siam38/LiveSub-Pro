package com.charles.livecaptionn.update

import android.Manifest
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
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.charles.livecaptionn.ui.l10n.UiStrings
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.IOException

class UpdateNotifier(
    private val context: Context,
    private val uiStringsProvider: () -> UiStrings = { UiStrings.EMPTY }
) {

    private val prefs get() = context.updateDataStore

    suspend fun notifyIfNew(info: UpdateInfo) {
        val lastShown = prefs.data
            .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
            .first()[LAST_TAG_KEY]
        if (lastShown == info.tagName) return

        ensureChannel()
        if (!canPostNotifications()) return

        val s = uiStringsProvider()
        val candidateUrl = info.apkDownloadUrl ?: info.releasePageUrl
        val openUrl = candidateUrl.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: info.releasePageUrl.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: return

        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(openUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openPending = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            browserIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val readyLine = s.format("%s is ready to install", info.releaseName)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(s["LiveSub Pro update available"])
            .setContentText(readyLine)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    buildString {
                        append(readyLine)
                        if (info.notes.isNotBlank()) {
                            append("\n\n")
                            append(info.notes.take(400))
                        }
                    }
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(
                android.R.drawable.stat_sys_download,
                s["Download"],
                openPending
            )
            .build()

        NotificationManagerCompat.from(context).notify(NOTIF_ID, notification)
        prefs.edit { it[LAST_TAG_KEY] = info.tagName }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "App updates",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifies you when a new version of LiveSub Pro is available on GitHub"
        }
        nm.createNotificationChannel(channel)
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        private const val CHANNEL_ID = "app_updates"
        private const val NOTIF_ID = 5001
        private const val REQUEST_OPEN = 10_001
        private val LAST_TAG_KEY = stringPreferencesKey("last_notified_tag")

        private val Context.updateDataStore by preferencesDataStore(name = "update_notifier")
    }
}
