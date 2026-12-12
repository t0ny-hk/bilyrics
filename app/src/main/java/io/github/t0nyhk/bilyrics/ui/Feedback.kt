package io.github.t0nyhk.bilyrics.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import io.github.t0nyhk.bilyrics.R

internal const val FEEDBACK_EMAIL = "bilyrics.app@gmail.com"

/** The system "Share" menu: mail, Telegram and others. The address is filled in for mail apps. */
internal fun sendFeedback(context: Context) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_EMAIL, arrayOf(FEEDBACK_EMAIL))
        putExtra(
            Intent.EXTRA_SUBJECT,
            context.getString(R.string.feedback_subject, context.getString(R.string.app_name)),
        )
        putExtra(Intent.EXTRA_TEXT, context.getString(R.string.feedback_body, FEEDBACK_EMAIL))
    }
    try {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.feedback_chooser)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.feedback_no_app), Toast.LENGTH_SHORT).show()
    }
}
