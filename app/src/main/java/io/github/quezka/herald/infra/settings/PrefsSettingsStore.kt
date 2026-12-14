package io.github.quezka.herald.infra.settings

import android.content.Context
import io.github.quezka.herald.domain.Language
import io.github.quezka.herald.domain.LlmBackend
import io.github.quezka.herald.domain.Settings
import io.github.quezka.herald.domain.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.updateAndGet

class PrefsSettingsStore(context: Context) : SettingsStore {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    override val settings: StateFlow<Settings> = state

    override suspend fun current(): Settings = state.value

    override suspend fun update(change: (Settings) -> Settings) {
        // atomic read-modify-write
        val s = state.updateAndGet(change)
        prefs.edit()
            .putString("userName", s.userName)
            .putString("language", s.language.name)
            .putBoolean("confirm", s.confirmBeforeDial)
            .putString("backend", s.backend.name)
            .putString("modelPath", s.modelPath)
            .putInt("maxDuration", s.maxDurationSec)
            .putInt("maxTurns", s.maxTurns)
            .apply()
    }

    private fun read(): Settings {
        val d = Settings()
        return Settings(
            userName = prefs.getString("userName", d.userName).orEmpty(),
            language = Language.of(prefs.getString("language", null)),
            confirmBeforeDial = prefs.getBoolean("confirm", d.confirmBeforeDial),
            backend = runCatching { LlmBackend.valueOf(prefs.getString("backend", null) ?: "AUTO") }.getOrDefault(LlmBackend.AUTO),
            modelPath = prefs.getString("modelPath", null),
            maxDurationSec = prefs.getInt("maxDuration", d.maxDurationSec),
            maxTurns = prefs.getInt("maxTurns", d.maxTurns),
        )
    }
}
