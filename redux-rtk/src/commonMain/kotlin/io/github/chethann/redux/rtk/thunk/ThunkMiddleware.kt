package io.github.chethann.redux.rtk.thunk

import io.github.chethann.redux.rtk.core.Action
import io.github.chethann.redux.rtk.core.Middleware
import io.github.chethann.redux.rtk.core.Store
import kotlinx.coroutines.launch

/**
 * A [Thunk] is a suspending lambda that receives the [Store] and performs
 * async work (network calls, timers, etc.) dispatching actions as needed.
 *
 * Usage:
 * ```kotlin
 * val fetchUsers: Thunk<AppState> = { store ->
 *     store.dispatch(usersSlice.actions.setLoading(true))
 *     val users = api.getUsers()
 *     store.dispatch(usersSlice.actions.setUsers(users))
 * }
 * store.dispatch(fetchUsers)   // <-- ThunkMiddleware intercepts this
 * ```
 */
typealias Thunk<S> = suspend (store: Store<S>) -> Unit

/**
 * Internal action type used to wrap a [Thunk] so it can flow through the
 * normal [Store.dispatch] pipeline.
 */
internal const val THUNK_ACTION_TYPE = "@@redux-rtk/THUNK"

/**
 * Middleware that intercepts [Action]s whose [Action.payload] is a [Thunk].
 *
 * When such an action is dispatched the thunk lambda is launched on the
 * store's [Store.scope] coroutine scope.  Regular (non-thunk) actions are
 * passed through to the next middleware unchanged.
 */
@Suppress("UNCHECKED_CAST")
fun <S> thunkMiddleware(): Middleware<S> =
    { store ->
        { next ->
            { action ->
                if (action.type == THUNK_ACTION_TYPE && action.payload is Function1<*, *>) {
                    val thunk = action.payload as Thunk<S>
                    store.scope.launch { thunk(store) }
                    action
                } else {
                    next(action)
                }
            }
        }
    }

/**
 * Convenience extension to dispatch a [Thunk] directly without constructing an [Action] by hand.
 */
fun <S> Store<S>.dispatch(thunk: Thunk<S>): Action = dispatch(Action(type = THUNK_ACTION_TYPE, payload = thunk))
