package io.github.chethann.kotlin.rtk.examples

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chethann.redux.rtk.thunk.dispatch
import kotlinx.coroutines.flow.map

// ─────────────────────────────────────────────────────────────────────────────
// Counter Example — demonstrates createSlice with typed actions
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun CounterExampleScreen() {
    val store = remember { createCounterStore() }
    val state by store.stateFlow.collectAsState()

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTitle("Counter — createSlice")

        Text(
            text = "${state.value}",
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { store.dispatch(counterSlice.actions.decrement(Unit)) }) {
                Text("−")
            }
            Button(onClick = { store.dispatch(counterSlice.actions.increment(Unit)) }) {
                Text("+")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { store.dispatch(counterSlice.actions.incrementBy(5)) }) {
                Text("+5")
            }
            OutlinedButton(onClick = { store.dispatch(counterSlice.actions.incrementBy(10)) }) {
                Text("+10")
            }
            OutlinedButton(onClick = { store.dispatch(counterSlice.actions.reset(Unit)) }) {
                Text("Reset")
            }
        }

        InfoCard(
            "How it works",
            "createSlice generates typed ActionCreators (counter/increment, counter/decrement, …) " +
                "and a reducer automatically.  The store uses StateFlow so collectAsState() drives recomposition.",
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Todos Example — demonstrates createAsyncThunk + extraReducers
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun TodosExampleScreen() {
    val store = remember { createTodosStore() }
    val state by store.stateFlow.collectAsState()
    var newTodoText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionTitle("Todos — createAsyncThunk")

        // Fetch from server button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { store.dispatch(fetchTodosFromServer, Unit) },
                enabled = !state.loading,
            ) {
                if (state.loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Fetch from server")
                }
            }

            if (state.items.any { it.completed }) {
                TextButton(onClick = { store.dispatch(todosSlice.actions.clearCompleted(Unit)) }) {
                    Text("Clear completed")
                }
            }
        }

        state.error?.let { err ->
            Text("Error: $err", color = MaterialTheme.colorScheme.error)
        }

        // Add new todo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = newTodoText,
                onValueChange = { newTodoText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("New todo…") },
                singleLine = true,
            )
            Button(
                onClick = {
                    if (newTodoText.isNotBlank()) {
                        store.dispatch(todosSlice.actions.addTodo(newTodoText.trim()))
                        newTodoText = ""
                    }
                },
            ) {
                Text("Add")
            }
        }

        // Todo list
        if (state.items.isEmpty() && !state.loading) {
            Text(
                "No todos yet. Tap 'Fetch from server' or add your own.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.items.forEach { item ->
            TodoRow(
                item = item,
                onToggle = { store.dispatch(todosSlice.actions.toggleTodo(item.id)) },
                onRemove = { store.dispatch(todosSlice.actions.removeTodo(item.id)) },
            )
        }

        InfoCard(
            "How it works",
            "createAsyncThunk dispatches 'todos/fetchFromServer/pending', then " +
                "'todos/fetchFromServer/fulfilled' (or rejected) automatically.  " +
                "The slice reacts via extraReducers to update the loading flag and items.",
        )
    }
}

@Composable
private fun TodoRow(
    item: TodoItem,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = item.completed, onCheckedChange = { onToggle() })
            Text(
                text = item.text,
                modifier = Modifier.weight(1f),
                style =
                    if (item.completed) {
                        MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        )
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
            )
            TextButton(onClick = onRemove) {
                Text("✕", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Combined-store Example — demonstrates configureStore with multiple slices
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun CombinedStoreExampleScreen() {
    @Suppress("UNCHECKED_CAST")
    val store =
        remember {
            io.github.chethann.redux.rtk.store.configureStore(
                reducers =
                    mapOf(
                        "counter" to counterSlice.reducer as io.github.chethann.redux.rtk.core.Reducer<Any?>,
                        "todos" to todosSlice.reducer as io.github.chethann.redux.rtk.core.Reducer<Any?>,
                    ),
            )
        }
    val rootState by store.stateFlow.collectAsState()

    val counterState = rootState["counter"] as? CounterState ?: CounterState()
    val todoState = rootState["todos"] as? TodoState ?: TodoState()

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionTitle("Combined Store — multiple slices")

        // Counter sub-section
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Counter slice: ${counterState.value}", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { store.dispatch(counterSlice.actions.decrement(Unit)) }) { Text("−") }
                    OutlinedButton(onClick = { store.dispatch(counterSlice.actions.increment(Unit)) }) { Text("+") }
                    OutlinedButton(onClick = { store.dispatch(counterSlice.actions.reset(Unit)) }) { Text("Reset") }
                }
            }
        }

        // Todos sub-section
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Todos slice: ${todoState.items.size} items " +
                        "(${todoState.items.count { it.completed }} completed)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        store.dispatch(todosSlice.actions.addTodo("Task ${todoState.nextId}"))
                    }) {
                        Text("Add task")
                    }
                    if (todoState.items.isNotEmpty()) {
                        OutlinedButton(onClick = {
                            val first = todoState.items.first()
                            store.dispatch(todosSlice.actions.toggleTodo(first.id))
                        }) {
                            Text("Toggle first")
                        }
                    }
                }
            }
        }

        InfoCard(
            "How it works",
            "configureStore(reducers = mapOf(...)) calls each slice reducer with its own " +
                "sub-state.  A single store holds the entire application state tree.  Each slice " +
                "only receives and updates its own portion of the state.",
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Shared helpers
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun InfoCard(
    title: String,
    body: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall)
        }
    }
}
