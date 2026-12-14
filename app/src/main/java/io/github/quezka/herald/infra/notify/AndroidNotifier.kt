package io.github.quezka.herald.infra.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.quezka.herald.R
import io.github.quezka.herald.application.UserNotifier
import io.github.quezka.herald.domain.CallRecord
import io.github.quezka.herald.domain.ResolvedCall

/** intent contract w/ `presentation.MainActivity` <- infra !import presentation */
object Extras {
    const val ACTION_CONFIRM = "io.github.quezka.herald.CONFIRM"
    const val ACTION_SHOW_CALL = "io.github.quezka.herald.SHOW_CALL"
    const val NAME = "name"
    const val NUMBER = "number"
    const val LABEL = "label"
    const val GOAL = "goal"
    const val RECORD_ID = "recordId"
}

class AndroidNotifier(private val context: Context) : UserNotifier {
    private val nm = context.getSystemService(NotificationManager::class.java)

    init {
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_CALL, context.getString(R.string.channel_call), NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(CH_CONFIRM, context.getString(R.string.channel_confirm), NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(CH_DONE, context.getString(R.string.channel_done), NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    fun appIntent(action: String? = null): Intent =
        (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent())
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .also { if (action != null) it.action = action }

    override fun askConfirm(call: ResolvedCall) {
        val intent = appIntent(Extras.ACTION_CONFIRM)
            .putExtra(Extras.NAME, call.target.name)
            .putExtra(Extras.NUMBER, call.target.number)
            .putExtra(Extras.LABEL, call.target.label)
            .putExtra(Extras.GOAL, call.goal)
        val pi = PendingIntent.getActivity(context, REQ_CONFIRM, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CH_CONFIRM)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.confirm_notif_title, call.target.name))
            .setContentText(call.goal)
            .setStyle(NotificationCompat.BigTextStyle().bigText(call.goal))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(pi)
            .addAction(0, context.getString(R.string.confirm_notif_action), pi)
            .setAutoCancel(true)
            .build()
        post(ID_CONFIRM, n)
        // try open app directly ; may be blocked from background -> notification stays
        runCatching { context.startActivity(intent) }
    }

    override fun callFinished(record: CallRecord) {
        nm.cancel(ID_CONFIRM)
        val pi = PendingIntent.getActivity(
            context, REQ_DONE,
            appIntent(Extras.ACTION_SHOW_CALL).putExtra(Extras.RECORD_ID, record.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CH_DONE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.done_notif_title, record.target.name))
            .setContentText(record.summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(record.summary))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        post(ID_DONE + record.id.toInt(), n)
    }

    private fun post(id: Int, n: android.app.Notification) {
        // no POST_NOTIFICATIONS -> silent fail
        runCatching { nm.notify(id, n) }
    }

    companion object {
        const val CH_CALL = "call"
        const val CH_CONFIRM = "confirm"
        const val CH_DONE = "done"
        const val ID_CALL = 1
        const val ID_CONFIRM = 2
        const val ID_DONE = 1000
        private const val REQ_CONFIRM = 10
        private const val REQ_DONE = 11
    }
}
