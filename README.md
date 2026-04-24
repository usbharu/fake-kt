# fake-kt

Kotlin Multiplatform 向けの軽量なフェイクデータ生成ライブラリ。
正規表現にマッチする文字列と、よく使う形式（UUID / メール / 日時 / IP アドレス等）の
サンプル値を、外部依存なしで生成する。

- 対応ターゲット: `jvm`, `js(nodejs + browser)`, `linuxX64`, `mingwX64`, `macosArm64`
- 外部ランタイム依存: **なし**（Kotlin 標準ライブラリのみ）
- 決定性: 同じ `Random(seed)` を渡せば同じ結果を返す

## 使い方

```kotlin
import dev.usbharu.fake.Fake
import kotlin.random.Random

// 正規表現にマッチする文字列
Fake.regex("\\d{3}-\\d{4}")                  // "430-1659"
Fake.regex("^0\\d{1,3}-\\d{2,4}-\\d{4}$")    // "082-04-4734"
Fake.regex("[A-Z]{2}")                       // "DI"
Fake.regex("cat|dog|fish")                   // "dog"

// よくあるフォーマット
Fake.uuid()                                  // "1accef39-4020-4f67-8a3f-abe7dc3147f9"
Fake.email()                                 // "lsn@mnzxku.com"
Fake.date()                                  // "2021-03-13"
Fake.dateTime()                              // "2020-11-14T09:27:30Z"
Fake.url()                                   // "https://qqmhbad.com/kid"
Fake.ipv4()                                  // "130.199.146.36"
Fake.ipv6()                                  // "2001:0db8:85a3:0000:0000:8a2e:0370:7334"

// 決定性 (テスト向け)
Fake.uuid(Random(42))                        // 常に同じ UUID
```

## サポートしている正規表現構文

| 構文 | 例 |
|---|---|
| リテラル / エスケープ | `abc`, `\\d`, `\\w`, `\\s`, `\\D`, `\\W`, `\\S`, `\\n`, `\\t`, `\\.` |
| 16 進 / Unicode エスケープ | `\\x41`, `\\u3042` |
| リテラル引用 | `\\Q...\\E` |
| 任意文字 | `.` |
| 文字クラス | `[a-z]`, `[A-Za-z0-9_-]`, `[^0-9]` |
| 量指定子 | `*`, `+`, `?`, `{n}`, `{n,m}`, `{n,}`（末尾の `?` / `+` は許容して無視） |
| 選択 | `cat|dog|fish` |
| グループ | `(abc)`, `(?:abc)`（非捕獲）, `(?<name>abc)`, `(?P<name>abc)` |
| インラインフラグ / コメント | `(?i)`, `(?i:abc)`, `(?#comment)`（意味は無視してスキップ） |
| ルックアラウンド | `(?=...)`, `(?!...)`, `(?<=...)`, `(?<!...)`（長さ 0 として無視） |
| アンカー | `^`, `$`, `\\A`, `\\Z`, `\\z`, `\\b`, `\\B`（生成時は無視） |

未対応: 後方参照 / POSIX 文字クラス / Unicode プロパティ / フラグの意味論（`(?i)` での大文字小文字ミックスなど）。

## インストール

※ まだ Maven Central に公開していません。ローカルで使う場合：

```kotlin
// settings.gradle.kts
includeBuild("../fake-kt")

// build.gradle.kts
dependencies {
    implementation("dev.usbharu:fake-kt:0.1.0-SNAPSHOT")
}
```

## API 構成

```
dev.usbharu.fake
├── Fake                     // まとめて呼ぶエントリポイント
├── regex
│   └── RegexValueGenerator  // 正規表現 → 文字列
└── format
    └── FakeFormats          // 形式別の値生成
```

どれも `Random` を引数に取り、省略時は `Random.Default` を使う。
決定性が必要な箇所では `Random(seed)` を渡すこと。

## ライセンス

TBD
