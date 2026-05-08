package io.github.chethann.redux.rtk.store

import io.github.chethann.redux.rtk.core.Action
import io.github.chethann.redux.rtk.core.Middleware
import io.github.chethann.redux.rtk.core.Reducer
import io.github.chethann.redux.rtk.core.Store
import io.github.chethann.redux.rtk.core.applyMiddleware
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Internal [Store] implementation backed by a [MutableStateFlow].
 *
 * Dispatch is synchronous: the reducer runs immediately on the calling thread/coroutine
 * and [stateFlow] is updated before [dispatch] returns.
 */
internal class ReduxStore<S>(
    initialState: S,
    private val reducer: Reducer<S>,
    middlewareList: List<Middleware<S>>,
    storeScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : Store<S> {
    private val _stateFlow = MutableStateFlow(initialState)

    override val stateFlow: StateFlow<S> = _stateFlow.asStateFlow()
    override val state: S get() = _stateFlow.value
    override val scope: CoroutineScope = storeScope

    private val listeners = mutableListOf<(S) -> Unit>()

    /** Raw reducer dispatch — bypasses middleware. */
    private fun baseDispatch(action: Action): Action {
        _stateFlow.value = reducer(_stateFlow.value, action)
        listeners.forEach { it(_stateFlow.value) }
        return action
    }

    /** The middleware-enhanced dispatch chain (set during init). */
    private var enhancedDispatch: (Action) -> Action = ::baseDispatch

    init {
        // Wire middleware after the store is fully initialised so middleware lambdas
        // that capture `this` see a valid store reference.
        enhancedDispatch = applyMiddleware(this, middlewareList, ::baseDispatch)
    }

    override fun dispatch(action: Action): Action = enhancedDispatch(action)

    override fun <T> select(selector: (S) -> T): Flow<T> = _stateFlow.map(selector).distinctUntilChanged()

    override fun subscribe(listener: (S) -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }
}
