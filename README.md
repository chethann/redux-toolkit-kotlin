# Kotlin RTK

**Kotlin RTK** is a Kotlin Multiplatform equivalent of [Redux Toolkit](https://redux-toolkit.js.org/) — the official, opinionated, batteries-included toolset for efficient Redux development, rebuilt idiomatically for Kotlin.

It targets Android, iOS, JVM (Desktop), JavaScript, and WebAssembly from a single `commonMain` codebase.

---

## Why Kotlin RTK?

Redux Toolkit solved the verbosity and boilerplate problem of vanilla Redux. Kotlin RTK does the same for Kotlin Multiplatform:

- **`createSlice`** — define state, reducers, and action creators in one place
- **`createAsyncThunk`** — coroutine-powered async actions with `pending` / `fulfilled` / `rejected` lifecycle
- **`configureStore`** — wire up a store with a single call; `ThunkMiddleware` included by default
- **`StateFlow` integration** — the store exposes a `StateFlow<S>` so Compose's `collectAsState()` just works
- **Middleware pipeline** — plug in custom middleware using the classic `store → next → action` pattern

---

## Project Structure

```
kotlin-rtk/
├── redux-rtk/          # The KMP library — import this in your projects
│   └── src/commonMain/kotlin/io/github/chethann/redux/rtk/
│       ├── core/       # Action, Reducer, Store, Middleware
│       ├── store/      # ReduxStore (StateFlow-backed), configureStore
│       ├── slice/      # createAction, createReducer, createSlice
│       └── thunk/      # ThunkMiddleware, createAsyncThunk
├── composeApp/         # Compose Multiplatform demo app with three example screens
└── iosApp/             # Xcode host project for iOS
```

---

## Quick Start

### 1. Define a Slice

```kotlin
import io.github.chethann.redux.rtk.slice.*

data class CounterState(val value: Int = 0)

data class CounterActions(
    val increment: ActionCreator<Unit>,
    val decrement: ActionCreator<Unit>,
    val incrementBy: ActionCreator<Int>
)

val counterSlice = createSlice(
    name = "counter",
    initialState = CounterState(),
    actionsFactory = { creators ->
        CounterActions(
            increment   = creators["increment"]   as ActionCreator<Unit>,
            decrement   = creators["decrement"]   as ActionCreator<Unit>,
            incrementBy = creators["incrementBy"] as ActionCreator<Int>
        )
    }
) {
    on<Unit>("increment")  { state, _ -> state.copy(value = state.value + 1) }
    on<Unit>("decrement")  { state, _ -> state.copy(value = state.value - 1) }
    on<Int>("incrementBy") { state, action ->
        state.copy(value = state.value + (action.payload as Int))
    }
}
```

### 2. Configure the Store

```kotlin
import io.github.chethann.redux.rtk.store.configureStore

val store = configureStore<CounterState> {
    reducer = counterSlice.reducer
}
```

### 3. Dispatch Actions

```kotlin
store.dispatch(counterSlice.actions.increment(Unit))
store.dispatch(counterSlice.actions.incrementBy(5))

println(store.state.value) // 6
```

### 4. Observe State (Compose)

```kotlin
@Composable
fun CounterScreen() {
    val state by store.stateFlow.collectAsState()
    Text("Count: ${state.value}")
    Button(onClick = { store.dispatch(counterSlice.actions.increment(Unit)) }) {
        Text("+")
    }
}
```

---

## Async Thunks

`createAsyncThunk` wraps a suspending payload creator and automatically dispatches
`pending` / `fulfilled` / `rejected` actions around the coroutine.

```kotlin
import io.github.chethann.redux.rtk.thunk.*

data class UserState(
    val loading: Boolean = false,
    val user: User? = null,
    val error: String? = null
)

// 1. Create the thunk
val fetchUser = createAsyncThunk<User, String>("users/fetchById") { id, _ ->
    api.getUser(id)   // suspend fun
}

// 2. React in a slice
val usersSlice = createSlice("users", UserState()) {
    extraReducers {
        addCase(fetchUser.pending)   { state, _ -> state.copy(loading = true, error = null) }
        addCase(fetchUser.fulfilled) { state, action ->
            state.copy(loading = false, user = action.payload as User)
        }
        addCase(fetchUser.rejected)  { state, action ->
            state.copy(loading = false, error = action.payload?.toString())
        }
    }
}

// 3. Dispatch
store.dispatch(fetchUser, "user-42")
```

---

## Combined Store (multiple slices)

```kotlin
import io.github.chethann.redux.rtk.store.configureStore
import io.github.chethann.redux.rtk.core.Reducer

val store = configureStore(
    reducers = mapOf(
        "counter" to counterSlice.reducer as Reducer<Any?>,
        "users"   to usersSlice.reducer   as Reducer<Any?>
    )
)

val counterState = store.state["counter"] as CounterState
val usersState   = store.state["users"]   as UserState
```

---

## Custom Middleware

```kotlin
import io.github.chethann.redux.rtk.core.Middleware

fun <S> loggingMiddleware(): Middleware<S> = { store ->
    { next ->
        { action ->
            println("[dispatch] ${action.type} payload=${action.payload}")
            val result = next(action)
            println("[next state] ${store.state}")
            result
        }
    }
}

val store = configureStore<AppState> {
    reducer = rootReducer
    middleware = { default -> default + loggingMiddleware() }
}
```

---

## API Reference

### Core

| Symbol | Description |
|---|---|
| `Action` | Data class with `type: String`, `payload: Any?`, `error: Boolean`, `meta` |
| `Reducer<S>` | Typealias `(S, Action) -> S` |
| `Store<S>` | Interface: `state`, `stateFlow`, `dispatch`, `select`, `subscribe`, `scope` |
| `Middleware<S>` | Typealias `(Store<S>) -> (next) -> (Action) -> Action` |
| `combineReducers()` | Combines a `Map<String, Reducer<Any?>>` into a single root reducer |

### Slice & Actions

| Symbol | Description |
|---|---|
| `createAction<P>(type)` | Creates an `ActionCreator<P>` with a fixed type string |
| `createReducer(initial) { }` | Builder DSL: `addCase`, `addMatcher`, `addDefaultCase` |
| `createSlice(name, initial) { }` | Combines state + reducers + action creators in one unit |
| `SliceBuilder.on<P>(name) { }` | Registers a case reducer; auto-generates `"<slice>/<name>"` action creator |
| `SliceBuilder.extraReducers { }` | React to actions from other slices or async thunks |

### Async

| Symbol | Description |
|---|---|
| `createAsyncThunk<R, A>(prefix) { }` | Returns `AsyncThunkCreator` with `.pending`, `.fulfilled`, `.rejected` creators |
| `Store.dispatch(thunkCreator, arg)` | Launches the thunk on the store's coroutine scope |
| `Thunk<S>` | Typealias `suspend (Store<S>) -> Unit` — dispatch directly via `Store.dispatch(thunk)` |
| `ThunkApi` | Passed to the payload creator: `.dispatch()`, `.getState()`, `.rejectWithValue()` |

### Store Setup

| Symbol | Description |
|---|---|
| `configureStore<S> { }` | Single-reducer store; includes `ThunkMiddleware` by default |
| `configureStore(reducers = mapOf(...))` | Multi-slice store from a reducer map |
| `StoreConfig.middleware` | Lambda `(default) -> List<Middleware<S>>` to add/replace middleware |
| `StoreConfig.preloadedState` | Hydrate from a saved snapshot |
| `StoreConfig.scope` | Provide a custom `CoroutineScope` for async thunks |

---

## Example App

The `composeApp` module contains three live example screens:

| Screen | What it shows |
|---|---|
| **Counter** | `createSlice` + typed action creators + `StateFlow.collectAsState()` |
| **Todos** | `createAsyncThunk` with simulated network delay, loading/error states |
| **Combined Store** | Two independent slices managed by a single `configureStore` call |

### Run the Desktop demo

```shell
./gradlew :composeApp:run
```

### Run the Android demo

```shell
./gradlew :composeApp:assembleDebug
```

### Run the tests

```shell
./gradlew :redux-rtk:jvmTest
```

---

## Targets

| Platform | Status |
|---|---|
| Android | Supported |
| iOS (arm64 + simulatorArm64) | Supported |
| JVM (Desktop) | Supported |
| JavaScript (browser) | Supported |
| WebAssembly (wasmJs) | Supported |

---

## Comparison with JS Redux Toolkit

| JS Redux Toolkit | Kotlin RTK |
|---|---|
| `configureStore` | `configureStore { }` |
| `createSlice` | `createSlice(name, initial, actionsFactory) { }` |
| `createAction` | `createAction<P>(type)` |
| `createReducer` (builder) | `createReducer(initial) { addCase … }` |
| `createAsyncThunk` | `createAsyncThunk<R, A>(prefix) { }` |
| Immer "mutative" reducers | Pure `data class copy()` — immutable by default |
| React hooks | `StateFlow` + `collectAsState()` in Compose |
| `dispatch(thunk)` | `store.dispatch(thunk)` / `store.dispatch(creator, arg)` |
| `createSelector` (Reselect) | `store.select { }` → `Flow<T>` with `distinctUntilChanged()` |

---

## License

Apache 2.0
