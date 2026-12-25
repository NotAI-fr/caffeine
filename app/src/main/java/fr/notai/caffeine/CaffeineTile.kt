package fr.notai.caffeine

import android.app.ForegroundServiceStartNotAllowedException
import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** The quick settings tile. Android only connects to it while the panel is open. */
class CaffeineTile : TileService() {

    private val handler = Handler(Looper.getMainLooper())
    private val render = Runnable { render() }

    override fun onTileAdded() {
        Settings(this).tileAdded = true
    }

    override fun onTileRemoved() {
        Settings(this).tileAdded = false
        // Without the tile there would be no switch left to turn it off.
        KeepAwakeService.stop(this)
    }

    override fun onStartListening() {
        Settings(this).tileAdded = true
        KeepAwakeService.onChange = ::render
        render()
    }

    override fun onStopListening() {
        KeepAwakeService.onChange = null
        handler.removeCallbacks(render)
    }

    override fun onClick() {
        if (KeepAwakeService.session != null) {
            KeepAwakeService.stop(this)
            return
        }
        try {
            KeepAwakeService.start(this, Settings(this).tapMinutes)
        } catch (_: ForegroundServiceStartNotAllowedException) {
            // The phone refused a start from the background. The popup can always start it.
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, PopupActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        }
    }

    private fun render() {
        handler.removeCallbacks(render)
        val tile = qsTile ?: return
        val session = KeepAwakeService.session
        val leftMs = session?.leftMs
        // The time goes in the label, not the subtitle: some Xiaomi panels hide subtitles.
        when {
            session == null -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = getString(R.string.app_name)
                tile.subtitle = getString(R.string.tile_off)
            }
            leftMs == null -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = getString(R.string.tile_on)
                tile.subtitle = getString(R.string.no_limit)
            }
            else -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = timeLeftText(leftMs)
                tile.subtitle = getString(R.string.tile_on)
                handler.postDelayed(render, msUntilNextMinute(leftMs))
            }
        }
        tile.updateTile()
    }
}
