package dev.usbharu.fake.format

import kotlin.random.Random

/**
 * よくあるフォーマット済み文字列（日時・UUID・メール・IP アドレス等）の生成器。
 * 外部依存を持ち込まないために、日時計算・UUID v4・Base64 はすべて自前実装。
 * 精度よりも「もっともらしい見た目」を優先している。
 */
public object FakeFormats {

    /** ISO-8601 の日付 `YYYY-MM-DD`（2020〜2029 年、カレンダー正しい月日）。 */
    public fun date(random: Random = Random.Default): String {
        val y = 2020 + random.nextInt(10)
        val m = 1 + random.nextInt(12)
        val d = 1 + random.nextInt(daysInMonth(y, m))
        return "${pad4(y)}-${pad2(m)}-${pad2(d)}"
    }

    /** 24 時間表記の時刻 `HH:MM:SS`。 */
    public fun time(random: Random = Random.Default): String =
        "${pad2(random.nextInt(24))}:${pad2(random.nextInt(60))}:${pad2(random.nextInt(60))}"

    /** UTC の日時文字列 `YYYY-MM-DDTHH:MM:SSZ`。 */
    public fun dateTime(random: Random = Random.Default): String =
        "${date(random)}T${time(random)}Z"

    /** UUID v4 形式の文字列（version / variant ビット付き）。 */
    public fun uuid(random: Random = Random.Default): String {
        val bytes = ByteArray(16).also { random.nextBytes(it) }
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x40).toByte()
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte()
        val hex = bytes.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
        return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-" +
            "${hex.substring(16, 20)}-${hex.substring(20)}"
    }

    /** 英小文字 + TLD のホスト名。 */
    public fun hostname(random: Random = Random.Default): String =
        "${word(random, 3, 8)}.${TLDS[random.nextInt(TLDS.size)]}"

    /** `user@host` 形式のメールアドレス。 */
    public fun email(random: Random = Random.Default): String =
        "${word(random, 3, 8)}@${hostname(random)}"

    /** `https://host/path` 形式の URL。 */
    public fun url(random: Random = Random.Default): String {
        val scheme = if (random.nextBoolean()) "https" else "http"
        return "$scheme://${hostname(random)}/${word(random, 3, 6)}"
    }

    /** IPv4 アドレス。 */
    public fun ipv4(random: Random = Random.Default): String =
        (0 until 4).joinToString(".") { random.nextInt(256).toString() }

    /** IPv6 アドレス（コロン区切り 8 ブロック、各ブロックは 4 桁ゼロパディング）。 */
    public fun ipv6(random: Random = Random.Default): String =
        (0 until 8).joinToString(":") { random.nextInt(0x10000).toString(16).padStart(4, '0') }

    /** Base64 エンコードされたランダムバイト列。[byteLength] は元データのバイト数。 */
    public fun base64(random: Random = Random.Default, byteLength: Int = 16): String =
        base64Encode(ByteArray(byteLength).also { random.nextBytes(it) })

    /** 英小文字のランダムパスワード文字列。 */
    public fun password(
        random: Random = Random.Default,
        minLength: Int = 10,
        maxLength: Int = 14,
    ): String = word(random, minLength, maxLength)

    /** 英小文字のみのランダムなワード。 */
    public fun word(
        random: Random = Random.Default,
        minLength: Int = 3,
        maxLength: Int = 8,
    ): String {
        require(minLength >= 0 && maxLength >= minLength) {
            "Invalid length range: $minLength..$maxLength"
        }
        val len = if (maxLength == minLength) minLength
        else minLength + random.nextInt(maxLength - minLength + 1)
        return buildString(len) {
            repeat(len) { append(('a'..'z').random(random)) }
        }
    }

    private val TLDS = listOf("com", "io", "dev", "net", "org", "example")

    private fun pad2(n: Int): String = n.toString().padStart(2, '0')
    private fun pad4(n: Int): String = n.toString().padStart(4, '0')

    private fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
        else -> 30
    }

    private const val B64_ALPHA =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private fun base64Encode(bytes: ByteArray): String = buildString {
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
            append(B64_ALPHA[b0 ushr 2])
            append(B64_ALPHA[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (i + 1 < bytes.size) append(B64_ALPHA[((b1 and 0x0F) shl 2) or (b2 ushr 6)]) else append('=')
            if (i + 2 < bytes.size) append(B64_ALPHA[b2 and 0x3F]) else append('=')
            i += 3
        }
    }
}
