package io.github.quezka.herald.infra.db

import io.github.quezka.herald.domain.CallHistory
import io.github.quezka.herald.domain.CallOutcome
import io.github.quezka.herald.domain.CallRecord
import io.github.quezka.herald.domain.CallTarget
import io.github.quezka.herald.domain.Speaker
import io.github.quezka.herald.domain.Turn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class RoomCallHistory(private val dao: CallDao) : CallHistory {

    override fun all(): Flow<List<CallRecord>> = combine(dao.calls(), dao.turns()) { calls, turns ->
        val byCall = turns.groupBy { it.callId }
        calls.map { it.toRecord(byCall[it.id].orEmpty()) }
    }

    override suspend fun save(record: CallRecord): Long = dao.insertWithTurns(
        CallEntity(
            startedAt = record.startedAt, name = record.target.name, number = record.target.number,
            label = record.target.label, goal = record.goal, outcome = record.outcome.name,
            durationMs = record.durationMs, summary = record.summary, backend = record.backend,
        ),
    ) { id -> record.turns.mapIndexed { i, t -> TurnEntity(callId = id, position = i, speaker = t.speaker.name, text = t.text, atMs = t.atMs) } }

    override suspend fun get(id: Long): CallRecord? = dao.call(id)?.toRecord(dao.turnsOf(id))

    private fun CallEntity.toRecord(turns: List<TurnEntity>) = CallRecord(
        id = id, startedAt = startedAt, target = CallTarget(name, number, label), goal = goal,
        outcome = runCatching { CallOutcome.valueOf(outcome) }.getOrDefault(CallOutcome.FAILED),
        durationMs = durationMs,
        turns = turns.sortedBy { it.position }.map { Turn(runCatching { Speaker.valueOf(it.speaker) }.getOrDefault(Speaker.OTHER), it.text, it.atMs) },
        summary = summary, backend = backend,
    )
}
