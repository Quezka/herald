package io.github.quezka.herald.application

import io.github.quezka.herald.domain.CallHistory
import io.github.quezka.herald.domain.SettingsStore

/** what presentation may use ; impl = composition root (`HeraldApp`) */
interface HeraldServices {
    val submit: SubmitCall
    val resolve: ResolveContact
    val coordinator: CallCoordinator
    val history: CallHistory
    val settings: SettingsStore
    val llms: LlmProvider
    val models: ModelImporter
    val speech: SpeechPacks
}

/** `Application` implements this -> presentation finds services w/o infra import */
interface HeraldServicesOwner {
    val services: HeraldServices
}
