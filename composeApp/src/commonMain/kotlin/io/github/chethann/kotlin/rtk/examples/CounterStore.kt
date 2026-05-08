package io.github.chethann.kotlin.rtk.examples

import io.github.chethann.redux.rtk.core.Store
import io.github.chethann.redux.rtk.slice.ActionCreator
import io.github.chethann.redux.rtk.slice.createSlice
import io.github.chethann.redux.rtk.store.configureStore

// ── State ─────────────────────────────────────────────────────────────────────

data class CounterState(
    val value: Int = 0,
)

// ── Typed actions holder ──────────────────────────────────────────────────────

data class CounterActions(
    val increment: ActionCreator<Unit>,
    val decrement: ActionCreator<Unit>,
    val incrementBy: ActionCreator<Int>,
    val reset: ActionCreator<Unit>,
)

// ── Slice ─────────────────────────────────────────────────────────────────────

val counterSlice =
    createSlice(
        name = "counter",
        initialState = CounterState(),
        actionsFactory = { creators ->
            CounterActions(
                increment = creators["increment"] as ActionCreator<Unit>,
                decrement = creators["decrement"] as ActionCreator<Unit>,
                incrementBy = creators["incrementBy"] as ActionCreator<Int>,
                reset = creators["reset"] as ActionCreator<Unit>,
            )
        },
    ) {
        on<Unit>("increment") { state, _ -> state.copy(value = state.value + 1) }
        on<Unit>("decrement") { state, _ -> state.copy(value = state.value - 1) }
        on<Int>("incrementBy") { state, action -> state.copy(value = state.value + (action.payload as Int)) }
        on<Unit>("reset") { _, _ -> CounterState() }
    }

// ── Store ─────────────────────────────────────────────────────────────────────

fun createCounterStore(): Store<CounterState> =
    configureStore {
        reducer = counterSlice.reducer
    }
