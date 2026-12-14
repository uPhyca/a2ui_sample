package com.uphyca.a2uisample

import android.content.res.AssetManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject

/** 台本 1 本。assets/scenarios の JSON ファイル 1 つに対応する。 */
class Scenario(
    val id: String,
    val title: String,
    val description: String,
    /** このシナリオを始めるユーザーの発言。 */
    val prompt: String,
    /** 発言に対して返すメッセージの列。 */
    private val start: JSONArray,
    /** action の name ごとの、返すメッセージの列。 */
    private val actions: JSONObject,
) {
    /** このシナリオが作るサーフェスの ID。action がどのシナリオ宛てかを判別するのに使う。 */
    val surfaceIds: Set<String> = buildSet {
        for (i in 0 until start.length()) {
            start.optJSONObject(i)?.optJSONObject("createSurface")?.optString("surfaceId")
                ?.takeIf { it.isNotEmpty() }?.let(::add)
        }
    }

    fun startSteps(): JSONArray = start

    fun actionSteps(name: String): JSONArray? = actions.optJSONArray(name)
}

/**
 * 台本どおりに A2UI のメッセージを返すエージェント。AI も通信も使わない。
 *
 * 台本の各要素は、A2UI のメッセージそのものか、`{"delayMs": 800}` のような待ち時間。
 * 待ち時間は、メッセージが少しずつ届く様子を再現するために入れている。
 *
 * action に対する応答では、文字列の中の `{{context.キー}}` を action の context の値に置き換える。
 * 本物のエージェントが、受け取った値を使って応答を組み立てるところの代わり。
 */
class ScriptedAgent(assets: AssetManager) : A2uiAgent {

    val scenarios: List<Scenario> = assets.list(SCENARIO_DIR).orEmpty().sorted()
        .filter { it.endsWith(".json") }
        .map { fileName ->
            val json = JSONObject(assets.open("$SCENARIO_DIR/$fileName").bufferedReader().use { it.readText() })
            Scenario(
                id = fileName.removeSuffix(".json"),
                title = json.getString("title"),
                description = json.optString("description"),
                prompt = json.getString("prompt"),
                start = json.getJSONArray("start"),
                actions = json.optJSONObject("actions") ?: JSONObject(),
            )
        }

    override fun respond(input: AgentInput): Flow<String> = when (input) {
        is AgentInput.Text -> {
            val scenario = scenarios.firstOrNull { it.prompt == input.text }
            play(scenario?.startSteps(), context = null)
        }

        is AgentInput.Action -> {
            val action = input.message.optJSONObject("action") ?: JSONObject()
            val scenario = scenarios.firstOrNull { action.optString("surfaceId") in it.surfaceIds }
            play(scenario?.actionSteps(action.optString("name")), action.optJSONObject("context"))
        }
    }

    /** 台本にない入力には何も返さない。 */
    private fun play(steps: JSONArray?, context: JSONObject?): Flow<String> = flow {
        if (steps == null) return@flow
        for (i in 0 until steps.length()) {
            val step = steps.getJSONObject(i)
            if (step.has(KEY_DELAY)) {
                delay(step.getLong(KEY_DELAY))
            } else {
                // org.json は "/" を "\/" と出力するので、読みやすいように戻す
                emit(fill(step, context).toString().replace("\\/", "/"))
            }
        }
    }

    /** JSON の中の文字列にある `{{context.キー}}` を置き換えた写しを作る。 */
    private fun fill(value: Any?, context: JSONObject?): Any? = when (value) {
        is JSONObject -> JSONObject().also { copy ->
            for (key in value.keys()) copy.put(key, fill(value.get(key), context))
        }
        is JSONArray -> JSONArray().also { copy ->
            for (i in 0 until value.length()) copy.put(fill(value.get(i), context))
        }
        is String -> PLACEHOLDER.replace(value) { match ->
            describe(context?.opt(match.groupValues[1]))
        }
        else -> value
    }

    private fun describe(value: Any?): String = when (value) {
        null, JSONObject.NULL -> ""
        is JSONArray -> List(value.length()) { describe(value.get(it)) }.joinToString("、")
        // Slider の値は 2.0 のように届くことがあるので、整数なら整数で表示する
        is Number -> if (value.toDouble() % 1.0 == 0.0) value.toLong().toString() else value.toString()
        else -> value.toString()
    }

    private companion object {
        const val SCENARIO_DIR = "scenarios"
        const val KEY_DELAY = "delayMs"
        val PLACEHOLDER = Regex("""\{\{context\.([A-Za-z0-9_]+)\}\}""")
    }
}
