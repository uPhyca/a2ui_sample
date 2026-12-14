package com.uphyca.a2uisample

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.a2ui.catalog.A2uiAudioPlayerRenderer
import androidx.compose.material3.a2ui.catalog.A2uiImageRenderer
import androidx.compose.material3.a2ui.catalog.A2uiVideoRenderer
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

// Basic Catalog の Image / Video / AudioPlayer は、描画をアプリ側に任せる作りになっている。
// ライブラリが画像や動画のライブラリに依存しないようにするため。

/** Image を Coil で描画する。 */
val CoilImageRenderer = A2uiImageRenderer { url, contentDescription, contentScale, modifier, onError ->
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        onError = { state -> onError(state.result.throwable) },
    )
}

/** Video は試していないので、URL を表示するだけにする。 */
val UnsupportedVideoRenderer = A2uiVideoRenderer { url, modifier, _ ->
    Text(
        text = "Video（未対応）: $url",
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier.padding(8.dp),
    )
}

/** AudioPlayer は試していないので、URL を表示するだけにする。 */
val UnsupportedAudioPlayerRenderer = A2uiAudioPlayerRenderer { url, _, modifier, _ ->
    Text(
        text = "AudioPlayer（未対応）: $url",
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier.padding(8.dp),
    )
}
