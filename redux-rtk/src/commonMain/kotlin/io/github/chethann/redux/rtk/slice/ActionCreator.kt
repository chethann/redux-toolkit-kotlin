package io.github.chethann.redux.rtk.slice

import io.github.chethann.redux.rtk.core.Action

/**
 * A typed action creator.
 *
 * Calling an [ActionCreator] with a payload produces an [Action] whose [type]
 * is fixed at creation time.  The [type] string also serves as a key for
 * reducer case matching.
 *
 * ```kotlin
 * val increment = createAction<Int>("counter/increment")
 * val action = increment(5)  // Action(type="counter/increment", payload=5)
 * ```
 */
class ActionCreator<P>(
    val type: String,
) {
    /** Creates an [Action] with this creator's [type] and the given [payload]. */
    operator fun invoke(payload: P): Action = Action(type = type, payload = payload)

    override fun toString(): String = type
}

/**
 * Creates a typed action creator with payload type [P].
 *
 * For a no-payload action use `createAction<Unit>("type")` and invoke as `creator(Unit)`.
 *
 * ```kotlin
 * val increment   = createAction<Unit>("counter/increment")
 * val incrementBy = createAction<Int>("counter/incrementBy")
 * store.dispatch(increment(Unit))
 * store.dispatch(incrementBy(5))
 * ```
 */
inline fun <reified P> createAction(type: String): ActionCreator<P> = ActionCreator(type)
