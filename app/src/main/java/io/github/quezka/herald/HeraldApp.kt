package io.github.quezka.herald

import android.app.Application
import io.github.quezka.herald.application.CallCoordinator
import io.github.quezka.herald.application.HeraldServices
import io.github.quezka.herald.application.HeraldServicesOwner
import io.github.quezka.herald.application.ResolveContact
import io.github.quezka.herald.application.SubmitCall
import io.github.quezka.herald.infra.SystemClock
import io.github.quezka.herald.infra.audio.AndroidSpeechPacks
import io.github.quezka.herald.infra.audio.SpeakerphoneChannel
import io.github.quezka.herald.infra.contacts.AndroidContactDirectory
import io.github.quezka.herald.infra.db.HeraldDatabase
import io.github.quezka.herald.infra.db.RoomCallHistory
import io.github.quezka.herald.infra.llm.AndroidLlmProvider
import io.github.quezka.herald.infra.llm.FileModelImporter
import io.github.quezka.herald.infra.notify.AndroidNotifier
import io.github.quezka.herald.infra.service.ServiceCallLauncher
import io.github.quezka.herald.infra.settings.PrefsSettingsStore
import io.github.quezka.herald.infra.telephony.AndroidPhoneLine

/**
 * composition root = only place that wires infra -> application
 * arch test: root pkg may import all layers
 */
class HeraldApp : Application(), HeraldServicesOwner {
    override val services: HeraldServices by lazy { Graph(this) }

    private class Graph(app: Application) : HeraldServices {
        private val notifier = AndroidNotifier(app)
        override val settings = PrefsSettingsStore(app)
        override val history = RoomCallHistory(HeraldDatabase.open(app).calls())
        override val llms = AndroidLlmProvider(app)
        override val models = FileModelImporter(app)
        override val speech = AndroidSpeechPacks(app)
        override val resolve = ResolveContact(AndroidContactDirectory(app))
        override val coordinator = CallCoordinator(
            line = AndroidPhoneLine(app),
            // swap here for sip | bt headset channel later
            audio = SpeakerphoneChannel(app),
            llms = llms,
            settingsStore = settings,
            history = history,
            notifier = notifier,
            clock = SystemClock,
        )
        override val submit = SubmitCall(resolve, settings, ServiceCallLauncher(app), notifier, coordinator)
    }
}
