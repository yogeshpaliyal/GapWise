package com.yogeshpaliyal.gapwise.tile

import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.yogeshpaliyal.gapwise.L10n
import com.yogeshpaliyal.gapwise.MainActivity
import com.yogeshpaliyal.gapwise.R
import com.yogeshpaliyal.gapwise.app
import com.yogeshpaliyal.gapwise.domain.RhythmCalculator
import com.yogeshpaliyal.gapwise.domain.TimeText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** A Quick Settings tile that logs one chosen item (set from its details screen). */
class LogTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val id = app.prefs.quickTileEventId
        if (id <= 0) {
            openApp(null)
            return
        }
        scope.launch {
            val item = app.repository.get(id)
            if (item == null || item.event.isMilestone) {
                openApp(item?.event?.id)
                return@launch
            }
            // Tapped again within a minute: open the item rather than log twice.
            if (item.recentActionAgo() != null) {
                openApp(id)
                return@launch
            }
            app.repository.logNow(id, source = "qs_tile")
            Toast.makeText(applicationContext, L10n.s(R.string.toast_logged, item.event.name), Toast.LENGTH_SHORT).show()
            refresh()
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        scope.launch {
            val item = app.prefs.quickTileEventId.takeIf { it > 0 }?.let { app.repository.get(it) }
            tile.icon = Icon.createWithResource(this@LogTileService, R.drawable.ic_stat_gapwise)
            if (item == null) {
                tile.label = L10n.s(R.string.tile_label_empty)
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = L10n.s(R.string.tile_subtitle_empty)
            } else {
                tile.label = "${item.event.emoji} ${item.event.name}"
                tile.state = Tile.STATE_ACTIVE
                val last = RhythmCalculator.compute(item).lastAt
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = TimeText.elapsedInline(last)
                }
            }
            tile.updateTile()
        }
    }

    private fun openApp(eventId: Long?) {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .apply { eventId?.let { putExtra(MainActivity.EXTRA_EVENT_ID, it) } }
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        /** Makes [eventId] the tile's item, and on Android 13+ offers to add the tile. */
        fun use(context: Context, eventId: Long, onAsked: (Boolean) -> Unit) {
            context.app.prefs.quickTileEventId = eventId
            com.yogeshpaliyal.gapwise.analytics.Analytics.event("feature_used", "feature" to "qs_tile")
            requestListeningState(context, ComponentName(context, LogTileService::class.java))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val sbm = context.getSystemService(StatusBarManager::class.java)
                sbm.requestAddTileService(
                    ComponentName(context, LogTileService::class.java),
                    L10n.s(R.string.tile_name),
                    Icon.createWithResource(context, R.drawable.ic_stat_gapwise),
                    context.mainExecutor,
                ) { onAsked(true) }
            } else {
                onAsked(false)
            }
        }
    }
}
