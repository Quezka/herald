package io.github.quezka.herald.presentation.entry

import android.content.Intent
import io.github.quezka.herald.domain.CallRequest
import io.github.quezka.herald.domain.RequestParser

/**
 * intents -> request
 * deep link `herald://call?to=..&msg=..` | share text | confirm from notification | open record
 * extra keys = same str as `infra.notify.Extras` <- presentation !import infra
 */
sealed interface IncomingRequest {
    data class Submit(val request: CallRequest) : IncomingRequest
    data class Confirm(val name: String, val number: String, val label: String, val goal: String) : IncomingRequest
    data class ShowRecord(val id: Long) : IncomingRequest
    data object None : IncomingRequest

    companion object {
        const val ACTION_CONFIRM = "io.github.quezka.herald.CONFIRM"
        const val ACTION_SHOW_CALL = "io.github.quezka.herald.SHOW_CALL"

        fun from(intent: Intent?): IncomingRequest {
            if (intent == null) return None
            return when (intent.action) {
                Intent.ACTION_VIEW -> {
                    val u = intent.data ?: return None
                    if (u.scheme != "herald" || u.host != "call") return None
                    fromLink(u.getQueryParameter("to"), u.getQueryParameter("msg"))
                }
                Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { Submit(RequestParser.parse(it)) } ?: None
                ACTION_CONFIRM -> Confirm(
                    intent.getStringExtra("name").orEmpty(), intent.getStringExtra("number").orEmpty(),
                    intent.getStringExtra("label").orEmpty(), intent.getStringExtra("goal").orEmpty(),
                ).takeIf { it.number.isNotBlank() } ?: None
                ACTION_SHOW_CALL -> intent.getLongExtra("recordId", -1).takeIf { it > 0 }?.let { ShowRecord(it) } ?: None
                else -> None
            }
        }

        fun fromLink(to: String?, msg: String?): IncomingRequest {
            val t = to.orEmpty().trim()
            val m = msg.orEmpty().trim()
            if (t.isEmpty() && m.isEmpty()) return None
            // only msg -> may hold "chiama X, ..." -> parse
            return Submit(if (t.isEmpty()) RequestParser.parse(m) else CallRequest(t, m))
        }
    }
}
