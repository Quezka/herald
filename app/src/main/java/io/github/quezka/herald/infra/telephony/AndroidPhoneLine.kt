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
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import io.github.quezka.herald.domain.LineState
import io.github.quezka.herald.domain.PhoneLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

/**
 * normal cellular call from user sim
 * dial: `TelecomManager.placeCall` (`CALL_PHONE`) ; fallback `ACTION_CALL`
 * hang up: `TelecomManager.endCall` (`ANSWER_PHONE_CALLS`, api 28+)
 * state: `TelephonyCallback` (api 31+) | `PhoneStateListener` ; need `READ_PHONE_STATE`
 */
class AndroidPhoneLine(private val context: Context) : PhoneLine {
    private val telephony = context.getSystemService(TelephonyManager::class.java)
    private val telecom = context.getSystemService(TelecomManager::class.java)

    override val state: Flow<LineState> = callbackFlow {
        fun map(s: Int) = when (s) {
            TelephonyManager.CALL_STATE_OFFHOOK -> LineState.OFFHOOK
            TelephonyManager.CALL_STATE_RINGING -> LineState.DIALING
            else -> LineState.IDLE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) { trySend(map(state)) }
            }
            telephony.registerTelephonyCallback(ContextCompat.getMainExecutor(context), cb)
            awaitClose { telephony.unregisterTelephonyCallback(cb) }
        } else {
            @Suppress("DEPRECATION")
            val l = object : PhoneStateListener() {
                @Deprecated("old api")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) { trySend(map(state)) }
            }
            @Suppress("DEPRECATION")
            withContext(Dispatchers.Main) { telephony.listen(l, PhoneStateListener.LISTEN_CALL_STATE) }
            @Suppress("DEPRECATION")
            awaitClose { telephony.listen(l, PhoneStateListener.LISTEN_NONE) }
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
}
