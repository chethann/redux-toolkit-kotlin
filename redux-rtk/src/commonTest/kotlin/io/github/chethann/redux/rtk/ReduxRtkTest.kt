package io.github.chethann.redux.rtk

import io.github.chethann.redux.rtk.core.Action
import io.github.chethann.redux.rtk.slice.ActionCreator
import io.github.chethann.redux.rtk.slice.createAction
import io.github.chethann.redux.rtk.slice.createReducer
import io.github.chethann.redux.rtk.slice.createSlice
import io.github.chethann.redux.rtk.store.configureStore
import io.github.chethann.redux.rtk.thunk.createAsyncThunk
import io.github.chethann.redux.rtk.thunk.dispatch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

// ── Shared test state ────────────────────────────────────────────────────────

data class CounterState(
    val value: Int = 0,
)

data class TodoItem(
    val id: Int,
    val text: String,
    val completed: Boolean = false,
)

data class TodoState(
    val items: List<TodoItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

// ── createAction tests ───────────────────────────────────────────────────────

class CreateActionTest {
    @Test
    fun `createAction produces ActionCreator with correct type`() {
        val increment = createAction<Unit>("counter/increment")
        assertEquals("counter/increment", increment.type)
    }

    @Test
    fun `invoking ActionCreator creates Action with payload`() {
        val incrementBy = createAction<Int>("counter/incrementBy")
        val action = incrementBy(5)
        assertEquals("counter/incrementBy", action.type)
        assertEquals(5, action.payload)
    }

    @Test
    fun `no-payload createAction produces Unit payload action`() {
        val reset = createAction<Unit>("counter/reset")
        val action = reset(Unit)
        assertEquals("counter/reset", action.type)
        assertEquals(Unit, action.payload)
    }
}

// ── createReducer tests ──────────────────────────────────────────────────────

class CreateReducerTest {
    private val increment = createAction<Unit>("counter/increment")
    private val decrement = createAction<Unit>("counter/decrement")
    private val incrementBy = createAction<Int>("counter/incrementBy")

    private val reducer =
        createReducer(CounterState()) {
            addCase(increment) { state, _ -> state.copy(value = state.value + 1) }
            addCase(decrement) { state, _ -> state.copy(value = state.value - 1) }
            addCase(incrementBy) { state, action -> state.copy(value = state.value + (action.payload as Int)) }
            addDefaultCase { state, _ -> state }
        }

    @Test
    fun `handles increment action`() {
        val next = reducer(CounterState(0), increment(Unit))
        assertEquals(1, next.value)
    }

    @Test
    fun `handles decrement action`() {
        val next = reducer(CounterState(5), decrement(Unit))
        assertEquals(4, next.value)
    }

    @Test
    fun `handles incrementBy action`() {
        val next = reducer(CounterState(0), incrementBy(10))
        assertEquals(10, next.value)
    }

    @Test
    fun `returns current state for unknown action`() {
        val state = CounterState(42)
        val next = reducer(state, Action("unknown/action"))
        assertEquals(state, next)
    }

    @Test
    fun `addMatcher matches multiple actions`() {
        val matchReducer =
            createReducer(CounterState()) {
                addMatcher({ it.type.startsWith("counter/") }) { state, _ ->
                    state.copy(value = state.value + 100)
                }
            }
        val next = matchReducer(CounterState(0), increment(Unit))
        assertEquals(100, next.value)
    }
}

// ── createSlice tests ────────────────────────────────────────────────────────

class CreateSliceTest {
    data class CounterActions(
        val increment: ActionCreator<Unit>,
        val decrement: ActionCreator<Unit>,
        val incrementBy: ActionCreator<Int>,
    )

    private val counterSlice =
        createSlice(
            name = "counter",
            initialState = CounterState(),
            actionsFactory = { creators ->
                CounterActions(
                    increment = creators["increment"] as ActionCreator<Unit>,
                    decrement = creators["decrement"] as ActionCreator<Unit>,
                    incrementBy = creators["incrementBy"] as ActionCreator<Int>,
                )
            },
        ) {
            on<Unit>("increment") { state, _ -> state.copy(value = state.value + 1) }
            on<Unit>("decrement") { state, _ -> state.copy(value = state.value - 1) }
            on<Int>("incrementBy") { state, action -> state.copy(value = state.value + (action.payload as Int)) }
        }

    @Test
    fun `slice has correct name`() {
        assertEquals("counter", counterSlice.name)
    }

    @Test
    fun `action types are namespaced`() {
        assertEquals("counter/increment", counterSlice.actions.increment.type)
        assertEquals("counter/decrement", counterSlice.actions.decrement.type)
        assertEquals("counter/incrementBy", counterSlice.actions.incrementBy.type)
    }

    @Test
    fun `reducer handles slice actions`() {
        var state = counterSlice.getInitialState()
        state = counterSlice.reducer(state, counterSlice.actions.increment(Unit))
        assertEquals(1, state.value)
        state = counterSlice.reducer(state, counterSlice.actions.incrementBy(9))
        assertEquals(10, state.value)
        state = counterSlice.reducer(state, counterSlice.actions.decrement(Unit))
        assertEquals(9, state.value)
    }

    @Test
    fun `getInitialState returns initial state`() {
        assertEquals(CounterState(0), counterSlice.getInitialState())
    }
}

// ── configureStore tests ─────────────────────────────────────────────────────

class ConfigureStoreTest {
    private val counterSlice =
        createSlice("counter", CounterState()) {
            on<Unit>("increment") { state, _ -> state.copy(value = state.value + 1) }
            on<Unit>("decrement") { state, _ -> state.copy(value = state.value - 1) }
        }

    @Test
    fun `store initial state comes from reducer`() {
        val store = configureStore<CounterState> { reducer = counterSlice.reducer }
        assertEquals(0, store.state.value)
    }

    @Test
    fun `dispatch updates state`() {
        val store = configureStore<CounterState> { reducer = counterSlice.reducer }
        @Suppress("UNCHECKED_CAST")
        store.dispatch((counterSlice.actions["increment"]!! as ActionCreator<Unit>)(Unit))
        assertEquals(1, store.state.value)
    }

    @Test
    fun `subscribe listener is called on state change`() {
        val store = configureStore<CounterState> { reducer = counterSlice.reducer }
        val states = mutableListOf<CounterState>()

        @Suppress("UNCHECKED_CAST")
        val incAction = counterSlice.actions["increment"]!! as ActionCreator<Unit>
        val unsubscribe = store.subscribe { states.add(it) }
        store.dispatch(incAction(Unit))
        store.dispatch(incAction(Unit))
        unsubscribe()
        store.dispatch(incAction(Unit))
        assertEquals(2, states.size) // unsubscribed before 3rd dispatch
    }

    @Test
    fun `preloadedState overrides reducer initial state`() {
        val store =
            configureStore<CounterState> {
                reducer = counterSlice.reducer
                preloadedState = CounterState(99)
            }
        assertEquals(99, store.state.value)
    }

    @Test
    fun `combined store with slice reducers map`() {
        val todoSlice =
            createSlice("todos", TodoState()) {
                on<TodoItem>("addTodo") { state, action ->
                    state.copy(items = state.items + (action.payload as TodoItem))
                }
            }

        @Suppress("UNCHECKED_CAST")
        val store =
            configureStore(
                reducers =
                    mapOf(
                        "counter" to counterSlice.reducer as io.github.chethann.redux.rtk.core.Reducer<Any?>,
                        "todos" to todoSlice.reducer as io.github.chethann.redux.rtk.core.Reducer<Any?>,
                    ),
            )

        assertNotNull(store.state["counter"])
        assertNotNull(store.state["todos"])
    }
}

// ── createAsyncThunk tests ───────────────────────────────────────────────────

@OptIn(ExperimentalCoroutinesApi::class)
class CreateAsyncThunkTest {
    @Test
    fun `dispatches pending then fulfilled on success`() =
        runTest {
            val testDispatcher = StandardTestDispatcher(testScheduler)
            val testScope = TestScope(testDispatcher)

            data class UserState(
                val loading: Boolean = false,
                val userId: String? = null,
                val error: Boolean = false,
            )

            val fetchUser =
                createAsyncThunk<String, String>("users/fetchById") { id, _ ->
                    "user-$id" // Simulated result (no real network call)
                }

            val userSlice =
                createSlice("users", UserState()) {
                    extraReducers {
                        addCase(fetchUser.pending) { state, _ -> state.copy(loading = true) }
                        addCase(fetchUser.fulfilled) { state, action ->
                            state.copy(loading = false, userId = action.payload as String)
                        }
                        addCase(fetchUser.rejected) { state, _ -> state.copy(loading = false, error = true) }
                    }
                }

            val store =
                configureStore<UserState> {
                    reducer = userSlice.reducer
                    scope = testScope
                }

            store.dispatch(fetchUser, "42")
            testScheduler.advanceUntilIdle()

            assertEquals(false, store.state.loading)
            assertEquals("user-42", store.state.userId)
            assertEquals(false, store.state.error)
        }

    @Test
    fun `dispatches pending then rejected on failure`() =
        runTest {
            val testDispatcher = StandardTestDispatcher(testScheduler)
            val testScope = TestScope(testDispatcher)

            data class UserState(
                val loading: Boolean = false,
                val error: Boolean = false,
            )

            val fetchUser =
                createAsyncThunk<String, String>("users/fetchFail") { _, _ ->
                    throw RuntimeException("Network error")
                }

            val userSlice =
                createSlice("users", UserState()) {
                    extraReducers {
                        addCase(fetchUser.pending) { state, _ -> state.copy(loading = true) }
                        addCase(fetchUser.rejected) { state, _ -> state.copy(loading = false, error = true) }
                    }
                }

            val store =
                configureStore<UserState> {
                    reducer = userSlice.reducer
                    scope = testScope
                }

            store.dispatch(fetchUser, "bad-id")
            testScheduler.advanceUntilIdle()

            assertTrue(store.state.error)
            assertEquals(false, store.state.loading)
        }
}
