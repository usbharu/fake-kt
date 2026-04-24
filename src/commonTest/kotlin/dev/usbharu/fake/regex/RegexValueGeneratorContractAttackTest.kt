package dev.usbharu.fake.regex

import dev.usbharu.fake.Fake
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RegexValueGeneratorContractAttackTest {

    private fun gen(pattern: String, seed: Long, maxRepeat: Int = 5): String =
        RegexValueGenerator.generate(pattern, Random(seed), maxRepeat)

    @Test
    fun generated_values_match_supported_regex_subset() {
        val patterns = listOf(
            "^[A-Z]{2}\\d{3}$",
            "^(?:cat|dog|fox)-[a-z]{1,4}\\.(?:com|net)$",
            "^[A-F0-9]{8}-[a-f0-9]{4}$",
            "^(ab|cd){2,4}x?$",
            "^[\\w]{3}\\s[\\D]{2}$",
        )

        for (pattern in patterns) {
            val regex = Regex(pattern)
            repeat(200) { seed ->
                val value = gen(pattern, seed.toLong(), maxRepeat = 4)
                assertTrue(regex.matches(value), "pattern=$pattern seed=$seed value=\"$value\"")
            }
        }
    }

    @Test
    fun max_repeat_zero_keeps_unbounded_quantifiers_finite_and_predictable() {
        repeat(20) { seed ->
            assertEquals("", gen("a*", seed.toLong(), maxRepeat = 0))
            assertEquals("a", gen("a+", seed.toLong(), maxRepeat = 0))
            assertEquals("aaa", gen("a{3,}", seed.toLong(), maxRepeat = 0))
            assertEquals("abab", gen("(ab){2,}", seed.toLong(), maxRepeat = 0))
        }
    }

    @Test
    fun max_repeat_zero_on_alternation_does_not_consume_extra_randomness() {
        val pattern = "(?:ab|cd)+[0-9]{2,}"
        val left = Random(98765)
        val right = Random(98765)

        val direct = RegexValueGenerator.generate(pattern, left, maxRepeat = 0)
        val facade = Fake.regex(pattern, right, maxRepeat = 0)

        assertEquals(direct, facade)
        assertEquals(left.nextInt(), right.nextInt(), "facade consumed a different random sequence")
        assertTrue(Regex("^(?:ab|cd)[0-9]{2}$").matches(facade), "value=\"$facade\"")
    }

    @Test
    fun open_upper_bound_respects_custom_max_repeat_exactly_at_edges() {
        repeat(100) { seed ->
            val value = gen("z{2,}", seed.toLong(), maxRepeat = 1)
            assertTrue(value.length in 2..3, "seed=$seed len=${value.length}")
            assertTrue(value.all { it == 'z' }, "seed=$seed value=\"$value\"")
        }
    }

    @Test
    fun printable_negated_classes_never_emit_excluded_characters() {
        repeat(500) { seed ->
            val value = gen("[^A-Z0-9]{8}", seed.toLong())
            assertEquals(8, value.length)
            assertTrue(value.none { it in 'A'..'Z' || it in '0'..'9' }, "seed=$seed value=\"$value\"")
            assertTrue(value.all { it in ' '..'~' }, "seed=$seed value=\"$value\"")
        }
    }
}
