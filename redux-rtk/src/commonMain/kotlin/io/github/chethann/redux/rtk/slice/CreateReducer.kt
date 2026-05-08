package io.github.chethann.redux.rtk.slice

import io.github.chethann.redux.rtk.core.Action
import io.github.chethann.redux.rtk.core.Reducer

/**
 * A case handler entry: a predicate over the action type + the reducer to invoke.
 */
internal data class CaseEntry<S>(
    val matcher: (Action) -> Boolean,
    val reducer: (S, Action) -> S,
)

/**
 * Builder DSL for constructing a [Reducer] from individual case handlers.
 *
 * Mirrors Redux Toolkit's `createReducer` builder-callback API:
 * ```kotlin
 * val reducer = createReducer(CounterState(0)) {
 *     addCase(increment) { state, _ -> state.copy(value = state.value + 1) }
 *     addCase(incrementBy) { state, action ->
 *         state.copy(value = state.value + (action.payload as Int))
 *     }
 *     addMatcher({ it.type.startsWith("counter/") }) { state, _ -> state }
 *     addDefaultCase { state, _ -> state }
 * }
 * ```
 */
class ReducerBuilder<S>(
    private val initialState: S,
) {
    private val cases = mutableListOf<CaseEntry<S>>()
    private var defaultCase: ((S, Action) -> S)? = null

    // ── addCase overloads ────────────────────────────────────────────────────

    /** Add a case for an [ActionCreator] (matches on [ActionCreator.type]). */
    fun <P> addCase(
        creator: ActionCreator<P>,
        handler: (state: S, action: Action) -> S,
    ) {
        cases += CaseEntry({ it.type == creator.type }, handler)
    }

    /** Add a case matched by a raw action type string. */
    fun addCase(
        type: String,
        handler: (state: S, action: Action) -> S,
    ) {
        cases += CaseEntry({ it.type == type }, handler)
    }

    // ── addMatcher ───────────────────────────────────────────────────────────

    /**
     * Add a case that fires whenever [matcher] returns true for an action.
     * Multiple matchers can match the same action (they run in insertion order).
     */
    fun addMatcher(
        matcher: (Action) -> Boolean,
        handler: (state: S, action: Action) -> S,
    ) {
        cases += CaseEntry(matcher, handler)
    }

    // ── addDefaultCase ───────────────────────────────────────────────────────

    /** Fallback handler invoked when no case or matcher matched the action. */
    fun addDefaultCase(handler: (state: S, action: Action) -> S) {
        defaultCase = handler
    }

    // ── build ────────────────────────────────────────────────────────────────

    internal fun build(): Reducer<S> {
        val snapshot = cases.toList()
        val default = defaultCase
        return reducer@{ state, action ->
            var matched = false
            var current = state
            for (entry in snapshot) {
                if (entry.matcher(action)) {
                    current = entry.reducer(current, action)
                    matched = true
                }
            }
            if (!matched && default != null) {
                current = default(current, action)
            }
            current
        }
    }
}

/**
 * Creates a [Reducer] using a [ReducerBuilder] DSL.
 *
 * ```kotlin
 * val counterReducer = createReducer(CounterState(0)) {
 *     addCase(increment) { state, _ -> state.copy(value = state.value + 1) }
 *     addCase(decrement) { state, _ -> state.copy(value = state.value - 1) }
 * }
 * ```
 */
fun <S> createReducer(
    initialState: S,
    builderAction: ReducerBuilder<S>.() -> Unit,
): Reducer<S> {
    val builder = ReducerBuilder(initialState)
    builder.builderAction()
    val inner = builder.build()
    // If state is null (first call before any state exists) return initialState.
    @Suppress("UNCHECKED_CAST")
    return { state, action ->
        val s: S = if (state == null) initialState else state
        inner(s, action)
    }
}
