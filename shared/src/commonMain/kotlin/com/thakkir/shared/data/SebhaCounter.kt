package com.thakkir.shared.data

import com.thakkir.shared.AppLanguage
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

sealed interface CounterState {
    data object Loading : CounterState
    data class Ready(
        val count: Long,
        val preferences: Preferences = Preferences(),
        val legacy: String? = null,
        val canUndo: Boolean = false,
    ) : CounterState {
        fun snapshot() = Snapshot(count, preferences, legacy)
    }
    data object StorageError : CounterState
}

class SebhaCounter internal constructor(
    private val dao: SebhaDao,
    private val initial: Preferences = Preferences(),
    private val closeDatabase: () -> Unit = {},
) {
    internal constructor(database: SebhaDatabase, initial: Preferences = Preferences()) :
        this(database.counter(), initial, { database.close() })

    private sealed interface Action {
        data object Increment : Action
        data object Reset : Action
        data object Reload : Action
        data class Edit(val change: (Preferences) -> Preferences) : Action
        data class Apply(val review: Review, val result: CompletableDeferred<Boolean>) : Action
    }

    private val actions = Channel<Action>(Channel.UNLIMITED).apply { trySend(Action.Reload) }
    private val current = MutableStateFlow<CounterState>(CounterState.Loading)
    val state = current.asStateFlow()
    private var undo: String? = null

    private fun publish(value: Snapshot, rollback: String?) {
        undo = rollback
        current.value = CounterState.Ready(value.count, value.preferences, value.legacy, rollback != null)
    }

    // One serialized writer. A restore and its one-step rollback occupy one atomic SQLite row.
    private val writer = CoroutineScope(Dispatchers.Default).launch {
        try {
            for (action in actions) {
                val result = (action as? Action.Apply)?.result
                try {
                    if (action == Action.Reload) {
                        val row = dao.read() ?: SebhaRow()
                        val value = row.snapshot(initial)
                        if (row.preferences == null) dao.save(row.copy(preferences = value.preferences.json().toString()))
                        publish(value, row.rollback)
                        continue
                    }
                    val old = (current.value as? CounterState.Ready)?.snapshot() ?: continue
                    when (action) {
                        Action.Reset, Action.Increment -> {
                            if (action == Action.Increment && old.count == Long.MAX_VALUE) continue
                            val count = if (action == Action.Reset) 0L else old.count + 1
                            check(dao.updateCount(count) == 1)
                            publish(old.copy(count = count), undo)
                        }
                        is Action.Edit -> {
                            val next = old.copy(preferences = action.change(old.preferences))
                            if (next == old) continue
                            dao.save(next.toRow(undo))
                            publish(next, undo)
                        }
                        is Action.Apply -> {
                            if (old != action.review.before) continue
                            val next = action.review.after
                            val previous = if (action.review.source == Source.Undo) {
                                // A saved rollback may still have a version 1 envelope.
                                val prior = undo ?: continue
                                if (decodeNative(Json.parseToJsonElement(prior).jsonObject) != next) continue
                                null
                            } else old.exportJson()
                            val row = next.toRow(previous)
                            dao.save(row)
                            if (dao.read() != row) {
                                dao.save(old.toRow(undo))
                                error("Restore verification failed")
                            }
                            publish(next, previous)
                            action.result.complete(true)
                        }
                        Action.Reload -> Unit
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    current.value = CounterState.StorageError
                } finally {
                    result?.complete(false)
                }
            }
        } finally {
            closeDatabase()
        }
    }

    private fun Snapshot.toRow(previous: String?) = SebhaRow(
        count = count, preferences = preferences.json().toString(), legacy = legacy, rollback = previous,
    )

    fun practice(edit: (com.thakkir.shared.Practice) -> com.thakkir.shared.Practice) {
        actions.trySend(Action.Edit { it.copy(practice = edit(it.practice)) })
    }

    fun increment() { actions.trySend(Action.Increment) }
    fun reset() { actions.trySend(Action.Reset) }
    fun retry() { actions.trySend(Action.Reload) }
    fun language(value: AppLanguage) { actions.trySend(Action.Edit { it.copy(language = value) }) }
    fun theme(value: Theme) { actions.trySend(Action.Edit { it.copy(theme = value) }) }
    fun largeText(value: Boolean) { actions.trySend(Action.Edit { it.copy(largeText = value) }) }

    fun snapshot() = (state.value as CounterState.Ready).snapshot()

    fun reviewUndo(): Review {
        val before = snapshot()
        val prior = decodeNative(Json.parseToJsonElement(checkNotNull(undo)).jsonObject)
        return Review(before, prior, Source.Undo)
    }

    suspend fun applyReview(review: Review): Boolean {
        val result = CompletableDeferred<Boolean>()
        actions.send(Action.Apply(review, result))
        return result.await()
    }

    suspend fun close() {
        actions.close()
        writer.join()
    }
}
