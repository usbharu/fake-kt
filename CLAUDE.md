# fake-kt — Claude 向けメモ

Kotlin Multiplatform の軽量フェイクデータ生成ライブラリ。外部依存なし（Kotlin 標準ライブラリのみ）。

## プロジェクトの骨格

- Gradle + KMP（`plugins { alias(libs.plugins.kotlin.multiplatform) }`）
- ターゲット: `jvm`, `js(IR)`（nodejs + browser）, `linuxX64`, `mingwX64`, `macosArm64`
- `explicitApi()` を有効化。公開 API は必ず `public` を付ける
- Kotlin バージョンは `gradle/libs.versions.toml` で管理

## ソースレイアウト

```
src/commonMain/kotlin/dev/usbharu/fake/
├── Fake.kt                         # 公開エントリポイント（object）
├── regex/RegexValueGenerator.kt    # 正規表現 → 文字列 の生成器
└── format/FakeFormats.kt           # UUID / メール / 日時 / IP などの生成器

src/commonTest/kotlin/dev/usbharu/fake/
├── regex/RegexValueGeneratorTest.kt
└── format/FakeFormatsTest.kt
```

`commonMain` のみに実装を置き、プラットフォーム固有コードは持たない方針。
新機能を追加するときも、この原則を崩さないこと（`expect`/`actual` を導入する前に
本当に必要か再考する）。

## 設計原則

- **決定性**: すべての生成関数は `Random` を引数で受け取り、同じシードで同じ出力を返す。
  新しい生成関数を追加するときも必ず `Random = Random.Default` を受け取ること。
- **「もっともらしい見た目」優先**: 厳密な仕様準拠より、テストデータとして違和感がないことを優先する。
  例: `date()` は 2020〜2029 年範囲のカレンダー正しい日付、`uuid()` は v4 のビットパターン準拠など。
- **外部依存ゼロ**: `kotlinx-datetime` や `java.util.UUID` に頼らず自前実装する。
  マルチプラットフォームで動くことが最優先。
- **`Fake` は薄いファサード**: 実装本体は `FakeFormats` / `RegexValueGenerator` に置き、
  `Fake` からはそれらを呼ぶだけにする。

## よく使うコマンド

```bash
./gradlew jvmTest              # JVM のテストのみ（速い、通常はこれで十分）
./gradlew allTests             # 全ターゲットのテスト（JS/Native 含む、遅い）
./gradlew build                # ビルド + テスト
./gradlew tasks                # タスク一覧
```

開発中は `jvmTest` を回せばよい。プラットフォーム固有のバグを踏む余地はほぼないので、
PR 前に `allTests` を一度通す程度で運用する。

## 正規表現エンジンの仕様

`RegexValueGenerator` は自前の簡易パーサ。以下をサポート:

- リテラル、エスケープ（`\d \w \s \D \W \S \n \t \r`）
- 16 進 / Unicode エスケープ `\xHH` / `\uHHHH`（文字クラス内でも使える）
- リテラル引用 `\Q...\E`
- `.` / 文字クラス `[a-z]` / 否定 `[^...]`
- 量指定子 `* + ? {n} {n,m} {n,}`。末尾の `?`（遅延）/ `+`（独占）は吸収して無視
- 選択 `|` / グループ `(...)` / 非捕獲 `(?:...)` / 名前付き `(?<name>...)` `(?P<name>...)`
- インラインフラグ `(?i)` `(?i:...)` / コメント `(?#...)` はスキップ（意味は無視）
- ルックアラウンド `(?=...)` `(?!...)` `(?<=...)` `(?<!...)` は `skipToMatchingClose` で丸ごと捨てる
- アンカー `^` `$` `\A` `\Z` `\z` `\b` `\B`（生成時は無視、`Empty` ノードに畳む）

**未対応**: 後方参照、POSIX 文字クラス、Unicode プロパティ、フラグの意味論。
`\s` は **space と tab のみ** にしている（改行が混ざると「もっともらしくない」ため）。
`*` と `+` の上限は `maxRepeat`（デフォルト 5）で制御。

不正な入力に対しては**投げずに**できるだけ best-effort で値を返す設計。
たとえば閉じカッコ不一致・不正な `{}` レンジ・未知のフラグは黙って無視する。
新しい構文を追加するときも「エラーで止めない」方針を守ること。

## 生成済み文字種の定義

`RegexValueGenerator.kt` のトップレベルに置いてある:

- `PRINTABLE_ASCII`: `' '..'~'`（`.` や `\D` の母集合）
- `DIGITS`: `'0'..'9'`
- `WORD`: `[a-zA-Z0-9_]`
- `WHITESPACE`: `[ \t]`（狭めにしている）

`\D` / `\W` / `\S` は `PRINTABLE_ASCII` から除外して作る。

## テストの書き方

- テストは全部 `commonTest` に置く（`kotlin-test`）
- 同じシードでの**再現性**は必ず検証する（`same_seed_...` 系のテストを参照）
- ランダム系は多めに（20〜50 回）ループで回して、範囲と形式を正規表現で検証する

## 変更時のチェックリスト

- [ ] 新しい公開 API に `public` を付けたか（`explicitApi` で検査される）
- [ ] `Random` を引数で受けるシグネチャか
- [ ] `commonTest` にテストを追加したか（決定性のテストを含む）
- [ ] README の API 構成表と例を更新したか
- [ ] `./gradlew jvmTest` が通るか

## 既知の設計判断（FAQ）

- **Q: なぜ `kotlinx-datetime` を使わない?**
  A: 「外部依存ゼロ」がウリなので自前実装。`date()` が 2020〜2029 年限定なのもそのため。
- **Q: なぜ `\s` に `\n` を含めない?**
  A: 生成結果を目視/ログで眺めたときに改行が混ざると読みづらいため。ASCII の space+tab のみ。
- **Q: なぜ未対応構文でエラーを投げない?**
  A: OpenAPI の `pattern` など、外部由来の正規表現を流し込む用途を想定しており、
  エラーで止めるより best-effort の値を返す方が実運用で都合がよい。
