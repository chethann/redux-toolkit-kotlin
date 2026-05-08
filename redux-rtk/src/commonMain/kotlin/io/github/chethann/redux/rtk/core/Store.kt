package io.github.chethann.redux.rtk.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The Redux store interface.
 *
 * A store holds the complete state tree of your application. It exposes:
 * - [state]      – the current snapshot of the state (synchronous read)
 * - [stateFlow]  – a [StateFlow] for reactive observation (Compose-friendly via `collectAsState()`)
 * - [dispatch]   – send an [Action] through the middleware chain and into the root reducer
 * - [select]     – derive a [Flow] of a sub-piece of state (distinct-until-changed)
 * - [subscribe]  – register a lambda that is called after every state change; returns an unsubscribe handle
 * - [scope]      – the [CoroutineScope] owned by the store (used by async thunks)
 */
interface Store<S> {
    val state: S
    val stateFlow: StateFlow<S>
    val scope: CoroutineScope

    fun dispatch(action: Action): Action

    fun <T> select(selector: (S) -> T): Flow<T>

    fun subscribe(listener: (S) -> Unit): () -> Unit
}
