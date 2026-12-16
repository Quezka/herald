package io.github.quezka.herald.infra.telephony

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import io.github.quezka.herald.domain.LineState
import io.github.quezka.herald.domain.PhoneLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/**
 * normal cellular call from user sim
 * dial: `TelecomManager.placeCall` (`CALL_PHONE`) ; fallback `ACTION_CALL`
 * hang up: `TelecomManager.endCall` (`ANSWER_PHONE_CALLS`, api 28+)
 * state: `TelecomManager.isInCall` ; need `READ_PHONE_STATE`
 */
class AndroidPhoneLine(private val context: Context) : PhoneLine {
    private val telecom = context.getSystemService(TelecomManager::class.java)

    /**
     * poll telecom, no `TelephonyCallback` <- fresh callback gives stale IDLE just after dial -> call seen as ended
     * IDLE = 2 reads in a row
     */
    @SuppressLint("MissingPermission")
    override val state: Flow<LineState> = flow {
        var idle = 0
        while (true) {
            if (telecom.isInCall) { idle = 0; emit(LineState.OFFHOOK) } else if (++idle >= 2) emit(LineState.IDLE)
            delay(POLL_MS)
        }
    }.distinctUntilChanged()

    @SuppressLint("MissingPermission")
    override suspend fun dial(number: String) {
        require(granted(Manifest.permission.CALL_PHONE)) { "CALL_PHONE not granted" }
        val uri = Uri.fromParts("tel", number, null)
        try {
            // placeCall: no activity start -> ok from foreground service
            telecom.placeCall(uri, Bundle().apply { putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true) })
        } catch (_: SecurityException) {
            context.startActivity(Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun hangUp(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !granted(Manifest.permission.ANSWER_PHONE_CALLS)) return false
        // deprecated api 29 but only way w/o default dialer role
        @Suppress("DEPRECATION")
        return runCatching { telecom.endCall() }.getOrDefault(false)
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val POLL_MS = 300L
    }
}
