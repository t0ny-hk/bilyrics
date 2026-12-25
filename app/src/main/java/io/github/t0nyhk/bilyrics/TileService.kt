package io.github.t0nyhk.bilyrics

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile

/**
 * Quick Settings tile that opens the main BiLyrics screen.
 */
class TileService : android.service.quicksettings.TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        TileState.setAdded(this, true)
        updateTileAppearance()
    }

    override fun onTileRemoved() {
        TileState.setAdded(this, false)
        super.onTileRemoved()
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTileAppearance()
    }

    private fun updateTileAppearance() {
        qsTile?.let { tile ->
            tile.icon = TileIcon.create(this)
            tile.label = getString(R.string.tile_label)
            tile.state = Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launchIntent)
        }
    }
}
