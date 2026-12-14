package com.uphyca.a2uisample

import android.app.Application
import androidx.a2ui.compose.runtime.A2uiMessageParser
import androidx.a2ui.compose.ui.A2uiMessageProcessor
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.model.processor.A2uiSurfaceModel
import androidx.a2ui.model.processor.processInput
import androidx.a2ui.model.protocol.A2uiClientErrorMessage
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.a2ui.model.protocol.A2uiDeleteSurfaceMessage
import androidx.a2ui.model.protocol.A2uiUpdateDataModelMessage
import androidx.compose.material3.a2ui.catalog.MaterialA2uiBasicCatalogV1Defaults
import androidx.compose.material3.a2ui.catalog.materialA2uiBasicCatalogV1
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

/** やりとりの記録の 1 行。 */
sealed interface LogItem {
    val key: Long

    /** エージェントから届いた A2UI のメッセージ。 */
    data class Received(override val key: Long, val kind: String, val json: String) : LogItem

    /** エージェントへ送ったもの（ユーザーの発言、または A2UI の action）。 */
    data class Sent(override val key: Long, val summary: String, val json: String?) : LogItem

    /** エージェントを通らない、端末内で起きたことの記録。 */
    data class Note(override val key: Long, val text: String, val isError: Boolean = false) : LogItem
}

data class SampleUiState(
    /** 実行中のシナリオ。null なら一覧を表示する。 */
    val scenario: Scenario? = null,
    val log: List<LogItem> = emptyList(),
    /** エージェントの応答が届いている途中かどうか。 */
    val isReceiving: Boolean = false,
)

class SampleViewModel(application: Application) : AndroidViewModel(application) {

    // エージェント役。LLM につなぐ場合は、ここを別の A2uiAgent の実装に差し替える
    private val scriptedAgent = ScriptedAgent(application.assets)
    private val agent: A2uiAgent = scriptedAgent

    val scenarios: List<Scenario> = scriptedAgent.scenarios

    // Basic Catalog の Material 3 実装。画像・動画・音声の描画はアプリ側から渡す
    private val basicCatalog = materialA2uiBasicCatalogV1(
        image = MaterialA2uiBasicCatalogV1Defaults.image(CoilImageRenderer),
        video = MaterialA2uiBasicCatalogV1Defaults.video(UnsupportedVideoRenderer),
        audioPlayer = MaterialA2uiBasicCatalogV1Defaults.audioPlayer(UnsupportedAudioPlayerRenderer),
        functions = A2uiBasicCatalogV1.Functions(application),
    )

    // Basic Catalog に、端末内で乱数を作る独自の関数 randomInt を足したカタログ
    private val sampleCatalog = sampleCatalog(
        basic = basicCatalog,
        extraFunctions = listOf(RandomIntFunction(::writeDataModel)),
    )

    // A2UI のメッセージを受け取り、サーフェスの状態を管理する
    private val processor = A2uiMessageProcessor(
        catalogs = listOf(sampleCatalog, basicCatalog),
        interceptors = listOf(SurfaceIdInterceptor),
    )
    private val parser = A2uiMessageParser()

    /** 表示中のサーフェス。A2uiSurface に渡して描画する。 */
    val surfaces: StateFlow<List<A2uiSurfaceModel>> = processor.activeSurfaces

    private val _state = MutableStateFlow(SampleUiState())
    val state: StateFlow<SampleUiState> = _state.asStateFlow()

    private val nextKey = AtomicLong()
    private var agentJob: Job? = null

    init {
        // キューに入ったメッセージを処理するループ。動かしておかないと画面に反映されない
        viewModelScope.launch(Dispatchers.Default) { processor.collectMessages() }
        // レンダラからエージェントへ送るべきメッセージ（ユーザー操作とエラー）
        viewModelScope.launch {
            processor.outboundEvents.collect { message ->
                when (message) {
                    is A2uiClientEventMessage -> onEvent(message)
                    is A2uiClientErrorMessage -> onRendererError(message)
                }
            }
        }
    }

    /** シナリオを最初から実行する。 */
    fun start(scenario: Scenario) {
        reset()
        _state.value = SampleUiState(scenario = scenario)
        addItem { LogItem.Sent(it, "発言「${scenario.prompt}」", json = null) }
        send(AgentInput.Text(scenario.prompt))
    }

    /** シナリオの一覧に戻る。 */
    fun close() {
        reset()
        _state.value = SampleUiState()
    }

    private fun reset() {
        agentJob?.cancel()
        // 同じ surfaceId で作り直せるように、表示中のサーフェスを消しておく
        for (surface in surfaces.value) {
            processor.processMessage(A2uiDeleteSurfaceMessage(surface.id))
        }
    }

    /** ボタンの押下など、サーフェス上の操作をエージェントへ送る。 */
    private fun onEvent(event: A2uiClientEventMessage) {
        val message = event.toJson()
        // createSurface で sendDataModel が有効なら、データモデルが付いてくる
        val dataModel = event.clientDataModel?.toPayloadMap()?.let { toJson(it) as JSONObject }
        val shown = JSONObject(message.toString())
        if (dataModel != null) shown.put("metadata", dataModel)
        addItem { LogItem.Sent(it, "action「${event.type}」", shown.pretty()) }
        send(AgentInput.Action(message, dataModel))
    }

    private fun onRendererError(error: A2uiClientErrorMessage) {
        addItem { LogItem.Note(it, "レンダラのエラー: ${error.code} ${error.message}", isError = true) }
    }

    private fun send(input: AgentInput) {
        agentJob?.cancel()
        _state.update { it.copy(isReceiving = true) }
        // 応答がすぐ終わる場合でも finally で自分のジョブと比べられるように、agentJob に入れてから開始する
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                var count = 0
                agent.respond(input).collect { message ->
                    count++
                    addItem { LogItem.Received(it, kindOf(message), JSONObject(message).pretty()) }
                    // JSON を解析して処理キューに入れる。不正な JSON は outboundEvents にエラーとして出る
                    processor.processInput(parser, message)
                }
                if (count == 0) addItem { LogItem.Note(it, "エージェントからの応答はありません（台本にない入力）") }
            } finally {
                // 途中で次の入力に切り替わった場合は、新しいほうの受信が続いている
                if (agentJob === coroutineContext[Job]) _state.update { it.copy(isReceiving = false) }
            }
        }
        agentJob = job
        job.start()
    }

    /** 端末内の関数の結果をデータモデルに書き込む。エージェントから updateDataModel が届いたのと同じ扱いになる。 */
    private fun writeDataModel(surfaceId: String, path: String, value: Any) {
        processor.processMessage(A2uiUpdateDataModelMessage(surfaceId = surfaceId, path = path, value = value))
        addItem { LogItem.Note(it, "端末内の関数 randomInt: $path に \"$value\" を書き込み（エージェントへの送信なし）") }
    }

    /** メッセージの種類（createSurface など）。version 以外のキーの名前。 */
    private fun kindOf(message: String): String =
        runCatching { JSONObject(message).keys().asSequence().firstOrNull { it != "version" } }
            .getOrNull() ?: "不明なメッセージ"

    private fun addItem(create: (Long) -> LogItem) {
        val item = create(nextKey.getAndIncrement())
        _state.update { it.copy(log = it.log + item) }
    }
}
