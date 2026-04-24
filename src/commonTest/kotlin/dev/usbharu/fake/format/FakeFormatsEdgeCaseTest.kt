package dev.usbharu.fake.format

import dev.usbharu.fake.Fake
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FakeFormatsEdgeCaseTest {

    // ========== date / time / dateTime ==========

    @Test
    fun date_year_always_in_2020_to_2029() {
        repeat(200) { i ->
            val v = FakeFormats.date(Random(i.toLong()))
            val year = v.substring(0, 4).toInt()
            assertTrue(year in 2020..2029, "year=$year, got=$v")
        }
    }

    @Test
    fun date_feb_29_only_in_leap_years() {
        val leapYears = setOf(2020, 2024, 2028)
        val nonLeapYears = setOf(2021, 2022, 2023, 2025, 2026, 2027, 2029)
        repeat(5000) { i ->
            val v = FakeFormats.date(Random(i.toLong()))
            val (y, m, d) = v.split("-").map { it.toInt() }
            if (m == 2 && d == 29) {
                assertTrue(y in leapYears, "Feb 29 must not appear in non-leap year $y")
                assertTrue(y !in nonLeapYears, "Feb 29 unexpectedly in $y")
            }
        }
    }

    @Test
    fun date_day_always_within_days_in_month() {
        repeat(500) { i ->
            val v = FakeFormats.date(Random(i.toLong()))
            val (y, m, d) = v.split("-").map { it.toInt() }
            val maxDay = when (m) {
                1, 3, 5, 7, 8, 10, 12 -> 31
                4, 6, 9, 11 -> 30
                2 -> if ((y % 4 == 0 && y % 100 != 0) || y % 400 == 0) 29 else 28
                else -> -1
            }
            assertTrue(d in 1..maxDay, "day $d out of range for $y-$m (max=$maxDay)")
        }
    }

    @Test
    fun date_month_always_in_1_to_12() {
        repeat(200) { i ->
            val v = FakeFormats.date(Random(i.toLong()))
            val m = v.substring(5, 7).toInt()
            assertTrue(m in 1..12, "month=$m, got=$v")
        }
    }

    @Test
    fun time_components_in_valid_ranges() {
        repeat(200) { i ->
            val v = FakeFormats.time(Random(i.toLong()))
            val (h, m, s) = v.split(":").map { it.toInt() }
            assertTrue(h in 0..23, "hour=$h")
            assertTrue(m in 0..59, "minute=$m")
            assertTrue(s in 0..59, "second=$s")
        }
    }

    @Test
    fun dateTime_ends_with_Z() {
        repeat(50) { i ->
            val v = FakeFormats.dateTime(Random(i.toLong()))
            assertTrue(v.endsWith("Z"), "got=$v")
        }
    }

    @Test
    fun dateTime_has_T_separator() {
        repeat(50) { i ->
            val v = FakeFormats.dateTime(Random(i.toLong()))
            assertEquals(1, v.count { it == 'T' })
            assertEquals(10, v.indexOf('T'))
        }
    }

    // ========== uuid ==========

    @Test
    fun uuid_version_digit_is_4() {
        repeat(100) { i ->
            val v = FakeFormats.uuid(Random(i.toLong()))
            assertEquals('4', v[14], "got=$v")
        }
    }

    @Test
    fun uuid_variant_digit_is_8_9_a_or_b() {
        repeat(100) { i ->
            val v = FakeFormats.uuid(Random(i.toLong()))
            assertTrue(v[19] in setOf('8', '9', 'a', 'b'), "variant=${v[19]} in $v")
        }
    }

    @Test
    fun uuid_is_deterministic_over_many_calls() {
        val expected = FakeFormats.uuid(Random(42))
        repeat(100) {
            assertEquals(expected, FakeFormats.uuid(Random(42)))
        }
    }

    @Test
    fun uuid_100_calls_mostly_unique() {
        val set = (0 until 100).map { FakeFormats.uuid(Random(it.toLong())) }.toSet()
        // 100 回のうち重複率 5% 未満 => 95 種以上
        assertTrue(set.size >= 95, "unique=${set.size}")
    }

    // ========== hostname / email / url ==========

    @Test
    fun hostname_has_exactly_one_dot() {
        repeat(100) { i ->
            val v = FakeFormats.hostname(Random(i.toLong()))
            assertEquals(1, v.count { it == '.' }, "got=$v")
        }
    }

    @Test
    fun email_has_exactly_one_at_sign() {
        repeat(100) { i ->
            val v = FakeFormats.email(Random(i.toLong()))
            assertEquals(1, v.count { it == '@' }, "got=$v")
        }
    }

    @Test
    fun email_local_and_domain_are_non_empty() {
        repeat(100) { i ->
            val v = FakeFormats.email(Random(i.toLong()))
            val (local, domain) = v.split("@")
            assertTrue(local.isNotEmpty(), "local empty in $v")
            assertTrue(domain.isNotEmpty(), "domain empty in $v")
        }
    }

    @Test
    fun url_scheme_is_http_or_https() {
        repeat(100) { i ->
            val v = FakeFormats.url(Random(i.toLong()))
            val scheme = v.substringBefore("://")
            assertTrue(scheme == "http" || scheme == "https", "scheme=$scheme")
        }
    }

    @Test
    fun url_path_is_lowercase_letters_only() {
        repeat(100) { i ->
            val v = FakeFormats.url(Random(i.toLong()))
            val path = v.substringAfterLast("/")
            assertTrue(path.all { it in 'a'..'z' }, "path=$path in $v")
            assertTrue(path.isNotEmpty(), "empty path in $v")
        }
    }

    // ========== ipv4 / ipv6 ==========

    @Test
    fun ipv4_all_octets_in_0_to_255() {
        repeat(200) { i ->
            val v = FakeFormats.ipv4(Random(i.toLong()))
            val octets = v.split(".").map { it.toInt() }
            assertEquals(4, octets.size)
            octets.forEach { assertTrue(it in 0..255, "octet=$it in $v") }
        }
    }

    @Test
    fun ipv6_has_exactly_eight_blocks_of_four_hex_digits() {
        val re = Regex("^[0-9a-f]{4}(:[0-9a-f]{4}){7}$")
        repeat(200) { i ->
            val v = FakeFormats.ipv6(Random(i.toLong()))
            assertTrue(re.matches(v), "got=$v")
            val blocks = v.split(":")
            assertEquals(8, blocks.size)
            blocks.forEach { assertEquals(4, it.length, "block=$it") }
        }
    }

    @Test
    fun ipv4_is_deterministic() {
        repeat(50) { i ->
            assertEquals(FakeFormats.ipv4(Random(i.toLong())), FakeFormats.ipv4(Random(i.toLong())))
        }
    }

    @Test
    fun ipv6_is_deterministic() {
        repeat(50) { i ->
            assertEquals(FakeFormats.ipv6(Random(i.toLong())), FakeFormats.ipv6(Random(i.toLong())))
        }
    }

    // ========== base64 ==========

    @Test
    fun base64_byteLength_zero_yields_empty_or_stable() {
        val result = runCatching { FakeFormats.base64(Random(0), byteLength = 0) }
        if (result.isSuccess) {
            assertEquals("", result.getOrNull(), "expected empty for byteLength=0")
        }
    }

    @Test
    fun base64_byteLength_1_has_length_4_and_two_padding() {
        val v = FakeFormats.base64(Random(1), byteLength = 1)
        assertEquals(4, v.length)
        assertEquals(2, v.count { it == '=' })
    }

    @Test
    fun base64_byteLength_2_has_length_4_and_one_padding() {
        val v = FakeFormats.base64(Random(2), byteLength = 2)
        assertEquals(4, v.length)
        assertEquals(1, v.count { it == '=' })
    }

    @Test
    fun base64_byteLength_3_has_length_4_and_zero_padding() {
        val v = FakeFormats.base64(Random(3), byteLength = 3)
        assertEquals(4, v.length)
        assertEquals(0, v.count { it == '=' })
    }

    @Test
    fun base64_large_length_correct_and_alphabet_only() {
        val byteLength = 1024
        val v = FakeFormats.base64(Random(99), byteLength = byteLength)
        val expectedLen = ((byteLength + 2) / 3) * 4
        assertEquals(expectedLen, v.length)
        assertTrue(v.all { it in B64_ALPHA || it == '=' }, "non base64 char in output")
    }

    @Test
    fun base64_is_deterministic() {
        assertEquals(
            FakeFormats.base64(Random(123), byteLength = 32),
            FakeFormats.base64(Random(123), byteLength = 32),
        )
    }

    // ========== word / password ==========

    @Test
    fun word_minLength_0_maxLength_0_yields_empty_or_stable() {
        val result = runCatching { FakeFormats.word(Random(0), minLength = 0, maxLength = 0) }
        if (result.isSuccess) {
            assertEquals("", result.getOrNull(), "expected empty string")
        }
    }

    @Test
    fun word_minLength_1_maxLength_1_yields_single_char() {
        repeat(30) { i ->
            val v = FakeFormats.word(Random(i.toLong()), minLength = 1, maxLength = 1)
            assertEquals(1, v.length)
            assertTrue(v[0] in 'a'..'z')
        }
    }

    @Test
    fun word_fixed_length_10_yields_exactly_10_chars() {
        repeat(30) { i ->
            val v = FakeFormats.word(Random(i.toLong()), minLength = 10, maxLength = 10)
            assertEquals(10, v.length)
        }
    }

    @Test
    fun word_min_greater_than_max_throws() {
        assertFailsWith<IllegalArgumentException> {
            FakeFormats.word(Random(0), minLength = 5, maxLength = 3)
        }
    }

    @Test
    fun word_negative_min_throws() {
        assertFailsWith<IllegalArgumentException> {
            FakeFormats.word(Random(0), minLength = -1, maxLength = 5)
        }
    }

    @Test
    fun word_large_length_works() {
        val v = FakeFormats.word(Random(0), minLength = 1000, maxLength = 1000)
        assertEquals(1000, v.length)
        assertTrue(v.all { it in 'a'..'z' })
    }

    @Test
    fun password_default_length_in_10_to_14() {
        repeat(50) { i ->
            val v = FakeFormats.password(Random(i.toLong()))
            assertTrue(v.length in 10..14, "len=${v.length}")
            assertTrue(v.all { it in 'a'..'z' })
        }
    }

    // ========== Fake facade parity ==========

    @Test
    fun fake_date_matches_fakeformats_date() {
        assertEquals(FakeFormats.date(Random(42)), Fake.date(Random(42)))
    }

    @Test
    fun fake_uuid_matches_fakeformats_uuid() {
        assertEquals(FakeFormats.uuid(Random(42)), Fake.uuid(Random(42)))
    }

    @Test
    fun fake_time_matches_fakeformats_time() {
        assertEquals(FakeFormats.time(Random(7)), Fake.time(Random(7)))
    }

    @Test
    fun fake_dateTime_matches_fakeformats_dateTime() {
        assertEquals(FakeFormats.dateTime(Random(7)), Fake.dateTime(Random(7)))
    }

    @Test
    fun fake_email_matches_fakeformats_email() {
        assertEquals(FakeFormats.email(Random(7)), Fake.email(Random(7)))
    }

    @Test
    fun fake_hostname_matches_fakeformats_hostname() {
        assertEquals(FakeFormats.hostname(Random(7)), Fake.hostname(Random(7)))
    }

    @Test
    fun fake_url_matches_fakeformats_url() {
        assertEquals(FakeFormats.url(Random(7)), Fake.url(Random(7)))
    }

    @Test
    fun fake_ipv4_matches_fakeformats_ipv4() {
        assertEquals(FakeFormats.ipv4(Random(7)), Fake.ipv4(Random(7)))
    }

    @Test
    fun fake_ipv6_matches_fakeformats_ipv6() {
        assertEquals(FakeFormats.ipv6(Random(7)), Fake.ipv6(Random(7)))
    }

    @Test
    fun fake_base64_matches_fakeformats_base64() {
        assertEquals(
            FakeFormats.base64(Random(7), byteLength = 16),
            Fake.base64(Random(7), byteLength = 16),
        )
    }

    @Test
    fun fake_word_matches_fakeformats_word() {
        assertEquals(
            FakeFormats.word(Random(7), minLength = 3, maxLength = 8),
            Fake.word(Random(7), minLength = 3, maxLength = 8),
        )
    }

    @Test
    fun fake_password_matches_fakeformats_password() {
        assertEquals(
            FakeFormats.password(Random(7)),
            Fake.password(Random(7)),
        )
    }

    @Test
    fun fake_regex_matches_pattern() {
        val v = Fake.regex("\\d{3}", Random(42))
        assertTrue(Regex("^\\d{3}$").matches(v), "got=$v")
    }

    @Test
    fun fake_functions_work_without_explicit_random() {
        // Should not throw; outputs are unpredictable but non-null.
        Fake.date()
        Fake.time()
        Fake.dateTime()
        Fake.uuid()
        Fake.email()
        Fake.hostname()
        Fake.url()
        Fake.ipv4()
        Fake.ipv6()
        Fake.base64()
        Fake.word()
        Fake.password()
        Fake.regex("[a-z]{3}")
    }

    // ========== property invariants ==========

    @Test
    fun date_deterministic_for_ten_repeats() {
        val expected = FakeFormats.date(Random(123))
        repeat(10) { assertEquals(expected, FakeFormats.date(Random(123))) }
    }

    @Test
    fun email_deterministic_for_ten_repeats() {
        val expected = FakeFormats.email(Random(123))
        repeat(10) { assertEquals(expected, FakeFormats.email(Random(123))) }
    }

    @Test
    fun url_deterministic_for_ten_repeats() {
        val expected = FakeFormats.url(Random(123))
        repeat(10) { assertEquals(expected, FakeFormats.url(Random(123))) }
    }

    @Test
    fun ipv4_deterministic_for_ten_repeats() {
        val expected = FakeFormats.ipv4(Random(123))
        repeat(10) { assertEquals(expected, FakeFormats.ipv4(Random(123))) }
    }

    @Test
    fun ipv6_deterministic_for_ten_repeats() {
        val expected = FakeFormats.ipv6(Random(123))
        repeat(10) { assertEquals(expected, FakeFormats.ipv6(Random(123))) }
    }

    @Test
    fun base64_deterministic_for_ten_repeats() {
        val expected = FakeFormats.base64(Random(123), byteLength = 24)
        repeat(10) { assertEquals(expected, FakeFormats.base64(Random(123), byteLength = 24)) }
    }

    @Test
    fun word_deterministic_for_ten_repeats() {
        val expected = FakeFormats.word(Random(123))
        repeat(10) { assertEquals(expected, FakeFormats.word(Random(123))) }
    }

    @Test
    fun uuid_different_seeds_yield_distribution() {
        val set = (0 until 100).map { FakeFormats.uuid(Random(it.toLong())) }.toSet()
        assertTrue(set.size >= 50, "unique=${set.size}")
    }

    @Test
    fun email_different_seeds_yield_distribution() {
        val set = (0 until 100).map { FakeFormats.email(Random(it.toLong())) }.toSet()
        assertTrue(set.size >= 50, "unique=${set.size}")
    }

    @Test
    fun ipv4_different_seeds_yield_distribution() {
        val set = (0 until 100).map { FakeFormats.ipv4(Random(it.toLong())) }.toSet()
        assertTrue(set.size >= 50, "unique=${set.size}")
    }

    @Test
    fun base64_different_seeds_yield_distribution() {
        val set = (0 until 100).map { FakeFormats.base64(Random(it.toLong()), byteLength = 16) }.toSet()
        assertTrue(set.size >= 50, "unique=${set.size}")
    }

    private companion object {
        const val B64_ALPHA = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    }
}
