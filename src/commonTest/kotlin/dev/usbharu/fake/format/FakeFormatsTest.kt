package dev.usbharu.fake.format

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FakeFormatsTest {

    @Test
    fun date_matches_iso_format() {
        val re = Regex("^\\d{4}-\\d{2}-\\d{2}$")
        repeat(30) { i ->
            val v = FakeFormats.date(Random(i.toLong()))
            assertTrue(re.matches(v), "got=$v")
            val (y, m, d) = v.split("-").map { it.toInt() }
            assertTrue(y in 2020..2029)
            assertTrue(m in 1..12)
            assertTrue(d in 1..31)
        }
    }

    @Test
    fun time_matches_hhmmss() {
        val re = Regex("^([01]\\d|2[0-3]):[0-5]\\d:[0-5]\\d$")
        repeat(30) { i ->
            val v = FakeFormats.time(Random(i.toLong()))
            assertTrue(re.matches(v), "got=$v")
        }
    }

    @Test
    fun dateTime_combines_date_and_time_with_Z() {
        val re = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z$")
        repeat(30) { i ->
            val v = FakeFormats.dateTime(Random(i.toLong()))
            assertTrue(re.matches(v), "got=$v")
        }
    }

    @Test
    fun uuid_is_v4_shape() {
        val re = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
        repeat(50) { i ->
            val v = FakeFormats.uuid(Random(i.toLong()))
            assertTrue(re.matches(v), "got=$v")
        }
    }

    @Test
    fun email_has_user_at_host_dot_tld() {
        val re = Regex("^[a-z]+@[a-z]+\\.[a-z]+$")
        repeat(20) { i ->
            val v = FakeFormats.email(Random(i.toLong()))
            assertTrue(re.matches(v), "got=$v")
        }
    }

    @Test
    fun url_uses_http_scheme() {
        val re = Regex("^https?://[a-z]+\\.[a-z]+/[a-z]+$")
        repeat(20) { i ->
            val v = FakeFormats.url(Random(i.toLong()))
            assertTrue(re.matches(v), "got=$v")
        }
    }

    @Test
    fun ipv4_has_four_octets() {
        repeat(20) { i ->
            val v = FakeFormats.ipv4(Random(i.toLong()))
            val parts = v.split(".").map { it.toInt() }
            assertEquals(4, parts.size)
            assertTrue(parts.all { it in 0..255 })
        }
    }

    @Test
    fun ipv6_has_eight_zero_padded_blocks() {
        val re = Regex("^[0-9a-f]{4}(:[0-9a-f]{4}){7}$")
        repeat(20) { i ->
            val v = FakeFormats.ipv6(Random(i.toLong()))
            assertTrue(re.matches(v), "got=$v")
            val parts = v.split(":")
            assertEquals(8, parts.size)
            assertTrue(parts.all { it.length == 4 && it.toInt(16) in 0..0xFFFF })
        }
    }

    @Test
    fun base64_length_is_ceil_4_3() {
        repeat(10) { len ->
            val v = FakeFormats.base64(Random(len.toLong()), byteLength = len + 1)
            val expected = ((len + 1 + 2) / 3) * 4
            assertEquals(expected, v.length, "byteLength=${len + 1}, got=$v")
            assertTrue(v.all { it in B64 + '=' }, "invalid chars in $v")
        }
    }

    @Test
    fun word_respects_length_range() {
        repeat(30) { i ->
            val v = FakeFormats.word(Random(i.toLong()), minLength = 4, maxLength = 9)
            assertTrue(v.length in 4..9, "len=${v.length}")
            assertTrue(v.all { it in 'a'..'z' })
        }
    }

    @Test
    fun same_seed_produces_same_value() {
        assertEquals(FakeFormats.uuid(Random(42)), FakeFormats.uuid(Random(42)))
        assertEquals(FakeFormats.email(Random(7)), FakeFormats.email(Random(7)))
    }

    private companion object {
        const val B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    }
}
