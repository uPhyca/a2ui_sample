package com.uphyca.a2uisample

import androidx.a2ui.compose.ui.A2uiCatalog
import androidx.a2ui.model.catalog.A2uiFunction
import androidx.a2ui.model.catalog.A2uiFunctionDefinition
import androidx.a2ui.model.catalog.A2uiFunctionReturnType
import androidx.a2ui.model.processor.A2uiActionInterceptor
import androidx.a2ui.model.protocol.A2uiException
import androidx.a2ui.model.protocol.A2uiExecutionContext
import androidx.a2ui.model.protocol.A2uiFunctionCallAction
import androidx.a2ui.model.schema.A2uiObjectSchema
import androidx.a2ui.model.schema.A2uiSchema
import androidx.a2ui.model.schema.A2uiStringSchema
import kotlin.random.Random

/**
 * このアプリ独自のカタログの ID。Basic Catalog に [RandomIntFunction] を足したもの。
 * createSurface の catalogId と同じ文字列であればよく、URL として解決できる必要はない。
 */
const val SAMPLE_CATALOG_ID = "https://a2ui-sample.example/catalogs/basic-random/v1"

/** Basic Catalog のコンポーネントと関数に、独自の関数を足したカタログを作る。 */
fun sampleCatalog(basic: A2uiCatalog, extraFunctions: List<A2uiFunction>): A2uiCatalog =
    A2uiCatalog(
        catalogId = SAMPLE_CATALOG_ID,
        components = basic.components,
        functions = basic.functions + extraFunctions,
        themeSchema = basic.themeSchema,
    )

/**
 * 端末内で乱数を作る A2UI の関数 `randomInt`。
 *
 * Button の `action.functionCall` から呼ばれ、`min` 以上 `max` 以下の整数を作って、
 * データモデルの `target` の位置に文字列で書き込む。エージェントとのやりとりは発生しない。
 *
 * 関数の実行時に渡される [A2uiExecutionContext] にはデータモデルへ書き込む手段がないので、
 * 書き込みは [writeDataModel] に任せる（プロセッサに updateDataModel を流す）。
 * どのサーフェスかも関数からは分からないため、[SurfaceIdInterceptor] が引数に足している。
 */
class RandomIntFunction(
    private val writeDataModel: (surfaceId: String, path: String, value: Any) -> Unit,
) : A2uiFunction {

    override val definition: A2uiFunctionDefinition = Definition

    override fun execute(args: Map<String, Any>, executionContext: A2uiExecutionContext): Any? {
        val surfaceId = args[ARG_SURFACE_ID] as? String
            ?: throw A2uiException.A2uiRuntimeException("$NAME: surface is unknown")
        val target = (args[ARG_TARGET] as? String)?.takeIf { it.startsWith("/") }
            ?: throw A2uiException.A2uiRuntimeException("$NAME: 'target' must be an absolute data model path")
        val first = toLong(args[ARG_MIN]) ?: 1L
        val second = toLong(args[ARG_MAX]) ?: 100L
        val min = minOf(first, second)
        val max = maxOf(first, second)
        val value = if (max == Long.MAX_VALUE) Random.nextLong(min, max) else Random.nextLong(min, max + 1)
        // Text にそのまま束縛できるよう、文字列で書き込む
        writeDataModel(surfaceId, target, value.toString())
        return Unit
    }

    /** TextField に束縛された値は文字列で届くので、数値と文字列の両方を受ける。 */
    private fun toLong(value: Any?): Long? = when (value) {
        is Number -> value.toLong()
        is String -> value.trim().toDoubleOrNull()?.toLong()
        else -> null
    }

    private object Definition : A2uiFunctionDefinition {
        override val name: String = NAME
        override val description: String =
            "Generates a random integer between min and max (inclusive) on the device and " +
                "writes it as a string to the data model path given by target."
        override val returnType: A2uiFunctionReturnType = A2uiFunctionReturnType.VOID
        override val argumentSchema: A2uiSchema = A2uiObjectSchema(
            properties = mapOf(
                ARG_TARGET to A2uiStringSchema(
                    description = "Absolute data model path that receives the result.",
                ),
            ),
            required = setOf(ARG_TARGET),
            // min と max は数値でも束縛でもよいので、型は縛らない
            isAdditionalPropertiesAllowed = true,
        )

        // min や max が未入力でも、既定値で実行できるようにする
        override val acceptsUnresolvedArguments: Boolean = true
    }

    companion object {
        const val NAME = "randomInt"
        const val ARG_SURFACE_ID = "surfaceId"
        private const val ARG_TARGET = "target"
        private const val ARG_MIN = "min"
        private const val ARG_MAX = "max"
    }
}

/**
 * `randomInt` の呼び出しに、操作が起きたサーフェスの ID を引数として足す。
 * 関数の実装側ではサーフェスを知る手段がないため、実行前のここで渡す。
 */
val SurfaceIdInterceptor = A2uiActionInterceptor { action ->
    if (action is A2uiFunctionCallAction && action.functionName == RandomIntFunction.NAME) {
        A2uiFunctionCallAction(
            surfaceId = action.surfaceId,
            componentId = action.componentId,
            timestamp = action.timestamp,
            functionName = action.functionName,
            args = action.args + (RandomIntFunction.ARG_SURFACE_ID to action.surfaceId),
        )
    } else {
        action
    }
}
