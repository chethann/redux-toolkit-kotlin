package io.github.chethann.redux.rtk.store

import io.github.chethann.redux.rtk.core.Action
import io.github.chethann.redux.rtk.core.Middleware
import io.github.chethann.redux.rtk.core.Reducer
import io.github.chethann.redux.rtk.core.Store
import io.github.chethann.redux.rtk.thunk.thunkMiddleware
import kotlinx.coroutines.CoroutineScope

// ── configureStore ────────────────────────────────────────────────────────────

/**
 * Configuration options for [configureStore].
 *
 * @param S The root state type.
 */
class StoreConfig<S>(
    /**
     * The root reducer.  May be a single [Reducer] or set via the [reducer] property.
     */
    var reducer: Reducer<S>? = null,
    /**
     * Optional pre-loaded state.  If non-null, this value is used as the store's
     * initial state instead of what the reducer would compute from `undefined`.
     */
    var preloadedState: S? = null,
    /**
     * Middleware configuration lambda.  Receives the list of default middleware
     * ([ThunkMiddleware]) and should return the full middleware list to use.
     *
     * ```kotlin
     * middleware = { default -> default + loggingMiddleware() }
     * ```
     */
    var middleware: (List<Middleware<S>>) -> List<Middleware<S>> = { it },
    /**
     * Optional coroutine scope for the store.  Defaults to a new scope if not provided.
     */
    var scope: CoroutineScope? = null,
)

/**
 * Creates and configures a Redux [Store].
 *
 * This is the Kotlin RTK equivalent of Redux Toolkit's `configureStore`.  It:
 * - Wires the [ThunkMiddleware] by default (for [createAsyncThunk] / [dispatch(Thunk)] support)
 * - Composes the middleware chain around the raw reducer dispatch
 * - Returns a [Store] backed by a [kotlinx.coroutines.flow.StateFlow]
 *
 * ### Basic example
 * ```kotlin
 * val store = configureStore<AppState> {
 *     reducer = rootReducer
 * }
 * store.stateFlow.collect { state -> println(state) }
 * store.dispatch(increment())
 * ```
 *
 * ### With extra middleware
 * ```kotlin
 * val store = configureStore<AppState> {
 *     reducer = rootReducer
 *     middleware = { default -> default + loggingMiddleware() }
 * }
 * ```
 *
 * ### With pre-loaded state
 * ```kotlin
 * val store = configureStore<AppState> {
 *     reducer = rootReducer
 *     preloadedState = savedState
 * }
 * ```
 */
fun <S> configureStore(block: StoreConfig<S>.() -> Unit): Store<S> {
    val config = StoreConfig<S>()
    config.block()

    val reducer =
        config.reducer
            ?: error("configureStore: 'reducer' must be provided.")

    val defaultMiddleware: List<Middleware<S>> = listOf(thunkMiddleware())
    val middleware = config.middleware(defaultMiddleware)

    val initialState: S =
        config.preloadedState
            ?: reducer(
                @Suppress("UNCHECKED_CAST")
                (null as S),
                Action("@@redux-rtk/INIT"),
            )

    return if (config.scope != null) {
        ReduxStore(initialState, reducer, middleware, config.scope!!)
    } else {
        ReduxStore(initialState, reducer, middleware)
    }
}

/**
 * Convenience overload: build a store from a map of named slice reducers.
 *
 * Each key becomes a top-level key in the root state map.
 *
 * ```kotlin
 * val store = configureStore(
 *     reducers = mapOf(
 *         "counter" to counterSlice.reducer,
 *         "todos"   to todosSlice.reducer
 *     )
 * )
 * val counterState = store.state["counter"] as CounterState
 * ```
 */
@Suppress("UNCHECKED_CAST")
fun configureStore(
    reducers: Map<String, Reducer<Any?>>,
    preloadedState: Map<String, Any?> = emptyMap(),
    middleware: (List<Middleware<Map<String, Any?>>>) -> List<Middleware<Map<String, Any?>>> = { it },
    scope: CoroutineScope? = null,
): Store<Map<String, Any?>> {
    val combined: Reducer<Map<String, Any?>> = { state, action ->
        reducers.entries.fold(state) { acc, (key, reducer) ->
            val sliceState = acc[key]
            val newSliceState = reducer(sliceState, action)
            if (newSliceState !== sliceState) acc + (key to newSliceState) else acc
        }
    }

    // Initialise each slice individually to get their initial states.
    val initAction = Action("@@redux-rtk/INIT")
    val initialState: Map<String, Any?> =
        if (preloadedState.isNotEmpty()) {
            preloadedState
        } else {
            reducers.mapValues { (_, reducer) -> reducer(null, initAction) }
        }

    val defaultMiddleware: List<Middleware<Map<String, Any?>>> = listOf(thunkMiddleware())
    val mw = middleware(defaultMiddleware)

    return if (scope != null) {
        ReduxStore(initialState, combined, mw, scope)
    } else {
        ReduxStore(initialState, combined, mw)
    }
}
