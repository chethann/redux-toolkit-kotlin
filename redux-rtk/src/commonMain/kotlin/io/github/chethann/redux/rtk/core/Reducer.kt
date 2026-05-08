package io.github.chethann.redux.rtk.core

/**
 * A pure function (State, Action) -> State.
 *
 * Given the current state and an action, it returns the next state.
 * Reducers must never mutate the state directly; always return a new object.
 */
typealias Reducer<S> = (state: S, action: Action) -> S

/**
 * Combines multiple named slice reducers into a single root reducer.
 *
 * The combined state is represented as a [Map<String, Any?>].  Each key corresponds
 * to a slice name and each value is the slice's state.
 *
 * @param reducers A map of slice name → slice reducer.
 */
fun combineReducers(reducers: Map<String, Reducer<Any?>>): Reducer<Map<String, Any?>> =
    { state, action ->
        reducers.entries.fold(state) { acc, (key, reducer) ->
            val sliceState = acc[key]
            val newSliceState = reducer(sliceState, action)
            if (newSliceState !== sliceState) acc + (key to newSliceState) else acc
        }
    }
