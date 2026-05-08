package io.github.chethann.redux.rtk.thunk

import io.github.chethann.redux.rtk.core.Action
import io.github.chethann.redux.rtk.core.Store
import io.github.chethann.redux.rtk.slice.ActionCreator
import kotlinx.coroutines.launch

// ── Async lifecycle action types ─────────────────────────────────────────────

/** Lifecycle action dispatched immediately before the payload creator is called. */
internal const val PENDING = "pending"

/** Lifecycle action dispatched when the payload creator resolves successfully. */
internal const val FULFILLED = "fulfilled"

/** Lifecycle action dispatched when the payload creator throws or is rejected. */
internal const val REJECTED = "rejected"

// ── Async thunk result types ─────────────────────────────────────────────────

/** Marker returned by [createAsyncThunk] dispatch to indicate success. */
data class FulfilledAction(
    val action: Action,
)

/** Marker returned by [createAsyncThunk] dispatch to indicate failure. */
data class RejectedAction(
    val action: Action,
    val error: Throwable,
)

// ── AsyncThunkCreator ────────────────────────────────────────────────────────

/**
 * The object returned by [createAsyncThunk].
 *
 * It exposes the three lifecycle [ActionCreator]s and is itself callable via
 * [invoke] — dispatching it on a [Store] will launch the async work and
 * automatically dispatch `pending` / `fulfilled` / `rejected` actions.
 *
 * ### Typical usage
 * ```kotlin
 * // 1. Define the thunk
 * val fetchUser = createAsyncThunk<User, String>("users/fetchById") { id, _ ->
 *     api.getUser(id)   // suspending
 * }
 *
 * // 2. React to lifecycle in a slice
 * extraReducers {
 *     addCase(fetchUser.pending)   { state, _ -> state.copy(loading = true) }
 *     addCase(fetchUser.fulfilled) { state, action ->
 *         state.copy(user = action.payload as User, loading = false)
 *     }
 *     addCase(fetchUser.rejected)  { state, _ -> state.copy(loading = false, error = true) }
 * }
 *
 * // 3. Dispatch
 * store.dispatch(fetchUser("user-123"))
 * ```
 *
 * @param R  The resolved payload type.
 * @param A  The argument type passed when invoking the thunk.
 */
class AsyncThunkCreator<R, A>(
    val typePrefix: String,
) {
    /** `"<typePrefix>/pending"` */
    val pending = ActionCreator<A>("$typePrefix/$PENDING")

    /** `"<typePrefix>/fulfilled"` */
    val fulfilled = ActionCreator<R>("$typePrefix/$FULFILLED")

    /** `"<typePrefix>/rejected"` */
    val rejected = ActionCreator<Throwable>("$typePrefix/$REJECTED")

    internal lateinit var payloadCreator: suspend (arg: A, thunkApi: ThunkApi) -> R

    /**
     * Returns a [Thunk] that, when dispatched on a [Store], executes the payload creator
     * and dispatches the appropriate lifecycle actions.
     */
    operator fun invoke(arg: A): Thunk<*> =
        { store: Store<*> ->
            @Suppress("UNCHECKED_CAST")
            val typedStore = store as Store<Any?>
            typedStore.dispatch(Action(type = pending.type, payload = arg))
            try {
                val result = payloadCreator(arg, ThunkApi(typedStore))
                typedStore.dispatch(Action(type = fulfilled.type, payload = result))
            } catch (e: Throwable) {
                typedStore.dispatch(Action(type = rejected.type, payload = e, error = true))
            }
        }
}

/**
 * Context object passed to the async thunk's payload creator.
 *
 * Mirrors the JS `ThunkAPI` object which provides `dispatch`, `getState`, and
 * `rejectWithValue`.
 */
class ThunkApi(
    private val store: Store<*>,
) {
    fun dispatch(action: Action): Action = store.dispatch(action)

    fun getState(): Any? = store.state

    /**
     * Signals that the thunk should reject with the given [value] as the
     * rejected action's payload instead of re-throwing.
     */
    fun rejectWithValue(value: Any?): Nothing = throw RejectWithValueException(value)
}

/** Internal exception used to carry a custom rejection value. */
class RejectWithValueException(
    val value: Any?,
) : Exception("Rejected with value: $value")

// ── Factory function ─────────────────────────────────────────────────────────

/**
 * Creates an [AsyncThunkCreator] for an async operation.
 *
 * @param typePrefix     A string prefix for the generated action types
 *                       (`"<typePrefix>/pending"`, `"<typePrefix>/fulfilled"`,
 *                       `"<typePrefix>/rejected"`).
 * @param payloadCreator A suspending lambda that receives the argument [A] and a
 *                       [ThunkApi] and returns the resolved value [R].
 *                       Throw [ThunkApi.rejectWithValue] to reject with a custom value.
 *
 * @return An [AsyncThunkCreator] that can be dispatched on any [Store].
 */
fun <R, A> createAsyncThunk(
    typePrefix: String,
    payloadCreator: suspend (arg: A, thunkApi: ThunkApi) -> R,
): AsyncThunkCreator<R, A> {
    val creator = AsyncThunkCreator<R, A>(typePrefix)
    creator.payloadCreator = payloadCreator
    return creator
}

// ── Dispatch extension ───────────────────────────────────────────────────────

/**
 * Convenience extension to dispatch an [AsyncThunkCreator] invocation on a [Store].
 *
 * The thunk is launched on the store's coroutine scope via [ThunkMiddleware].
 */
fun <S, R, A> Store<S>.dispatch(
    thunkCreator: AsyncThunkCreator<R, A>,
    arg: A,
) {
    @Suppress("UNCHECKED_CAST")
    val thunk = thunkCreator(arg) as Thunk<S>
    scope.launch { thunk(this@dispatch) }
}
