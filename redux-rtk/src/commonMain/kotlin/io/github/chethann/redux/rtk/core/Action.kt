package io.github.chethann.redux.rtk.core

/**
 * Base interface for all Redux actions.
 *
 * Every action must have a [type] string that uniquely identifies it (e.g. "counter/increment").
 * The optional [payload] carries additional data needed by the reducer.
 * The optional [error] flag (set to true when the action represents an error condition)
 * and [meta] map are modelled after the Flux Standard Action convention.
 */
data class Action(
    val type: String,
    val payload: Any? = null,
    val error: Boolean = false,
    val meta: Map<String, Any?> = emptyMap(),
)
