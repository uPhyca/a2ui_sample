package com.uphyca.a2uisample

import android.os.Bundle
import androidx.a2ui.model.processor.A2uiSurfaceModel
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.a2ui.A2uiSurface
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {

    private val viewModel: SampleViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = dynamicLightColorScheme(LocalContext.current)) {
                SampleScreen(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SampleScreen(viewModel: SampleViewModel) {
    val state by viewModel.state.collectAsState()
    val surfaces by viewModel.surfaces.collectAsState()
    val scenario = state.scenario

    BackHandler(enabled = scenario != null, onBack = viewModel::close)

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(scenario?.title ?: "A2UI Sample") },
                actions = {
                    if (scenario != null) {
                        TextButton(onClick = { viewModel.start(scenario) }) { Text("やり直す") }
                        TextButton(onClick = viewModel::close) { Text("一覧") }
                    }
                },
            )
        },
    ) { padding ->
        if (scenario == null) {
            ScenarioList(viewModel.scenarios, onSelect = viewModel::start, modifier = Modifier.padding(padding))
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                // 上半分: A2UI のサーフェス
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (surface in surfaces) {
                        // A2UI のサーフェスを描画する。高さに上限を置くのは、サーフェス内の
                        // スクロールするリストを、縦スクロールする親の中に置けるようにするため
                        A2uiSurface(
                            surfaceModel = surface,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 2000.dp),
                        )
                    }
                }
                if (state.isReceiving) LinearProgressIndicator(Modifier.fillMaxWidth()) else HorizontalDivider()
                // 下半分: エージェントとのやりとりの記録
                MessageLog(state.log, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ScenarioList(scenarios: List<Scenario>, onSelect: (Scenario) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "アプリ内のエージェント役が、台本どおりに A2UI のメッセージを返します。サーバーも AI も使いません。",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        items(scenarios, key = { it.id }) { scenario ->
            Card(onClick = { onSelect(scenario) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(scenario.title, style = MaterialTheme.typography.titleMedium)
                    Text(scenario.description, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun MessageLog(log: List<LogItem>, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()

    // 新しい行が増えたら末尾へスクロールする
    LaunchedEffect(log.size) {
        if (log.isNotEmpty()) listState.animateScrollToItem(log.lastIndex)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(log, key = { it.key }) { item ->
            when (item) {
                is LogItem.Received -> JsonRow("← ${item.kind}", item.json, MaterialTheme.colorScheme.primary)
                is LogItem.Sent -> JsonRow("→ ${item.summary}", item.json, MaterialTheme.colorScheme.tertiary)
                is LogItem.Note -> Text(
                    text = item.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 記録の 1 行。タップすると JSON を開閉する。 */
@Composable
private fun JsonRow(label: String, json: String?, color: androidx.compose.ui.graphics.Color) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clickable(enabled = json != null) { expanded = !expanded }.padding(vertical = 4.dp),
    ) {
        val mark = if (json == null) "" else if (expanded) " ▼" else " ▶"
        Text(label + mark, style = MaterialTheme.typography.labelLarge, color = color)
        if (expanded && json != null) {
            Text(
                text = json,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            )
        }
    }
}
