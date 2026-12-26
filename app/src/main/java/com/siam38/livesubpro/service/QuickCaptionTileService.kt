package com.siam38.livesubpro.service

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.siam38.livesubpro.LiveSubApp
import com.siam38.livesubpro.MainActivity

/**
 * Android Quick Settings tile allowing one-tap start/stop of LiveSub Pro captions
 * directly from the notification shade while watching videos in another app.
 */
@RequiresApi(Build.VERSION_CODES.N)
class QuickCaptionTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = application as? LiveSubApp ?: return
        val running = app.container.runtimeStore.state.value.running
        if (running) {
            val stopIntent = Intent(this, CaptionForegroundService::class.java).apply {
                action = CaptionForegroundService.ACTION_STOP
            }
            startService(stopIntent)
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                subtitle = "Stopped"
                updateTile()
            }
        } else {
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_AUTO_START_CAPTIONS, true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(
                    this,
                    401,
                    launchIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(launchIntent)
            }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = application as? LiveSubApp
        val runtime = app?.container?.runtimeStore?.state?.value
        val running = runtime?.running == true
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                runtime?.paused == true -> "Paused"
                running -> "Live"
                else -> "Ready"
            }
        }
        tile.updateTile()
    }

    companion object {
        fun requestRefresh(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    requestListeningState(
                        context.applicationContext,
                        ComponentName(context.applicationContext, QuickCaptionTileService::class.java)
                    )
                }
            }
        }
    }
}
