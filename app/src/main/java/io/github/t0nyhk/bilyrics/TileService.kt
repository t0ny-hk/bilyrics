package io.github.t0nyhk.bilyrics

import android.app.PendingIntent
import android.content.Intent
import android.os.Build

/**
 * Quick Settings tile that opens the main BiLyrics screen.
 *
 * The user adds this tile manually from the Quick Settings editor or through
 * the system add-tile prompt shown by the app.
 */
class TileService : android.service.quicksettings.TileService() {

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
