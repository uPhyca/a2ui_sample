# 台本（A2UI の JSON）を AI に作らせるときのプロンプト例

このサンプルアプリの台本を、Claude Code などのコーディングエージェントに作らせるときのプロンプトの例です。このリポジトリを開いた状態で、下のプロンプトの「作りたい画面」を書き換えて渡します。

エージェントにリポジトリのファイルを読ませない場合（チャット型の AI に貼る場合など）は、既存の台本を 1 つ一緒に貼ると、書式が揃いやすくなります。

## プロンプト

````markdown
このリポジトリは、A2UI v0.9.1 のメッセージを台本どおりに流して Android アプリで描画するサンプルです。新しい台本を 1 つ追加してください。

# 作りたい画面

（ここを書き換える）

- 画面の内容: カフェの注文画面。飲み物を 1 つ選び、サイズと個数を決めて注文する
- 表示したあとの変化: なし
- ボタンを押したときの動き: 「注文する」を押すと、600 ミリ秒後に、選んだ内容を文章にした完了画面に切り替える。完了画面の「戻る」で注文画面に戻る

# 出力

- `app/src/main/assets/scenarios/` に、`05_cafe_order.json` のように「連番_内容.json」の名前で 1 ファイル作る。ファイル名の順に一覧に並ぶ
- 先に `README.md` の「台本の書き方」と、`app/src/main/assets/scenarios/` の既存の台本を読み、同じ書式で書く
- Kotlin のコードは変更しない

# 台本の形

```json
{
  "title": "一覧に出す題名",
  "description": "一覧に出す説明",
  "prompt": "このシナリオを始めるユーザーの発言",
  "start": [ ...メッセージ... ],
  "actions": { "<action の name>": [ ...メッセージ... ] }
}
```

- `start` と `actions` の各要素は、A2UI のサーバー→クライアントメッセージ（`createSurface`、`updateDataModel`、`updateComponents`、`deleteSurface` のいずれか 1 つと `"version": "v0.9.1"`）か、待ち時間の `{"delayMs": ミリ秒}`
- `prompt` はほかの台本と重ならない文にする
- `surfaceId` はほかの台本と重ならない名前にし、1 つの台本の中では同じものを使う
- `catalogId` は `https://a2ui.org/specification/v0_9/catalogs/basic/catalog.json`
- `title` は既存の台本に合わせて「5. 題名」のように連番を付ける
- `actions` の中の文字列では、`{{context.キー}}` がその action の `context` の値に置き換わる。配列は「、」でつないだ文字列になり、2.0 のような整数値は「2」になる。条件分岐や計算はできない
- ChoicePicker の `value` は、置き換えた文章にそのまま出る。文章に出したいときは表示用の文字列にしておく

メッセージの中身は次の形:

```json
{"version": "v0.9.1", "createSurface": {"surfaceId": "cafe", "catalogId": "..."}}
{"version": "v0.9.1", "updateDataModel": {"surfaceId": "cafe", "path": "/", "value": {"order": {"count": 1}}}}
{"version": "v0.9.1", "updateDataModel": {"surfaceId": "cafe", "path": "/result", "value": {"message": "..."}}}
{"version": "v0.9.1", "updateComponents": {"surfaceId": "cafe", "components": [{"id": "root", "component": "Card", "child": "col"}]}}
```

- `updateDataModel` の `path` を `/` にすると全体を、`/result` のようにすると、その部分だけを置き換える

# 守ること

1. メッセージは `createSurface`、`updateDataModel`、`updateComponents` の順に並べる。コンポーネントが参照する値は、そのコンポーネントより先にデータモデルへ入れておく（逆にすると表示されない）
2. `components` は平らな配列にする。コンポーネントを入れ子にせず、親から子を `id` で参照する（子が 1 つなら `child`、複数なら `children`）
3. `id` が `root` のコンポーネントを必ず 1 つ置く
4. 下の一覧にあるコンポーネントとプロパティだけを使う
5. 入力コンポーネントの `value` は `{"path": "..."}` にし、そのパスの初期値をデータモデルに入れる
6. 画面を切り替えるときは、`root` を同じ `id` で送り直して子を差し替える。前の画面のコンポーネントは残るので、元の画面に戻すときは `root` だけ（`component` と `child` を含む完全な形で）送ればよい。データモデルも残るので、入力した値は保たれる
7. JSON として正しいこと。コメントや末尾のカンマを入れない

# 使えるコンポーネント（Basic Catalog）

レイアウト

- Column: children（必須）、justify（start / center / end / spaceBetween / spaceAround / spaceEvenly / stretch）、align（start / center / end / stretch）
- Row: children（必須）、justify、align
- List: children（必須）、direction（vertical / horizontal）、align
- Card: child（必須。1 つだけ。複数並べるときは Column で包む）
- Tabs: tabs（必須）`[{"title": "...", "child": "<id>"}]`
- Modal: trigger（必須。押すと開くコンポーネントの id）、content（必須）
- Divider: axis（horizontal / vertical）
- Row と Column の直接の子には `"weight": 数値` を付けられる

表示

- Text: text（必須）、variant（h1 / h2 / h3 / h4 / h5 / caption / body）。Markdown は使わない
- Icon: name（必須）。accountCircle、add、arrowBack、arrowForward、attachFile、calendarToday、call、camera、check、close、delete、download、edit、event、error、favorite、favoriteOff、folder、help、home、info、locationOn、lock、lockOpen、mail、menu、moreVert、moreHoriz、notifications、notificationsOff、pause、payment、person、phone、photo、play、print、refresh、search、send、settings、share、shoppingCart、star、starHalf、starOff、stop、upload、visibility、visibilityOff、warning のどれか
- Image: url（必須。実在が確かな https の URL。なければ Image を使わない）、description、fit、variant

入力

- Button: child（必須。Text の id）、action（必須）、variant（default / primary / borderless）
- TextField: label（必須）、value、variant（shortText / longText / number / obscured）
- CheckBox: label（必須）、value（必須。真偽値のパス）
- ChoicePicker: options（必須）`[{"label": "...", "value": "..."}]`、value（必須。選んだ値の**配列**のパス）、label、variant（mutuallyExclusive / multipleSelection）、displayStyle（checkbox / chips）
- Slider: value（必須。数値のパス）、max（必須）、min、label
- DateTimeInput: value（必須。ISO 8601 の文字列のパス。未設定は ""）、enableDate、enableTime、label

# 値とデータバインディング

- 文字列のプロパティは、固定の文字列か `{"path": "/user/name"}` のどちらか
- 配列から行を繰り返すときは、`"children": {"componentId": "<ひな形の id>", "path": "/items"}` と書く。ひな形の中では、先頭にスラッシュのない相対パス（`{"path": "name"}`）が各要素を指す

# ボタンの action

エージェント（台本）に送る場合:

```json
"action": {"event": {"name": "submit", "context": {"name": {"path": "/form/name"}}}}
```

- `name` を台本の `actions` のキーにする
- 応答の文章で使う値は、すべて `context` に入れる

端末内の関数を呼ぶ場合（このサンプルが足している `randomInt` だけが使える）:

```json
"action": {"functionCall": {"call": "randomInt", "args": {"min": 1, "max": 6, "target": "/dice/value"}}}
```

- このときは `catalogId` を `https://a2ui-sample.example/catalogs/basic-random/v1` にする
- `target` は結果を書き込むデータモデルの絶対パス（文字列）。そのパスに初期値を入れておく

# 仕上げ

- 作ったファイルが JSON として読めることを確かめる（例: `python3 -m json.tool < ファイル`）
- 上の「守ること」を 1 つずつ見直し、参照している `id` とパスがすべて存在することを確かめる
- 最後に、作った画面の構成と、`actions` に書いた応答を短く説明する
````

## 使い方のこつ

- 「作りたい画面」は、画面の内容、表示したあとの変化、ボタンを押したときの動きの 3 つに分けて書くと、`start` と `actions` に何を書くかが伝わりやすくなります。
- 時間で変化する画面を作りたいときは、「2 秒おきに状況を 3 回更新する」のように、間隔と回数を書きます。
- うまく表示されないときは、アプリの下半分の記録で、届いたメッセージの順番と JSON を確かめます。値が出ないときは、まず `updateDataModel` が `updateComponents` より前にあるかを見ます。

## 確認していないこと

このプロンプトのコンポーネント一覧は、Basic Catalog の内容を要約したものです。このサンプルの台本で実際に動かしたのは、Card、Column、Row、Text、Icon、Divider、Button、TextField、ChoicePicker、Slider、CheckBox です。List、Tabs、Modal、Image、DateTimeInput は、このサンプルでは試していません。
