package io.github.chethann.kotlin.rtk.examples

import io.github.chethann.redux.rtk.core.Store
import io.github.chethann.redux.rtk.slice.ActionCreator
import io.github.chethann.redux.rtk.slice.createSlice
import io.github.chethann.redux.rtk.store.configureStore
import io.github.chethann.redux.rtk.thunk.ThunkApi
import io.github.chethann.redux.rtk.thunk.createAsyncThunk
import io.github.chethann.redux.rtk.thunk.dispatch
import kotlinx.coroutines.delay

// ── Domain model ──────────────────────────────────────────────────────────────

data class TodoItem(
    val id: Int,
    val text: String,
    val completed: Boolean = false,
)

// ── State ─────────────────────────────────────────────────────────────────────

data class TodoState(
    val items: List<TodoItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val nextId: Int = 1,
)

// ── Typed actions ─────────────────────────────────────────────────────────────

data class TodoActions(
    val addTodo: ActionCreator<String>,
    val toggleTodo: ActionCreator<Int>,
    val removeTodo: ActionCreator<Int>,
    val clearCompleted: ActionCreator<Unit>,
)

// ── Async thunk — simulates a network fetch ───────────────────────────────────

val fetchTodosFromServer =
    createAsyncThunk<List<TodoItem>, Unit>(
        typePrefix = "todos/fetchFromServer",
    ) { _, _: ThunkApi ->
        // Simulate network delay
        delay(800)
        listOf(
            TodoItem(id = 100, text = "Buy groceries"),
            TodoItem(id = 101, text = "Walk the dog"),
            TodoItem(id = 102, text = "Read a book", completed = true),
        )
    }

// ── Slice ─────────────────────────────────────────────────────────────────────

val todosSlice =
    createSlice(
        name = "todos",
        initialState = TodoState(),
        actionsFactory = { creators ->
            TodoActions(
                addTodo = creators["addTodo"] as ActionCreator<String>,
                toggleTodo = creators["toggleTodo"] as ActionCreator<Int>,
                removeTodo = creators["removeTodo"] as ActionCreator<Int>,
                clearCompleted = creators["clearCompleted"] as ActionCreator<Unit>,
            )
        },
    ) {
        on<String>("addTodo") { state, action ->
            val text = action.payload as String
            state.copy(
                items = state.items + TodoItem(id = state.nextId, text = text),
                nextId = state.nextId + 1,
            )
        }
        on<Int>("toggleTodo") { state, action ->
            val id = action.payload as Int
            state.copy(items = state.items.map { if (it.id == id) it.copy(completed = !it.completed) else it })
        }
        on<Int>("removeTodo") { state, action ->
            val id = action.payload as Int
            state.copy(items = state.items.filter { it.id != id })
        }
        on<Unit>("clearCompleted") { state, _ ->
            state.copy(items = state.items.filter { !it.completed })
        }

        // React to async thunk lifecycle
        extraReducers {
            addCase(fetchTodosFromServer.pending) { state, _ -> state.copy(loading = true, error = null) }
            addCase(fetchTodosFromServer.fulfilled) { state, action ->
                @Suppress("UNCHECKED_CAST")
                val fetched = action.payload as List<TodoItem>
                state.copy(loading = false, items = fetched, nextId = (fetched.maxOfOrNull { it.id } ?: 0) + 1)
            }
            addCase(fetchTodosFromServer.rejected) { state, action ->
                state.copy(loading = false, error = action.payload?.toString() ?: "Unknown error")
            }
        }
    }

// ── Store ─────────────────────────────────────────────────────────────────────

fun createTodosStore(): Store<TodoState> = configureStore { reducer = todosSlice.reducer }
