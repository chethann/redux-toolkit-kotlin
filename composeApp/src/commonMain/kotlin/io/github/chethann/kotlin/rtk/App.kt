package io.github.chethann.kotlin.rtk

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import io.github.chethann.kotlin.rtk.examples.CombinedStoreExampleScreen
import io.github.chethann.kotlin.rtk.examples.CounterExampleScreen
import io.github.chethann.kotlin.rtk.examples.TodosExampleScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    MaterialTheme {
        var selectedTab by remember { mutableStateOf(0) }
        val tabs = listOf("Counter", "Todos", "Combined")

        Scaffold(
            topBar = {
                Column {
                    TopAppBar(
                        title = { Text("Kotlin RTK Examples") },
                    )
                    TabRow(selectedTabIndex = selectedTab) {
                        tabs.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                text = { Text(title) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(
                modifier =
                    Modifier
                        .padding(padding)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
            ) {
                when (selectedTab) {
                    0 -> CounterExampleScreen()
                    1 -> TodosExampleScreen()
                    2 -> CombinedStoreExampleScreen()
                }
            }
        }
    }
}
