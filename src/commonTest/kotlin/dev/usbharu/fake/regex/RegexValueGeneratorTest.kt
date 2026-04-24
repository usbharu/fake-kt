package dev.usbharu.fake.regex

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RegexValueGeneratorTest {

    @Test
    fun literal_pattern_returns_itself() {
        repeat(10) {
            assertEquals("hello", RegexValueGenerator.generate("hello", Random(it.toLong())))
        }
    }

    @Test
    fun digit_and_word_classes_match() {
        val patterns = listOf(
            "\\d{3}" to Regex("^\\d{3}$"),
            "\\d{3}-\\d{4}" to Regex("^\\d{3}-\\d{4}$"),
            "[A-Z]{2}" to Regex("^[A-Z]{2}$"),
            "^0\\d{1,3}-\\d{2,4}-\\d{4}$" to Regex("^0\\d{1,3}-\\d{2,4}-\\d{4}$"),
            "[a-f0-9]{8}" to Regex("^[a-f0-9]{8}$"),
            "\\w{5,10}" to Regex("^\\w{5,10}$"),
        )
        for ((pattern, check) in patterns) {
            repeat(20) { i ->
                val value = RegexValueGenerator.generate(pattern, Random(i.toLong()))
                assertTrue(
                    check.matches(value),
                    "pattern=$pattern, value=$value, seed=$i",
                )
            }
        }
    }

    @Test
    fun alternation_picks_one_branch() {
        val produced = (0 until 50).map {
            RegexValueGenerator.generate("cat|dog|fish", Random(it.toLong()))
        }.toSet()
        assertTrue(produced.all { it in setOf("cat", "dog", "fish") })
        assertTrue(produced.size >= 2, "expected variety, got $produced")
    }

    @Test
    fun optional_quantifier_is_zero_or_one() {
        val results = (0 until 20).map {
            RegexValueGenerator.generate("colou?r", Random(it.toLong()))
        }.toSet()
        assertEquals(setOf("color", "colour"), results.filter { it in setOf("color", "colour") }.toSet())
    }

    @Test
    fun repeat_star_respects_maxRepeat() {
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("a*", Random(i.toLong()), maxRepeat = 3)
            assertTrue(value.length in 0..3, "len=${value.length}, got=$value")
            assertTrue(value.all { it == 'a' })
        }
    }

    @Test
    fun repeat_plus_is_at_least_one() {
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("a+", Random(i.toLong()), maxRepeat = 4)
            assertTrue(value.isNotEmpty() && value.length <= 5)
        }
    }

    @Test
    fun brace_range_respects_bounds() {
        repeat(30) { i ->
            val value = RegexValueGenerator.generate("x{2,5}", Random(i.toLong()))
            assertTrue(value.length in 2..5, "length=${value.length}")
        }
    }

    @Test
    fun character_class_range() {
        val re = Regex("^[a-c]+$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("[a-c]+", Random(i.toLong()), maxRepeat = 6)
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun negated_character_class_excludes_listed_chars() {
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("[^0-9]{3}", Random(i.toLong()))
            assertEquals(3, value.length)
            assertTrue(value.none { it in '0'..'9' }, "value=$value")
        }
    }

    @Test
    fun escaped_dot_is_literal_dot() {
        repeat(5) { i ->
            val value = RegexValueGenerator.generate("a\\.b", Random(i.toLong()))
            assertEquals("a.b", value)
        }
    }

    @Test
    fun non_capturing_group_accepted() {
        val re = Regex("^(?:ab|cd){2}$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("(?:ab|cd){2}", Random(i.toLong()))
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun same_seed_is_deterministic() {
        val a = RegexValueGenerator.generate("[a-z]{5,10}", Random(123))
        val b = RegexValueGenerator.generate("[a-z]{5,10}", Random(123))
        assertEquals(a, b)
    }

    @Test
    fun lazy_quantifier_is_equivalent_to_greedy() {
        // `a*?` のうしろに `b` を置くと `b` が確実に出ることで遅延修飾子を食えているか判別できる。
        val re = Regex("^a*b$")
        repeat(30) { i ->
            val value = RegexValueGenerator.generate("a*?b", Random(i.toLong()), maxRepeat = 3)
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun possessive_quantifier_is_equivalent_to_greedy() {
        val re = Regex("^a+b$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("a++b", Random(i.toLong()), maxRepeat = 3)
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun named_group_java_style() {
        val re = Regex("^[a-z]{3}$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("(?<letters>[a-z]{3})", Random(i.toLong()))
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun named_group_python_style() {
        val re = Regex("^\\d{4}$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("(?P<year>\\d{4})", Random(i.toLong()))
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun inline_flag_is_ignored() {
        val re = Regex("^[a-z]{3}$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("(?i)[a-z]{3}", Random(i.toLong()))
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun flag_group_parses_inner() {
        val re = Regex("^[a-z]{2}$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("(?i:[a-z]{2})", Random(i.toLong()))
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun lookahead_is_skipped_by_generator() {
        // 実際の Regex では `(?=abc)xyz` は "xyz" にマッチしない。
        val value = RegexValueGenerator.generate("(?=abc)xyz", Random(0))
        assertEquals("xyz", value)
    }

    @Test
    fun lookbehind_is_skipped_by_generator() {
        // 実際の Regex では `(?<=abc)xyz` は単独の "xyz" にマッチしない。
        val value = RegexValueGenerator.generate("(?<=abc)xyz", Random(0))
        assertEquals("xyz", value)
    }

    @Test
    fun comment_group_is_skipped() {
        val value = RegexValueGenerator.generate("(?#this is a comment)hi", Random(0))
        assertEquals("hi", value)
    }

    @Test
    fun hex_escape_emits_exact_codepoint() {
        // \x41 == 'A'
        repeat(5) { i ->
            val value = RegexValueGenerator.generate("\\x41{3}", Random(i.toLong()))
            assertEquals("AAA", value)
        }
    }

    @Test
    fun unicode_escape_emits_exact_codepoint() {
        // あ == 'あ'
        repeat(5) { i ->
            val value = RegexValueGenerator.generate("\\u3042", Random(i.toLong()))
            assertEquals("あ", value)
        }
    }

    @Test
    fun literal_quote_treats_body_as_verbatim() {
        repeat(5) { i ->
            val value = RegexValueGenerator.generate("\\Qa.b*c?\\E", Random(i.toLong()))
            assertEquals("a.b*c?", value)
        }
    }

    @Test
    fun literal_quote_without_end_consumes_rest() {
        val value = RegexValueGenerator.generate("\\Qhello", Random(0))
        assertEquals("hello", value)
    }

    @Test
    fun extra_anchors_are_zero_width() {
        repeat(5) { i ->
            assertEquals("x", RegexValueGenerator.generate("\\Ax\\Z", Random(i.toLong())))
            assertEquals("x", RegexValueGenerator.generate("\\bx\\b", Random(i.toLong())))
        }
    }

    @Test
    fun hex_escape_inside_char_class() {
        val re = Regex("^[AB]+$")
        repeat(10) { i ->
            val value = RegexValueGenerator.generate("[\\x41\\x42]+", Random(i.toLong()), maxRepeat = 3)
            assertTrue(re.matches(value), "value=$value")
        }
    }
}
