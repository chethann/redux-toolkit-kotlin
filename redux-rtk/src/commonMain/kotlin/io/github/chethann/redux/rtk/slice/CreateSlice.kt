package io.github.chethann.redux.rtk.slice

import io.github.chethann.redux.rtk.core.Action
import io.github.chethann.redux.rtk.core.Reducer

/**
 * The result returned by [createSlice].
 *
 * @param S    The slice state type.
 * @param Acts The generated action creators holder.
 *
 * @property name         The slice name (used as action type prefix).
 * @property reducer      The reducer function for this slice.
 * @property actions      Holder object containing the generated [ActionCreator]s.
 * @property getInitialState  Returns the initial state value passed to [createSlice].
 * @property selectSlice  A selector that extracts this slice's state from a map-based root state.
 */
data class SliceResult<S, Acts>(
    val name: String,
    val reducer: Reducer<S>,
    val actions: Acts,
    val getInitialState: () -> S,
    val selectSlice: (Map<String, Any?>) -> S?,
)

/**
 * DSL scope used inside the [createSlice] lambda.
 *
 * Each call to [on] registers a case reducer for an auto-generated action type
 * `"<name>/<caseName>"` and records the corresponding [ActionCreator].
 *
 * The [extraReducers] block allows responding to actions defined elsewhere
 * (e.g. [AsyncThunkCreator] lifecycle actions).
 */
class SliceBuilder<S>(
    private val name: String,
    private val initialState: S,
) {
    internal val actionCreators = mutableMapOf<String, ActionCreator<*>>()
    private val reducerBuilder = ReducerBuilder(initialState)

    // ── Case reducers ────────────────────────────────────────────────────────

    /**
     * Registers a case reducer for the action type `"<sliceName>/<caseName>"`.
     * An [ActionCreator]<[P]> with that type is automatically created and stored
     * under [caseName] in [actions].
     *
     * @param caseName  Short name for this action (becomes part of the type string).
     * @param handler   Pure function `(S, Action) -> S`.
     */
    fun <P> on(
        caseName: String,
        handler: (state: S, action: Action) -> S,
    ): ActionCreator<P> {
        val type = "$name/$caseName"
        val creator = ActionCreator<P>(type)
        actionCreators[caseName] = creator
        reducerBuilder.addCase(type, handler)
        return creator
    }

    // ── Extra reducers ───────────────────────────────────────────────────────

    /**
     * Allows the slice to react to action types defined outside of this slice
     * (e.g. lifecycle actions from [createAsyncThunk]).
     *
     * ```kotlin
     * extraReducers {
     *     addCase(fetchUser.pending)   { state, _ -> state.copy(loading = true) }
     *     addCase(fetchUser.fulfilled) { state, action -> ... }
     *     addCase(fetchUser.rejected)  { state, action -> ... }
     * }
     * ```
     */
    fun extraReducers(block: ReducerBuilder<S>.() -> Unit) {
        reducerBuilder.block()
    }

    internal fun buildReducer(): Reducer<S> {
        val inner = reducerBuilder.build()
        @Suppress("UNCHECKED_CAST")
        return { state, action ->
            val s: S = if (state == null) initialState else state
            inner(s, action)
        }
    }
}

/**
 * Creates a Redux slice — the central building block of Kotlin RTK.
 *
 * A slice combines an [initialState], a set of case reducers (defined via [SliceBuilder.on]),
 * and optional [SliceBuilder.extraReducers] into a self-contained unit that exposes:
 * - a typed [SliceResult.reducer]
 * - auto-generated [SliceResult.actions] (populated into [actionsFactory])
 *
 * Because Kotlin lacks JS's dynamic property generation, the caller provides an
 * [actionsFactory] lambda that maps the [SliceBuilder]'s [actionCreators] map into a
 * strongly-typed actions holder.  For simple slices you can use the raw map directly via
 * [SliceResult.actions].
 *
 * ### Example
 * ```kotlin
 * data class CounterState(val value: Int = 0)
 *
 * val counterSlice = createSlice("counter", CounterState()) {
 *     on<Unit>("increment") { state, _ -> state.copy(value = state.value + 1) }
 *     on<Unit>("decrement") { state, _ -> state.copy(value = state.value - 1) }
 *     on<Int>("incrementBy") { state, action ->
 *         state.copy(value = state.value + (action.payload as Int))
 *     }
 * }
 * // Access generated action creators:
 * store.dispatch(counterSlice.actions["increment"]!!())  // Unit payload
 * ```
 *
 * For a typed actions holder use the overload that accepts [actionsFactory].
 */
fun <S> createSlice(
    name: String,
    initialState: S,
    block: SliceBuilder<S>.() -> Unit,
): SliceResult<S, Map<String, ActionCreator<*>>> {
    val builder = SliceBuilder<S>(name, initialState)
    builder.block()
    val reducer = builder.buildReducer()
    val actionsMap = builder.actionCreators.toMap()
    @Suppress("UNCHECKED_CAST")
    return SliceResult(
        name = name,
        reducer = reducer,
        actions = actionsMap,
        getInitialState = { initialState },
        selectSlice = { rootState -> rootState[name] as? S },
    )
}

/**
 * Overload that lets you provide a typed [actionsFactory] to transform the raw
 * [Map<String, ActionCreator<*>>] into a strongly-typed actions holder [Acts].
 *
 * ### Example
 * ```kotlin
 * data class CounterActions(
 *     val increment: ActionCreator<Unit>,
 *     val decrement: ActionCreator<Unit>,
 *     val incrementBy: ActionCreator<Int>
 * )
 *
 * val counterSlice = createSlice("counter", CounterState(), actionsFactory = { creators ->
 *     CounterActions(
 *         increment   = creators["increment"] as ActionCreator<Unit>,
 *         decrement   = creators["decrement"] as ActionCreator<Unit>,
 *         incrementBy = creators["incrementBy"] as ActionCreator<Int>
 *     )
 * }) {
 *     on<Unit>("increment") { state, _ -> state.copy(value = state.value + 1) }
 *     on<Unit>("decrement") { state, _ -> state.copy(value = state.value - 1) }
 *     on<Int>("incrementBy") { state, action ->
 *         state.copy(value = state.value + (action.payload as Int))
 *     }
 * }
 *
 * store.dispatch(counterSlice.actions.increment())
 * ```
 */
fun <S, Acts> createSlice(
    name: String,
    initialState: S,
    actionsFactory: (Map<String, ActionCreator<*>>) -> Acts,
    block: SliceBuilder<S>.() -> Unit,
): SliceResult<S, Acts> {
    val builder = SliceBuilder<S>(name, initialState)
    builder.block()
    val reducer = builder.buildReducer()
    val actionsMap = builder.actionCreators.toMap()
    @Suppress("UNCHECKED_CAST")
    return SliceResult(
        name = name,
        reducer = reducer,
        actions = actionsFactory(actionsMap),
        getInitialState = { initialState },
        selectSlice = { rootState -> rootState[name] as? S },
    )
}
