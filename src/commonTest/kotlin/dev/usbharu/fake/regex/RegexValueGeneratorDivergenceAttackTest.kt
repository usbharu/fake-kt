package dev.usbharu.fake.regex

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RegexValueGeneratorDivergenceAttackTest {

    private fun gen(pattern: String, seed: Long = 0, maxRepeat: Int = 5): String =
        RegexValueGenerator.generate(pattern, Random(seed), maxRepeat)

    @Test
    fun invalid_patterns_rejected_by_kotlin_regex_are_still_best_effort_generated() {
        val cases = listOf(
            "[]" to "",
            "[z-a]" to "z",
            "[^]" to null,
            "a{3,1}" to "aaa",
            "a{,3}" to null,
        )

        for ((pattern, exact) in cases) {
            val native = runCatching { Regex(pattern) }
            assertTrue(native.isFailure, "Kotlin Regex unexpectedly accepted pattern=$pattern")

            repeat(10) { seed ->
                val value = gen(pattern, seed.toLong())
                if (exact != null) {
                    assertEquals(exact, value, "pattern=$pattern seed=$seed")
                }
            }
        }
    }

    @Test
    fun lookahead_is_removed_even_when_it_would_make_the_native_regex_fail() {
        val cases = listOf(
            "(?=abc)xyz" to "xyz",
            "(?!xyz)xyz" to "xyz",
            "foo(?=bar)baz" to "foobaz",
            "foo(?!baz)baz" to "foobaz",
        )

        for ((pattern, expected) in cases) {
            val native = Regex(pattern)
            repeat(10) { seed ->
                val value = gen(pattern, seed.toLong())
                assertEquals(expected, value, "pattern=$pattern seed=$seed")
                assertTrue(!native.matches(value), "generator output unexpectedly matched native Regex: $pattern -> $value")
            }
        }
    }

    @Test
    fun lookbehind_is_removed_even_when_required_context_is_missing() {
        val cases = listOf(
            "(?<=abc)xyz" to "xyz",
            "foo(?<=bar)baz" to "foobaz",
        )

        for ((pattern, expected) in cases) {
            val native = Regex(pattern)
            repeat(10) { seed ->
                val value = gen(pattern, seed.toLong())
                assertEquals(expected, value, "pattern=$pattern seed=$seed")
                assertTrue(!native.matches(value), "generator output unexpectedly matched native Regex: $pattern -> $value")
            }
        }
    }

    @Test
    fun boundary_tokens_are_removed_even_when_combination_is_unsatisfiable() {
        val cases = listOf(
            "x\\b\\By" to "xy",
            "\\b\\B" to "",
        )

        for ((pattern, expected) in cases) {
            val native = Regex(pattern)
            repeat(10) { seed ->
                val value = gen(pattern, seed.toLong())
                assertEquals(expected, value, "pattern=$pattern seed=$seed")
                assertTrue(!native.matches(value), "generator output unexpectedly matched native Regex: $pattern -> $value")
            }
        }
    }

    @Test
    fun inline_case_insensitive_flag_is_syntactically_skipped_not_semantically_applied() {
        val pattern = "(?i)[a-z]{4}"
        val native = Regex(pattern)

        repeat(200) { seed ->
            val value = gen(pattern, seed.toLong())
            assertTrue(native.matches(value), "generator should still produce a native-compatible lowercase value: $value")
            assertTrue(value.all { it in 'a'..'z' }, "case-insensitive flag should not widen generated chars: $value")
        }
    }

    @Test
    fun generator_extensions_do_not_leak_into_contract_checked_subset() {
        val compatiblePattern = "[A-Z]{2}\\d{2}"
        val native = Regex("^$compatiblePattern$")

        repeat(100) { seed ->
            val value = gen(compatiblePattern, seed.toLong())
            assertTrue(native.matches(value), "compatible subset drifted: seed=$seed value=$value")
        }
    }
}
