package io.github.chethann.redux.rtk.core

/**
 * Redux middleware.
 *
 * Middleware provides a third-party extension point between dispatching an action
 * and the moment it reaches the reducer.  The signature mirrors the classic
 * "curried" JS middleware pattern:
 *
 *   `store -> next -> action -> action`
 *
 * Each layer receives the [Store], a [next] dispatcher (the next middleware or
 * the base reducer dispatch), and the [Action] being dispatched.  It must
 * eventually call `next(action)` (possibly with a different action) or swallow
 * the action entirely.
 *
 * The return value is the [Action] that was ultimately dispatched (after all
 * further middleware processed it).
 */
typealias Middleware<S> = (store: Store<S>) -> (next: (Action) -> Action) -> (action: Action) -> Action

/**
 * Composes a list of [Middleware] around a base [dispatch] function.
 *
 * The first middleware in the list is the outermost (called first on dispatch);
 * the last middleware wraps the raw [dispatch].
 */
internal fun <S> applyMiddleware(
    store: Store<S>,
    middlewareList: List<Middleware<S>>,
    baseDispatch: (Action) -> Action,
): (Action) -> Action {
    // Build the chain right-to-left so the first middleware is outermost.
    return middlewareList.foldRight(baseDispatch) { middleware, next ->
        middleware(store)(next)
    }
}
