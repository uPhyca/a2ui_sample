package com.uphyca.a2uisample

import androidx.a2ui.model.protocol.A2uiClientErrorMessage
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import androidx.a2ui.model.protocol.A2uiProtocolConstants
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

/**
 * A2UI v0.9.1 のクライアント→サーバーメッセージ（action）の JSON にする。
 * ライブラリは値をクラスで渡してくるだけなので、JSON への変換はアプリ側で行う。
 */
fun A2uiClientEventMessage.toJson(): JSONObject =
    JSONObject()
        .put("version", A2uiProtocolConstants.PROTOCOL_VERSION)
        .put(
            "action",
            JSONObject()
                .put("name", type)
                .put("surfaceId", surfaceId)
                .put("sourceComponentId", componentId)
                .put("timestamp", Instant.ofEpochMilli(timestamp).toString())
                .put("context", toJson(context)),
        )

/** A2UI v0.9.1 のクライアント→サーバーメッセージ（error）の JSON にする。 */
fun A2uiClientErrorMessage.toJson(): JSONObject {
    val error = JSONObject()
        .put("code", code)
        .put("surfaceId", surfaceId)
        .put("message", message)
    // VALIDATION_FAILED の path など、追加の情報は error の直下に並べる
    for ((key, value) in context) error.put(key, toJson(value))
    return JSONObject().put("version", A2uiProtocolConstants.PROTOCOL_VERSION).put("error", error)
}

/** Map や List でできた値を org.json の値にする。 */
fun toJson(value: Any?): Any = when (value) {
    null -> JSONObject.NULL
    is Map<*, *> -> JSONObject().also { json ->
        for ((key, item) in value) json.put(key.toString(), toJson(item))
    }
    is Iterable<*> -> JSONArray().also { json -> for (item in value) json.put(toJson(item)) }
    is Array<*> -> JSONArray().also { json -> for (item in value) json.put(toJson(item)) }
    is Number, is Boolean, is String -> value
    else -> value.toString()
}

/** 確認用に整形した JSON。org.json は "/" を "\/" と出力するので、読みやすいように戻す。 */
fun JSONObject.pretty(): String = toString(2).replace("\\/", "/")
