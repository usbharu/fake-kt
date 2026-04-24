package dev.usbharu.fake

import dev.usbharu.fake.format.FakeFormats
import dev.usbharu.fake.regex.RegexValueGenerator
import kotlin.random.Random

/**
 * [FakeFormats] と [RegexValueGenerator] を 1 箇所からまとめて呼び出すための
 * 軽いエイリアス。個別の型を直接使っても構わない。
 *
 * 例:
 * ```
 * val pwd = Fake.regex("[A-Za-z0-9!@#]{8,12}")
 * val mail = Fake.email(Random(42))
 * ```
 */
public object Fake {

    public fun regex(
        pattern: String,
        random: Random = Random.Default,
        maxRepeat: Int = 5,
    ): String = RegexValueGenerator.generate(pattern, random, maxRepeat)

    public fun date(random: Random = Random.Default): String = FakeFormats.date(random)
    public fun time(random: Random = Random.Default): String = FakeFormats.time(random)
    public fun dateTime(random: Random = Random.Default): String = FakeFormats.dateTime(random)
    public fun uuid(random: Random = Random.Default): String = FakeFormats.uuid(random)
    public fun email(random: Random = Random.Default): String = FakeFormats.email(random)
    public fun hostname(random: Random = Random.Default): String = FakeFormats.hostname(random)
    public fun url(random: Random = Random.Default): String = FakeFormats.url(random)
    public fun ipv4(random: Random = Random.Default): String = FakeFormats.ipv4(random)
    public fun ipv6(random: Random = Random.Default): String = FakeFormats.ipv6(random)
    public fun base64(random: Random = Random.Default, byteLength: Int = 16): String =
        FakeFormats.base64(random, byteLength)

    public fun password(
        random: Random = Random.Default,
        minLength: Int = 10,
        maxLength: Int = 14,
    ): String = FakeFormats.password(random, minLength, maxLength)

    public fun word(
        random: Random = Random.Default,
        minLength: Int = 3,
        maxLength: Int = 8,
    ): String = FakeFormats.word(random, minLength, maxLength)
}
