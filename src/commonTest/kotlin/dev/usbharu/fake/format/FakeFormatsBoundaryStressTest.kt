package dev.usbharu.fake.format

import dev.usbharu.fake.Fake
import dev.usbharu.fake.regex.RegexValueGenerator
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FakeFormatsBoundaryStressTest {

    // ========== 1. date 分布統計 ==========

    @Test
    fun date_1000_seeds_cover_all_years_2020_to_2029() {
        val years = (0 until 1000).map {
            FakeFormats.date(Random(it.toLong())).substring(0, 4).toInt()
        }.toSet()
        assertEquals((2020..2029).toSet(), years, "missing years: got=$years")
    }

    @Test
    fun date_1000_seeds_cover_all_months_1_to_12() {
        val months = (0 until 1000).map {
            FakeFormats.date(Random(it.toLong())).substring(5, 7).toInt()
        }.toSet()
        assertEquals((1..12).toSet(), months, "missing months: got=$months")
    }

    @Test
    fun date_feb_29_never_in_non_leap_year_seeds_0_to_9999() {
        val nonLeap = setOf(2021, 2022, 2023, 2025, 2026, 2027, 2029)
        repeat(10000) { i ->
            val v = FakeFormats.date(Random(i.toLong()))
            val y = v.substring(0, 4).toInt()
            val m = v.substring(5, 7).toInt()
            val d = v.substring(8, 10).toInt()
            if (y in nonLeap) {
                assertTrue(!(m == 2 && d == 29), "Feb 29 appeared in $y (seed=$i): $v")
            }
        }
    }

    @Test
    fun date_feb_29_appears_at_least_once_in_leap_years_seeds_0_to_9999() {
        val leap = setOf(2020, 2024, 2028)
        var hit = false
        for (i in 0 until 10000) {
            val v = FakeFormats.date(Random(i.toLong()))
            val y = v.substring(0, 4).toInt()
            val m = v.substring(5, 7).toInt()
            val d = v.substring(8, 10).toInt()
            if (y in leap && m == 2 && d == 29) {
                hit = true
                break
            }
        }
        assertTrue(hit, "Feb 29 never appeared in leap years over 10000 seeds")
    }

    @Test
    fun date_day_31_never_in_months_4_6_9_11() {
        val shortMonths = setOf(4, 6, 9, 11)
        repeat(10000) { i ->
            val v = FakeFormats.date(Random(i.toLong()))
            val m = v.substring(5, 7).toInt()
            val d = v.substring(8, 10).toInt()
            if (m in shortMonths) {
                assertTrue(d != 31, "day 31 in month $m (seed=$i): $v")
            }
        }
    }

    @Test
    fun date_day_30_and_31_never_in_february() {
        repeat(10000) { i ->
            val v = FakeFormats.date(Random(i.toLong()))
            val m = v.substring(5, 7).toInt()
            val d = v.substring(8, 10).toInt()
            if (m == 2) {
                assertTrue(d != 30 && d != 31, "Feb has day=$d (seed=$i): $v")
            }
        }
    }

    // ========== 2. time 分布 ==========

    @Test
    fun time_1000_seeds_cover_all_hours_0_to_23() {
        val hours = (0 until 1000).map {
            FakeFormats.time(Random(it.toLong())).substring(0, 2).toInt()
        }.toSet()
        assertEquals((0..23).toSet(), hours, "missing hours: got=$hours")
    }

    @Test
    fun time_1000_seeds_minute_coverage_at_least_50() {
        val minutes = (0 until 1000).map {
            FakeFormats.time(Random(it.toLong())).substring(3, 5).toInt()
        }.toSet()
        assertTrue(minutes.size >= 50, "minute unique=${minutes.size}, got=$minutes")
    }

    @Test
    fun time_1000_seeds_second_coverage_at_least_50() {
        val seconds = (0 until 1000).map {
            FakeFormats.time(Random(it.toLong())).substring(6, 8).toInt()
        }.toSet()
        assertTrue(seconds.size >= 50, "second unique=${seconds.size}, got=$seconds")
    }

    @Test
    fun time_hour_never_24_or_more() {
        repeat(10000) { i ->
            val v = FakeFormats.time(Random(i.toLong()))
            val h = v.substring(0, 2).toInt()
            assertTrue(h < 24, "hour=$h in $v (seed=$i)")
        }
    }

    // ========== 3. dateTime 組み合わせ整合性 ==========

    @Test
    fun dateTime_date_part_honors_calendar_constraints() {
        repeat(2000) { i ->
            val v = FakeFormats.dateTime(Random(i.toLong()))
            val datePart = v.substring(0, 10)
            val y = datePart.substring(0, 4).toInt()
            val m = datePart.substring(5, 7).toInt()
            val d = datePart.substring(8, 10).toInt()
            val maxDay = when (m) {
                1, 3, 5, 7, 8, 10, 12 -> 31
                4, 6, 9, 11 -> 30
                2 -> if ((y % 4 == 0 && y % 100 != 0) || y % 400 == 0) 29 else 28
                else -> -1
            }
            assertTrue(d in 1..maxDay, "dateTime=$v has invalid day for $y-$m")
            assertTrue(y in 2020..2029, "dateTime year=$y")
            assertTrue(m in 1..12, "dateTime month=$m")
        }
    }

    @Test
    fun dateTime_time_part_honors_range() {
        repeat(2000) { i ->
            val v = FakeFormats.dateTime(Random(i.toLong()))
            val timePart = v.substring(11, 19)
            val h = timePart.substring(0, 2).toInt()
            val mi = timePart.substring(3, 5).toInt()
            val s = timePart.substring(6, 8).toInt()
            assertTrue(h in 0..23, "hour=$h in $v")
            assertTrue(mi in 0..59, "minute=$mi in $v")
            assertTrue(s in 0..59, "second=$s in $v")
        }
    }

    @Test
    fun dateTime_ends_with_literal_Z() {
        repeat(200) { i ->
            val v = FakeFormats.dateTime(Random(i.toLong()))
            assertTrue(v.endsWith("Z"), "got=$v")
            assertEquals('Z', v[19], "last char should be Z: $v")
        }
    }

    @Test
    fun dateTime_T_is_at_index_10() {
        repeat(200) { i ->
            val v = FakeFormats.dateTime(Random(i.toLong()))
            assertEquals('T', v[10], "T not at index 10 in $v")
            assertEquals(1, v.count { it == 'T' }, "multiple T in $v")
        }
    }

    @Test
    fun dateTime_length_is_always_20() {
        repeat(200) { i ->
            val v = FakeFormats.dateTime(Random(i.toLong()))
            assertEquals(20, v.length, "len=${v.length}, got=$v")
        }
    }

    // ========== 4. uuid 統計 ==========

    @Test
    fun uuid_1000_seeds_collision_rate_under_1_percent() {
        val uuids = (0 until 1000).map { FakeFormats.uuid(Random(it.toLong())) }
        val unique = uuids.toSet().size
        val collisions = uuids.size - unique
        assertTrue(collisions < 10, "collisions=$collisions (unique=$unique)")
    }

    @Test
    fun uuid_version_bit_always_4_over_1000_seeds() {
        repeat(1000) { i ->
            val v = FakeFormats.uuid(Random(i.toLong()))
            assertEquals('4', v[14], "version not 4 in $v (seed=$i)")
        }
    }

    @Test
    fun uuid_variant_bit_always_8_9_a_b_over_1000_seeds() {
        val allowed = setOf('8', '9', 'a', 'b')
        repeat(1000) { i ->
            val v = FakeFormats.uuid(Random(i.toLong()))
            assertTrue(v[19] in allowed, "variant=${v[19]} in $v (seed=$i)")
        }
    }

    @Test
    fun uuid_hex_chars_are_lowercase_only() {
        val re = UUID_RE
        repeat(500) { i ->
            val v = FakeFormats.uuid(Random(i.toLong()))
            assertTrue(re.matches(v), "uuid format broken: $v")
        }
    }

    @Test
    fun uuid_hyphen_positions_are_fixed() {
        repeat(500) { i ->
            val v = FakeFormats.uuid(Random(i.toLong()))
            assertEquals(36, v.length, "len=${v.length}: $v")
            assertEquals('-', v[8], "pos 8: $v")
            assertEquals('-', v[13], "pos 13: $v")
            assertEquals('-', v[18], "pos 18: $v")
            assertEquals('-', v[23], "pos 23: $v")
            assertEquals(4, v.count { it == '-' }, "hyphens: $v")
        }
    }

    // ========== 5. hostname / email / url ==========

    @Test
    fun hostname_tld_is_one_of_expected_set() {
        val expected = setOf("com", "io", "dev", "net", "org", "example")
        repeat(500) { i ->
            val v = FakeFormats.hostname(Random(i.toLong()))
            val tld = v.substringAfterLast(".")
            assertTrue(tld in expected, "tld=$tld in $v")
        }
    }

    @Test
    fun email_local_part_is_lowercase_letters_only() {
        repeat(500) { i ->
            val v = FakeFormats.email(Random(i.toLong()))
            val local = v.substringBefore("@")
            assertTrue(local.all { it in 'a'..'z' }, "local=$local in $v")
            assertTrue(local.isNotEmpty(), "local empty: $v")
        }
    }

    @Test
    fun url_path_length_is_3_to_6_lowercase_letters() {
        repeat(500) { i ->
            val v = FakeFormats.url(Random(i.toLong()))
            val path = v.substringAfterLast("/")
            assertTrue(path.length in 3..6, "path length=${path.length}: $path in $v")
            assertTrue(path.all { it in 'a'..'z' }, "path non-lowercase: $v")
        }
    }

    @Test
    fun url_scheme_distribution_http_and_https_balanced() {
        var http = 0
        var https = 0
        for (i in 0 until 1000) {
            val v = FakeFormats.url(Random(i.toLong()))
            when (v.substringBefore("://")) {
                "http" -> http++
                "https" -> https++
                else -> throw AssertionError("unexpected scheme in $v")
            }
        }
        assertTrue(http in 300..700, "http=$http (expected ~500)")
        assertTrue(https in 300..700, "https=$https (expected ~500)")
    }

    @Test
    fun email_has_no_fullwidth_or_non_ascii_chars() {
        repeat(500) { i ->
            val v = FakeFormats.email(Random(i.toLong()))
            assertTrue(v.all { it.code in 0..127 }, "non-ascii in $v")
            assertTrue(v.all { it in 'a'..'z' || it == '@' || it == '.' }, "unexpected char in $v")
        }
    }

    // ========== 6. ipv4 / ipv6 境界 ==========

    @Test
    fun ipv4_octet_values_cover_at_least_250_distinct_values_over_10000_seeds() {
        val octets = mutableSetOf<Int>()
        for (i in 0 until 10000) {
            val v = FakeFormats.ipv4(Random(i.toLong()))
            v.split(".").forEach { octets.add(it.toInt()) }
            if (octets.size >= 256) break
        }
        assertTrue(octets.size >= 250, "distinct octets=${octets.size}")
        octets.forEach { assertTrue(it in 0..255, "octet out of range: $it") }
    }

    @Test
    fun ipv6_blocks_in_0000_to_ffff_range() {
        repeat(1000) { i ->
            val v = FakeFormats.ipv6(Random(i.toLong()))
            v.split(":").forEach { block ->
                val n = block.toInt(16)
                assertTrue(n in 0..0xFFFF, "block=$block (value=$n) in $v")
            }
        }
    }

    @Test
    fun ipv4_octet_digit_counts_vary_1_to_3() {
        val widths = mutableSetOf<Int>()
        for (i in 0 until 10000) {
            val v = FakeFormats.ipv4(Random(i.toLong()))
            v.split(".").forEach { widths.add(it.length) }
            if (widths.size == 3) break
        }
        assertEquals(setOf(1, 2, 3), widths, "width set=$widths (expected 1,2,3)")
    }

    @Test
    fun ipv6_each_block_is_always_4_hex_digits_padded() {
        val re = IPV6_RE
        repeat(2000) { i ->
            val v = FakeFormats.ipv6(Random(i.toLong()))
            assertTrue(re.matches(v), "format broken: $v")
            v.split(":").forEach { b ->
                assertEquals(4, b.length, "block=$b in $v")
            }
        }
    }

    // ========== 7. base64 境界 ==========

    @Test
    fun base64_byteLength_0_is_empty_string() {
        val v = FakeFormats.base64(Random(0), byteLength = 0)
        assertEquals("", v)
    }

    @Test
    fun base64_byteLength_1_length_4_and_two_equals() {
        val v = FakeFormats.base64(Random(11), byteLength = 1)
        assertEquals(4, v.length)
        assertTrue(v.endsWith("=="), "should end with ==, got=$v")
    }

    @Test
    fun base64_byteLength_2_length_4_and_one_equal() {
        val v = FakeFormats.base64(Random(11), byteLength = 2)
        assertEquals(4, v.length)
        assertTrue(v.endsWith("=") && !v.endsWith("=="), "should end with single =, got=$v")
    }

    @Test
    fun base64_byteLength_3_length_4_and_zero_padding() {
        val v = FakeFormats.base64(Random(11), byteLength = 3)
        assertEquals(4, v.length)
        assertEquals(0, v.count { it == '=' })
    }

    @Test
    fun base64_byteLength_4_length_8_and_two_equals() {
        val v = FakeFormats.base64(Random(11), byteLength = 4)
        assertEquals(8, v.length)
        assertTrue(v.endsWith("=="), "got=$v")
    }

    @Test
    fun base64_byteLength_5_length_8_and_one_equal() {
        val v = FakeFormats.base64(Random(11), byteLength = 5)
        assertEquals(8, v.length)
        assertTrue(v.endsWith("=") && !v.endsWith("=="), "got=$v")
    }

    @Test
    fun base64_byteLength_6_length_8_and_no_padding() {
        val v = FakeFormats.base64(Random(11), byteLength = 6)
        assertEquals(8, v.length)
        assertEquals(0, v.count { it == '=' })
    }

    @Test
    fun base64_byteLength_1000_length_1336() {
        val v = FakeFormats.base64(Random(11), byteLength = 1000)
        assertEquals(1336, v.length)
    }

    @Test
    fun base64_padding_only_at_end_never_in_middle() {
        for (i in 0 until 200) {
            for (bl in 1..10) {
                val v = FakeFormats.base64(Random(i.toLong()), byteLength = bl)
                val firstEq = v.indexOf('=')
                if (firstEq != -1) {
                    // everything from firstEq to end must also be '='
                    assertTrue(
                        v.substring(firstEq).all { it == '=' },
                        "= found mid-string in $v (seed=$i, bl=$bl)",
                    )
                }
            }
        }
    }

    @Test
    fun base64_byteLength_10000_works_without_exception() {
        val v = FakeFormats.base64(Random(7), byteLength = 10000)
        val expected = ((10000 + 2) / 3) * 4
        assertEquals(expected, v.length)
        assertTrue(v.all { it in B64_ALPHA || it == '=' }, "non-b64 char found")
    }

    // ========== 8. word / password 境界 ==========

    @Test
    fun word_min_0_max_0_returns_empty_string() {
        val v = FakeFormats.word(Random(0), minLength = 0, maxLength = 0)
        assertEquals("", v)
    }

    @Test
    fun word_min_1_max_1_returns_single_char() {
        repeat(100) { i ->
            val v = FakeFormats.word(Random(i.toLong()), minLength = 1, maxLength = 1)
            assertEquals(1, v.length)
            assertTrue(v[0] in 'a'..'z')
        }
    }

    @Test
    fun word_min_100_max_100_returns_100_chars() {
        repeat(20) { i ->
            val v = FakeFormats.word(Random(i.toLong()), minLength = 100, maxLength = 100)
            assertEquals(100, v.length)
            assertTrue(v.all { it in 'a'..'z' })
        }
    }

    @Test
    fun word_min_0_max_10_covers_all_lengths_0_to_10() {
        val lens = (0 until 1000).map {
            FakeFormats.word(Random(it.toLong()), minLength = 0, maxLength = 10).length
        }.toSet()
        assertEquals((0..10).toSet(), lens, "missing lengths: got=$lens")
    }

    @Test
    fun word_min_5_max_5_always_yields_5_chars() {
        repeat(500) { i ->
            val v = FakeFormats.word(Random(i.toLong()), minLength = 5, maxLength = 5)
            assertEquals(5, v.length)
        }
    }

    @Test
    fun word_bulk_generation_all_lowercase_letters() {
        repeat(2000) { i ->
            val v = FakeFormats.word(Random(i.toLong()))
            assertTrue(v.all { it in 'a'..'z' }, "non-lowercase in $v (seed=$i)")
        }
    }

    @Test
    fun word_min_greater_than_max_throws_illegal_argument() {
        assertFailsWith<IllegalArgumentException> {
            FakeFormats.word(Random(0), minLength = 10, maxLength = 3)
        }
    }

    @Test
    fun word_negative_minLength_throws_illegal_argument() {
        assertFailsWith<IllegalArgumentException> {
            FakeFormats.word(Random(0), minLength = -5, maxLength = 10)
        }
    }

    @Test
    fun password_default_length_in_range_10_to_14_over_many_seeds() {
        val lens = (0 until 1000).map { FakeFormats.password(Random(it.toLong())).length }.toSet()
        lens.forEach { assertTrue(it in 10..14, "len=$it out of range") }
        // Coverage: all 5 lengths should appear
        assertEquals((10..14).toSet(), lens, "missing lengths: $lens")
    }

    // ========== 9. Fake ファサード一貫性 ==========

    @Test
    fun fake_date_parity_over_100_seeds() {
        repeat(100) { i ->
            assertEquals(
                FakeFormats.date(Random(i.toLong())),
                Fake.date(Random(i.toLong())),
                "seed=$i",
            )
        }
    }

    @Test
    fun fake_uuid_parity_over_100_seeds() {
        repeat(100) { i ->
            assertEquals(
                FakeFormats.uuid(Random(i.toLong())),
                Fake.uuid(Random(i.toLong())),
                "seed=$i",
            )
        }
    }

    @Test
    fun fake_regex_parity_with_RegexValueGenerator() {
        val patterns = listOf("[a-z]{3,5}", "\\d{4}", "[A-F0-9]{2}-[A-F0-9]{2}", "x+y?z")
        for (p in patterns) {
            for (i in 0..20) {
                assertEquals(
                    RegexValueGenerator.generate(p, Random(i.toLong())),
                    Fake.regex(p, Random(i.toLong())),
                    "pattern=$p seed=$i",
                )
            }
        }
    }

    @Test
    fun fake_email_parity_over_50_seeds() {
        repeat(50) { i ->
            assertEquals(
                FakeFormats.email(Random(i.toLong())),
                Fake.email(Random(i.toLong())),
                "seed=$i",
            )
        }
    }

    @Test
    fun fake_ipv4_parity_over_50_seeds() {
        repeat(50) { i ->
            assertEquals(
                FakeFormats.ipv4(Random(i.toLong())),
                Fake.ipv4(Random(i.toLong())),
                "seed=$i",
            )
        }
    }

    @Test
    fun fake_ipv6_parity_over_50_seeds() {
        repeat(50) { i ->
            assertEquals(
                FakeFormats.ipv6(Random(i.toLong())),
                Fake.ipv6(Random(i.toLong())),
                "seed=$i",
            )
        }
    }

    @Test
    fun fake_base64_parity_over_50_seeds() {
        repeat(50) { i ->
            assertEquals(
                FakeFormats.base64(Random(i.toLong()), byteLength = 32),
                Fake.base64(Random(i.toLong()), byteLength = 32),
                "seed=$i",
            )
        }
    }

    // ========== 10. 決定性の厳格確認 ==========

    @Test
    fun seven_functions_deterministic_seed_42_over_50_iterations() {
        val expectedDate = FakeFormats.date(Random(42))
        val expectedTime = FakeFormats.time(Random(42))
        val expectedDateTime = FakeFormats.dateTime(Random(42))
        val expectedUuid = FakeFormats.uuid(Random(42))
        val expectedEmail = FakeFormats.email(Random(42))
        val expectedIpv4 = FakeFormats.ipv4(Random(42))
        val expectedBase64 = FakeFormats.base64(Random(42), byteLength = 16)
        repeat(50) {
            assertEquals(expectedDate, FakeFormats.date(Random(42)))
            assertEquals(expectedTime, FakeFormats.time(Random(42)))
            assertEquals(expectedDateTime, FakeFormats.dateTime(Random(42)))
            assertEquals(expectedUuid, FakeFormats.uuid(Random(42)))
            assertEquals(expectedEmail, FakeFormats.email(Random(42)))
            assertEquals(expectedIpv4, FakeFormats.ipv4(Random(42)))
            assertEquals(expectedBase64, FakeFormats.base64(Random(42), byteLength = 16))
        }
    }

    @Test
    fun shared_random_instance_consumes_sequentially() {
        val shared = Random(42)
        val a1 = FakeFormats.uuid(shared)
        val a2 = FakeFormats.uuid(shared)
        // If consumption is sequential, a1 != a2 (with overwhelming probability)
        assertTrue(a1 != a2, "shared random yielded identical results: $a1")

        // And repeating from a fresh seed yields the same first two uuids
        val fresh = Random(42)
        val b1 = FakeFormats.uuid(fresh)
        val b2 = FakeFormats.uuid(fresh)
        assertEquals(a1, b1)
        assertEquals(a2, b2)
    }

    @Test
    fun shared_random_order_affects_output() {
        // A: date then time
        val r1 = Random(99)
        val d = FakeFormats.date(r1)
        val t = FakeFormats.time(r1)
        // B: time then date on a fresh same-seed Random
        val r2 = Random(99)
        val tFirst = FakeFormats.time(r2)
        val dSecond = FakeFormats.date(r2)
        // When ordering differs, at least one value differs
        val changed = (d != dSecond) || (t != tFirst)
        assertTrue(changed, "shared random order had no effect: d=$d t=$t tFirst=$tFirst dSecond=$dSecond")
    }

    // ========== 11. 長時間実行スモーク ==========

    @Test
    fun smoke_10000_calls_each_function_no_exception() {
        for (i in 0 until 10000) {
            val r = Random(i.toLong())
            FakeFormats.date(r)
            FakeFormats.time(r)
            FakeFormats.dateTime(r)
            FakeFormats.uuid(r)
            FakeFormats.email(r)
            FakeFormats.hostname(r)
            FakeFormats.url(r)
            FakeFormats.ipv4(r)
            FakeFormats.ipv6(r)
            FakeFormats.base64(r, byteLength = 16)
            FakeFormats.word(r)
            FakeFormats.password(r)
        }
    }

    @Test
    fun smoke_word_min_0_max_1000_over_1000_calls() {
        for (i in 0 until 1000) {
            val v = FakeFormats.word(Random(i.toLong()), minLength = 0, maxLength = 1000)
            assertTrue(v.length in 0..1000, "len=${v.length}")
            assertTrue(v.all { it in 'a'..'z' })
        }
    }

    @Test
    fun smoke_base64_varying_byteLength_1_to_200_no_exception() {
        for (bl in 1..200) {
            val v = FakeFormats.base64(Random(bl.toLong()), byteLength = bl)
            val expected = ((bl + 2) / 3) * 4
            assertEquals(expected, v.length, "byteLength=$bl")
        }
    }

    private companion object {
        const val B64_ALPHA = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val UUID_RE = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
        val IPV6_RE = Regex("^[0-9a-f]{4}(:[0-9a-f]{4}){7}$")
    }
}
