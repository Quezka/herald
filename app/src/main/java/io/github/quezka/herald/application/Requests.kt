package io.github.quezka.herald.application

import io.github.quezka.herald.domain.CallRequest
import io.github.quezka.herald.domain.Resolution
import io.github.quezka.herald.domain.ResolvedCall
import io.github.quezka.herald.domain.SettingsStore

sealed interface Intake {
    /** dialing now */
    data class Started(val call: ResolvedCall) : Intake
    /** confirm on -> notification + app shows confirm */
    data class NeedsConfirm(val call: ResolvedCall) : Intake
    data class NeedsPick(val request: CallRequest, val resolution: Resolution.Ambiguous) : Intake
    data class NotFound(val request: CallRequest) : Intake
    data object Busy : Intake
}

/** entry for every source: app ui | gemini app fn | share | deep link | shortcut */
class SubmitCall(
    private val resolve: ResolveContact,
    private val settings: SettingsStore,
    private val launcher: CallLauncher,
    private val notifier: UserNotifier,
    private val coordinator: CallCoordinator,
) {
    /** `confirmed` = user already pressed call in app */
    suspend operator fun invoke(request: CallRequest, confirmed: Boolean): Intake {
        if (coordinator.busy) return Intake.Busy
        return when (val r = resolve(request.to)) {
            is Resolution.Found -> start(ResolvedCall(r.target, request.goal), confirmed)
            is Resolution.Ambiguous -> Intake.NeedsPick(request, r)
            Resolution.NotFound -> Intake.NotFound(request)
        }
    }

    suspend fun start(call: ResolvedCall, confirmed: Boolean): Intake {
        if (coordinator.busy) return Intake.Busy
        if (!confirmed && settings.current().confirmBeforeDial) {
            notifier.askConfirm(call)
            return Intake.NeedsConfirm(call)
        }
        launcher.launch(call)
        return Intake.Started(call)
    }
}
