package io.github.quezka.herald.infra.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import io.github.quezka.herald.R
import io.github.quezka.herald.application.CallLauncher
import io.github.quezka.herald.application.HeraldServicesOwner
import io.github.quezka.herald.domain.CallTarget
import io.github.quezka.herald.domain.ResolvedCall
import io.github.quezka.herald.infra.notify.AndroidNotifier
import io.github.quezka.herald.infra.notify.Extras
import kotlinx.coroutines.launch

/**
 * hosts one ai call ; fgs type `phoneCall|microphone`
 * ! microphone fgs = start only while app visible (android 14+) <- confirm tap in app ok
 */
class CallService : LifecycleService() {
    private var running = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val coordinator = (application as HeraldServicesOwner).services.coordinator
        when (intent?.action) {
            ACTION_HANG_UP -> { coordinator.hangUp(); return START_NOT_STICKY }
            ACTION_TAKE_OVER -> { coordinator.takeOver(); return START_NOT_STICKY }
        }
        if (running || intent == null) return START_NOT_STICKY
        val call = ResolvedCall(
            CallTarget(intent.getStringExtra(Extras.NAME).orEmpty(), intent.getStringExtra(Extras.NUMBER).orEmpty(), intent.getStringExtra(Extras.LABEL).orEmpty()),
            intent.getStringExtra(Extras.GOAL).orEmpty(),
        )
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else 0
        ServiceCompat.startForeground(this, AndroidNotifier.ID_CALL, ongoing(call), type)
        running = true
        lifecycleScope.launch {
            try {
                coordinator.run(call)
            } finally {
                running = false
                ServiceCompat.stopForeground(this@CallService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun ongoing(call: ResolvedCall) = NotificationCompat.Builder(this, AndroidNotifier.CH_CALL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(getString(R.string.live_notif_title, call.target.name))
        .setContentText(call.goal)
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setContentIntent(
            PendingIntent.getActivity(this, 1, packageManager.getLaunchIntentForPackage(packageName), PendingIntent.FLAG_IMMUTABLE),
        )
        .addAction(0, getString(R.string.take_over), command(ACTION_TAKE_OVER, 2))
        .addAction(0, getString(R.string.hang_up), command(ACTION_HANG_UP, 3))
        .build()

    private fun command(action: String, req: Int) = PendingIntent.getService(
        this, req, Intent(this, CallService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val ACTION_HANG_UP = "io.github.quezka.herald.HANG_UP"
        const val ACTION_TAKE_OVER = "io.github.quezka.herald.TAKE_OVER"
    }
}

class ServiceCallLauncher(private val context: Context) : CallLauncher {
    override fun launch(call: ResolvedCall) {
        val i = Intent(context, CallService::class.java)
            .putExtra(Extras.NAME, call.target.name)
            .putExtra(Extras.NUMBER, call.target.number)
            .putExtra(Extras.LABEL, call.target.label)
            .putExtra(Extras.GOAL, call.goal)
        androidx.core.content.ContextCompat.startForegroundService(context, i)
    }
}
