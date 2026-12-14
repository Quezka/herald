package io.github.quezka.herald.infra

import io.github.quezka.herald.domain.Clock

object SystemClock : Clock {
    override fun now(): Long = System.currentTimeMillis()
}
