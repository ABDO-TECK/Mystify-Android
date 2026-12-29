package com.mystify.android.playback

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.mystify.android.MainActivity
import com.mystify.android.R
import com.mystify.android.core.MystifyNative
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Android Quick Settings Tile (API 24+, active on minSdk 26+) to toggle Mystify playback
 * or launch the app when no track is loaded.
 */
class MystifyQuickTileService : TileService() {
    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        tileScope.launch {
            val snap = MystifyNative.playerSnapshot()
            if (snap.hasTrack) {
                MystifyPlaybackService.startIfNeeded(applicationContext)
                MystifyNative.playerCommand("toggle")
                refreshTile()
            } else {
                val launchIntent = Intent(this@MystifyQuickTileService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        val pi = android.app.PendingIntent.getActivity(
                            this@MystifyQuickTileService,
                            20,
                            launchIntent,
                            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
                        )
                        startActivityAndCollapse(pi)
                    } else {
                        launchTileActivityLegacy(launchIntent)
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun launchTileActivityLegacy(intent: Intent) {
        startActivityAndCollapse(intent)
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        tileScope.launch {
            val snap = MystifyNative.playerSnapshot()
            tile.state = when {
                snap.playing -> Tile.STATE_ACTIVE
                snap.hasTrack -> Tile.STATE_INACTIVE
                else -> Tile.STATE_INACTIVE
            }
            tile.label = snap.nowPlaying?.title?.ifBlank { getString(R.string.app_name) }?.take(24)
                ?: getString(R.string.app_name)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = when {
                    snap.playing -> getString(R.string.action_pause)
                    snap.hasTrack -> getString(R.string.action_play)
                    else -> getString(R.string.notification_ready)
                }
            }
            tile.icon = Icon.createWithResource(this@MystifyQuickTileService, R.drawable.mystify_icon)
            tile.updateTile()
        }
    }
}
