# a2ui_sample

A2UI を、サーバーを用意せずに Android アプリだけで試すためのサンプルです。

A2UI では本来、サーバー側の AI エージェントが UI を記述した JSON を返し、クライアントのレンダラがそれを描画します。このサンプルでは、エージェントの役をアプリの中に置き、台本どおりに A2UI のメッセージを返させています。AI も通信も使わないので、クローンしてビルドするだけで動きます。

- レンダラ: `androidx.a2ui.compose` 1.0.0-alpha02（Jetpack Compose）
- 仕様: A2UI v0.9.1、コンポーネントは Basic Catalog

## 動かし方

Android Studio で開いて実行するか、次のコマンドでインストールします。

```sh
./gradlew :app:installDebug
```

`installDebug` は接続中のすべての端末にインストールします。1 台だけに入れたい場合は、ビルドしてから `adb -s <端末> install` を使います。

```sh
./gradlew :app:assembleDebug
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
```

compileSdk は 37.1 です（レンダラの要求）。

## 画面

一覧からシナリオを選ぶと、上半分に A2UI のサーフェス、下半分にエージェントとのやりとりの記録が出ます。記録の行をタップすると、その JSON が開きます。

| シナリオ | 内容 |
| --- | --- |
| 1. 静的な表示 | `createSurface` と `updateComponents` だけの最小の例 |
| 2. データバインディング | コンポーネントはパスを参照するだけにして、`updateDataModel` で値を差し替える |
| 3. 操作の往復 | ボタンの `event` が action としてエージェントに届き、応答で同じサーフェスが書き換わる |
| 4. 端末内の関数 | ボタンの `functionCall` で、エージェントに送らずに端末内の関数（独自の `randomInt`）を呼ぶ |

## 構成

| ファイル | 役割 |
| --- | --- |
| `A2uiAgent.kt` | エージェント役のインターフェース。入力を受けて A2UI のメッセージを流す |
| `ScriptedAgent.kt` | 台本どおりに返す実装 |
| `assets/scenarios/*.json` | 台本。A2UI のメッセージそのものを並べたもの |
| `SampleViewModel.kt` | メッセージを `A2uiMessageProcessor` に渡し、サーフェス上の操作をエージェントへ送る |
| `MainActivity.kt` | 画面。`A2uiSurface` でサーフェスを描画する |
| `RandomIntFunction.kt` | Basic Catalog に関数を 1 つ足した独自のカタログ |
| `A2uiMessages.kt` | クライアント→サーバーメッセージ（action、error）を JSON にする |
| `MediaRenderers.kt` | Image などの描画をアプリ側から渡す部分 |

LLM につなぐ場合は、`A2uiAgent` を実装したクラスを作り、`SampleViewModel` の `agent` を差し替えます。

## 台本の書き方

```json
{
  "title": "一覧に出す題名",
  "description": "一覧に出す説明",
  "prompt": "このシナリオを始めるユーザーの発言",
  "start": [ { "version": "v0.9.1", "createSurface": { ... } }, { "delayMs": 2000 }, ... ],
  "actions": { "submit": [ ... ] }
}
```

- `start` と `actions` の各要素は、A2UI のサーバー→クライアントメッセージか、待ち時間の `{"delayMs": ミリ秒}` です。
- `actions` のキーは action の `name` です。台本にない action には何も返しません。
- `actions` の中の文字列では、`{{context.キー}}` が action の `context` の値に置き換わります。

台本を Claude Code などの AI に作らせるときのプロンプトの例を、[docs/scenario-prompt.md](docs/scenario-prompt.md) に置いています。

## 気づいた点

`updateDataModel` は、その値を参照するコンポーネントの `updateComponents` より先に送っています。逆の順番で送ったところ、値を参照するコンポーネントが読み込み中の表示のままになり、あとから値を送っても表示されませんでした（1.0.0-alpha02 のエミュレータでの観察。原因は未調査）。値がすでにあるパスをあとから更新する場合は、表示に反映されます。
