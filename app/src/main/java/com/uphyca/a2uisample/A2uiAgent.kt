package com.uphyca.a2uisample

import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

/**
 * A2UI のメッセージを返す「エージェント役」。
 *
 * 本来はサーバー側の AI エージェントが担う部分。このサンプルではアプリの中に置き、
 * サーバーを用意しなくても A2UI のやりとりを試せるようにしている。
 * LLM につなぐ場合は、このインターフェースを実装したクラスに差し替える。
 */
interface A2uiAgent {
    /**
     * 入力に対する A2UI のサーバー→クライアントメッセージを、届いた順に流す。
     * 1 要素が 1 メッセージの JSON 文字列。
     */
    fun respond(input: AgentInput): Flow<String>
}

sealed interface AgentInput {
    /** ユーザーの発言。 */
    data class Text(val text: String) : AgentInput

    /**
     * サーフェス上の操作。
     *
     * @param message A2UI のクライアント→サーバーメッセージ（action）
     * @param dataModel サーフェスのデータモデル。createSurface の sendDataModel が true のときだけ付く
     */
    data class Action(val message: JSONObject, val dataModel: JSONObject?) : AgentInput
}
