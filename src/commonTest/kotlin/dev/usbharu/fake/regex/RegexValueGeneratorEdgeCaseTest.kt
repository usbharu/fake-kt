package dev.usbharu.fake.regex

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * RegexValueGenerator のエッジケース・境界値・不正入力・マルチバイト文字などに
 * 焦点を当てたテスト集。
 *
 * 不正な正規表現や lookaround / anchor の best-effort 処理も含むため、このファイルの
 * すべての pattern が Kotlin の Regex と同じ意味を持つわけではない。実際の Regex と
 * 一致すべき subset は RegexValueGeneratorContractAttackTest で検証する。
 */
class RegexValueGeneratorEdgeCaseTest {

    // ---------------------------------------------------------------------
    // 1. 空入力・空パターン
    // ---------------------------------------------------------------------

    @Test
    fun empty_pattern_returns_empty_string() {
        repeat(5) { i ->
            assertEquals("", RegexValueGenerator.generate("", Random(i.toLong())))
        }
    }

    @Test
    fun empty_group_returns_empty_string() {
        repeat(5) { i ->
            assertEquals("", RegexValueGenerator.generate("()", Random(i.toLong())))
        }
    }

    @Test
    fun empty_noncapturing_group_returns_empty_string() {
        repeat(5) { i ->
            assertEquals("", RegexValueGenerator.generate("(?:)", Random(i.toLong())))
        }
    }

    @Test
    fun alternation_with_trailing_empty_branch_may_be_empty_or_a() {
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("a|", Random(i.toLong()))
            assertTrue(value == "" || value == "a", "value=$value")
        }
    }

    @Test
    fun alternation_with_leading_empty_branch_may_be_empty_or_a() {
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("|a", Random(i.toLong()))
            assertTrue(value == "" || value == "a", "value=$value")
        }
    }

    @Test
    fun alternation_with_only_pipe_returns_empty() {
        repeat(5) { i ->
            assertEquals("", RegexValueGenerator.generate("|", Random(i.toLong())))
        }
    }

    // ---------------------------------------------------------------------
    // 2. 量指定子の境界
    // ---------------------------------------------------------------------

    @Test
    fun brace_zero_emits_empty() {
        repeat(5) { i ->
            assertEquals("", RegexValueGenerator.generate("a{0}", Random(i.toLong())))
        }
    }

    @Test
    fun brace_zero_zero_emits_empty() {
        repeat(5) { i ->
            assertEquals("", RegexValueGenerator.generate("a{0,0}", Random(i.toLong())))
        }
    }

    @Test
    fun brace_equal_min_max_emits_exact_count() {
        repeat(5) { i ->
            assertEquals("aaaaa", RegexValueGenerator.generate("a{5,5}", Random(i.toLong())))
        }
    }

    @Test
    fun invalid_reversed_brace_range_is_clamped_by_generator() {
        // Kotlin Regex では不正な `{3,1}` だが、generator は max := max(min, m) = 3 にして
        // 結果として `a{3,3}` と同等になるはず。
        repeat(10) { i ->
            val value = RegexValueGenerator.generate("a{3,1}", Random(i.toLong()))
            assertEquals("aaa", value, "seed=$i")
        }
    }

    @Test
    fun brace_open_upper_uses_min_plus_maxRepeat() {
        // `a{3,}` は min=3, max=3+maxRepeat で打ち切られる。
        repeat(30) { i ->
            val value = RegexValueGenerator.generate("a{3,}", Random(i.toLong()), maxRepeat = 4)
            assertTrue(value.length in 3..7, "seed=$i length=${value.length}")
            assertTrue(value.all { it == 'a' })
        }
    }

    @Test
    fun invalid_leading_comma_brace_is_generator_extension() {
        // Kotlin Regex では不正な `a{,3}` だが、generator は min=0, max=3 として扱う。
        repeat(30) { i ->
            val value = RegexValueGenerator.generate("a{,3}", Random(i.toLong()))
            assertTrue(value.length in 0..3, "seed=$i length=${value.length}")
            assertTrue(value.all { it == 'a' })
        }
    }

    // ---------------------------------------------------------------------
    // 3. 文字クラスの境界
    // ---------------------------------------------------------------------

    @Test
    fun invalid_empty_char_class_produces_empty_string() {
        // Kotlin Regex では不正な `[]` だが、generator の Literal(empty) は空文字列として emit される。
        repeat(5) { i ->
            assertEquals("", RegexValueGenerator.generate("[]", Random(i.toLong())))
        }
    }

    @Test
    fun single_char_class_always_emits_that_char() {
        repeat(5) { i ->
            assertEquals("a", RegexValueGenerator.generate("[a]", Random(i.toLong())))
        }
    }

    @Test
    fun invalid_reversed_range_char_class_emits_start_only() {
        // Kotlin Regex では不正な `[z-a]` だが、generator は start のみを追加する。
        repeat(10) { i ->
            assertEquals("z", RegexValueGenerator.generate("[z-a]", Random(i.toLong())))
        }
    }

    @Test
    fun escaped_hyphen_in_char_class_is_literal_hyphen() {
        repeat(5) { i ->
            assertEquals("-", RegexValueGenerator.generate("[\\-]", Random(i.toLong())))
        }
    }

    @Test
    fun trailing_hyphen_in_char_class_is_literal_hyphen() {
        // `[a-]` は `a` と `-` が入る。
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("[a-]", Random(i.toLong()))
            assertTrue(value == "a" || value == "-", "value=$value")
        }
    }

    @Test
    fun leading_hyphen_in_char_class_is_literal_hyphen() {
        // `[-a]` は `-` と `a`。
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("[-a]", Random(i.toLong()))
            assertTrue(value == "a" || value == "-", "value=$value")
        }
    }

    @Test
    fun invalid_negated_empty_char_class_produces_any_printable() {
        // Kotlin Regex では不正な `[^]` だが、generator では PRINTABLE_ASCII として扱う。
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("[^]", Random(i.toLong()))
            assertEquals(1, value.length)
            assertTrue(value[0] in ' '..'~', "value=$value")
        }
    }

    // ---------------------------------------------------------------------
    // 4. エスケープの網羅
    // ---------------------------------------------------------------------

    @Test
    fun escaped_backslash_is_literal_backslash() {
        repeat(5) { i ->
            assertEquals("\\", RegexValueGenerator.generate("\\\\", Random(i.toLong())))
        }
    }

    @Test
    fun escaped_slash_is_literal_slash() {
        repeat(5) { i ->
            assertEquals("/", RegexValueGenerator.generate("\\/", Random(i.toLong())))
        }
    }

    @Test
    fun escaped_braces_are_literal() {
        repeat(5) { i ->
            assertEquals("{", RegexValueGenerator.generate("\\{", Random(i.toLong())))
            assertEquals("}", RegexValueGenerator.generate("\\}", Random(i.toLong())))
        }
    }

    @Test
    fun escaped_parentheses_are_literal() {
        repeat(5) { i ->
            assertEquals("(", RegexValueGenerator.generate("\\(", Random(i.toLong())))
            assertEquals(")", RegexValueGenerator.generate("\\)", Random(i.toLong())))
        }
    }

    @Test
    fun escaped_brackets_are_literal() {
        repeat(5) { i ->
            assertEquals("[", RegexValueGenerator.generate("\\[", Random(i.toLong())))
            assertEquals("]", RegexValueGenerator.generate("\\]", Random(i.toLong())))
        }
    }

    @Test
    fun escaped_pipe_is_literal() {
        repeat(5) { i ->
            assertEquals("|", RegexValueGenerator.generate("\\|", Random(i.toLong())))
        }
    }

    @Test
    fun escaped_quantifier_metas_are_literal() {
        repeat(5) { i ->
            assertEquals("+", RegexValueGenerator.generate("\\+", Random(i.toLong())))
            assertEquals("*", RegexValueGenerator.generate("\\*", Random(i.toLong())))
            assertEquals("?", RegexValueGenerator.generate("\\?", Random(i.toLong())))
        }
    }

    @Test
    fun escaped_dot_is_literal_dot_edge() {
        repeat(5) { i ->
            assertEquals(".", RegexValueGenerator.generate("\\.", Random(i.toLong())))
        }
    }

    // ---------------------------------------------------------------------
    // 5. 16進/Unicodeエスケープの不正形
    // ---------------------------------------------------------------------

    @Test
    fun hex_escape_with_no_digits_falls_back_to_literal_x() {
        // `\x` のあとに 16 進が無いので `x` 扱いになるはず。
        repeat(5) { i ->
            assertEquals("x", RegexValueGenerator.generate("\\x", Random(i.toLong())))
        }
    }

    @Test
    fun hex_escape_with_non_hex_digits_falls_back_to_x_then_literals() {
        // `\xZZ` は 16 進として読めないので `x` 扱い、残り `ZZ` はリテラル。
        repeat(5) { i ->
            assertEquals("xZZ", RegexValueGenerator.generate("\\xZZ", Random(i.toLong())))
        }
    }

    @Test
    fun hex_escape_with_only_one_digit_falls_back() {
        // `\x4` は 2 桁に満たないので `x` + `4`。
        repeat(5) { i ->
            assertEquals("x4", RegexValueGenerator.generate("\\x4", Random(i.toLong())))
        }
    }

    @Test
    fun unicode_escape_with_bad_digits_falls_back_to_literal_u() {
        // `\uXYZA` は 16 進不可 → `u` + `XYZA`。
        repeat(5) { i ->
            assertEquals("uXYZA", RegexValueGenerator.generate("\\uXYZA", Random(i.toLong())))
        }
    }

    @Test
    fun unicode_escape_with_too_few_digits_falls_back() {
        // `\u12` は 4 桁に満たないので `u` + `12`。
        repeat(5) { i ->
            assertEquals("u12", RegexValueGenerator.generate("\\u12", Random(i.toLong())))
        }
    }

    // ---------------------------------------------------------------------
    // 6. \Q...\E の変則
    // ---------------------------------------------------------------------

    @Test
    fun empty_literal_quote_returns_empty() {
        repeat(5) { i ->
            assertEquals("", RegexValueGenerator.generate("\\Q\\E", Random(i.toLong())))
        }
    }

    @Test
    fun unterminated_literal_quote_consumes_rest() {
        repeat(5) { i ->
            assertEquals("hello", RegexValueGenerator.generate("\\Qhello", Random(i.toLong())))
        }
    }

    @Test
    fun literal_quote_with_embedded_backslash_preserves_it() {
        // 内部の `\` はそのまま出力されるはず（メタ文字ではなく verbatim）。
        repeat(5) { i ->
            assertEquals("a\\b", RegexValueGenerator.generate("\\Qa\\b\\E", Random(i.toLong())))
        }
    }

    // ---------------------------------------------------------------------
    // 7. 不一致カッコ
    // ---------------------------------------------------------------------

    @Test
    fun unmatched_open_paren_does_not_throw() {
        // best-effort。空文字列を返すはず。
        repeat(5) { i ->
            assertEquals("", RegexValueGenerator.generate("(", Random(i.toLong())))
        }
    }

    @Test
    fun trailing_close_paren_is_treated_as_literal() {
        // トップレベルの stray `)` はリテラル `)` として扱う（best-effort）。
        repeat(5) { i ->
            assertEquals("abc)", RegexValueGenerator.generate("abc)", Random(i.toLong())))
        }
    }

    @Test
    fun unterminated_group_does_not_throw() {
        repeat(5) { i ->
            assertEquals("abc", RegexValueGenerator.generate("(abc", Random(i.toLong())))
        }
    }

    // ---------------------------------------------------------------------
    // 8. 深いネスト
    // ---------------------------------------------------------------------

    @Test
    fun deeply_nested_group_is_literal_a() {
        repeat(5) { i ->
            assertEquals("a", RegexValueGenerator.generate("((((a))))", Random(i.toLong())))
        }
    }

    @Test
    fun chained_nested_groups_concatenate() {
        repeat(5) { i ->
            assertEquals("abcd", RegexValueGenerator.generate("(a(b(c(d))))", Random(i.toLong())))
        }
    }

    @Test
    fun deeply_nested_alternation() {
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("(((a|b)))", Random(i.toLong()))
            assertTrue(value == "a" || value == "b", "value=$value")
        }
    }

    // ---------------------------------------------------------------------
    // 9. 大きなアルタネーション
    // ---------------------------------------------------------------------

    @Test
    fun large_alternation_all_branches_reachable() {
        val branches = (0..11).map { "x$it" }
        val pattern = branches.joinToString("|")
        val produced = (0 until 50).map {
            RegexValueGenerator.generate(pattern, Random(it.toLong()))
        }.toSet()
        assertTrue(produced.all { it in branches }, "produced=$produced")
        assertTrue(produced.size >= 5, "expected variety, got $produced")
    }

    @Test
    fun many_pipes_preserves_every_option() {
        val pattern = "a|b|c|d|e|f|g|h|i|j|k|l"
        repeat(40) { i ->
            val value = RegexValueGenerator.generate(pattern, Random(i.toLong()))
            assertEquals(1, value.length)
            assertTrue(value[0] in 'a'..'l', "value=$value")
        }
    }

    @Test
    fun large_alternation_with_groups() {
        val pattern = "(aa)|(bb)|(cc)|(dd)|(ee)|(ff)|(gg)|(hh)|(ii)|(jj)|(kk)"
        val allowed = setOf("aa", "bb", "cc", "dd", "ee", "ff", "gg", "hh", "ii", "jj", "kk")
        repeat(40) { i ->
            val value = RegexValueGenerator.generate(pattern, Random(i.toLong()))
            assertTrue(value in allowed, "value=$value")
        }
    }

    // ---------------------------------------------------------------------
    // 10. 量指定子 + グループ
    // ---------------------------------------------------------------------

    @Test
    fun group_with_fixed_repeat() {
        val re = Regex("^(ab){3}$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("(ab){3}", Random(i.toLong()))
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun grouped_alternation_with_plus() {
        val re = Regex("^(ab|cd)+$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("(ab|cd)+", Random(i.toLong()), maxRepeat = 3)
            assertTrue(re.matches(value), "value=$value")
            assertTrue(value.isNotEmpty())
        }
    }

    @Test
    fun noncapturing_group_with_range() {
        val re = Regex("^(?:a|b){2,4}$")
        repeat(30) { i ->
            val value = RegexValueGenerator.generate("(?:a|b){2,4}", Random(i.toLong()))
            assertTrue(re.matches(value), "value=$value")
        }
    }

    // ---------------------------------------------------------------------
    // 11. 遅延/独占と組み合わせ
    // ---------------------------------------------------------------------

    @Test
    fun mixed_lazy_quantifiers() {
        val re = Regex("^a*b+$")
        repeat(30) { i ->
            val value = RegexValueGenerator.generate("a*?b+?", Random(i.toLong()), maxRepeat = 3)
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun possessive_optional_group() {
        // `(?:ab)?+` は `(?:ab)?` と同等。空か ab。
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("(?:ab)?+", Random(i.toLong()))
            assertTrue(value == "" || value == "ab", "value=$value")
        }
    }

    @Test
    fun lazy_brace_range() {
        repeat(30) { i ->
            val value = RegexValueGenerator.generate("a{2,4}?", Random(i.toLong()))
            assertTrue(value.length in 2..4, "length=${value.length}")
            assertTrue(value.all { it == 'a' })
        }
    }

    // ---------------------------------------------------------------------
    // 12. アンカー混在
    // ---------------------------------------------------------------------

    @Test
    fun duplicate_caret_and_dollar_do_not_change_output() {
        repeat(5) { i ->
            assertEquals("a", RegexValueGenerator.generate("^^a$$", Random(i.toLong())))
        }
    }

    @Test
    fun big_a_big_z_anchors_are_zero_width() {
        repeat(5) { i ->
            assertEquals("x", RegexValueGenerator.generate("\\A\\Zx", Random(i.toLong())))
        }
    }

    @Test
    fun word_boundary_tokens_are_ignored_by_generator() {
        // 実際の Regex では `x\b\By` は "xy" にマッチしない。generator は boundary を単純に捨てる。
        repeat(5) { i ->
            assertEquals("xy", RegexValueGenerator.generate("x\\b\\By", Random(i.toLong())))
        }
    }

    // ---------------------------------------------------------------------
    // 13. maxRepeat の極端な値
    // ---------------------------------------------------------------------

    @Test
    fun maxRepeat_zero_on_star_returns_empty() {
        repeat(10) { i ->
            val value = RegexValueGenerator.generate("a*", Random(i.toLong()), maxRepeat = 0)
            assertEquals("", value, "seed=$i")
        }
    }

    @Test
    fun maxRepeat_zero_on_plus_still_produces_one() {
        // `a+` は min=1, max=maxRepeat+1=1 なので必ず "a"。
        repeat(10) { i ->
            val value = RegexValueGenerator.generate("a+", Random(i.toLong()), maxRepeat = 0)
            assertEquals("a", value, "seed=$i")
        }
    }

    @Test
    fun large_maxRepeat_bounds_star() {
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("a*", Random(i.toLong()), maxRepeat = 50)
            assertTrue(value.length in 0..50, "length=${value.length}")
            assertTrue(value.all { it == 'a' })
        }
    }

    // ---------------------------------------------------------------------
    // 14. 決定性
    // ---------------------------------------------------------------------

    @Test
    fun complex_pattern_is_deterministic_per_seed() {
        val pattern = "(?:[A-Z]{2}\\d{3}|[a-z]+@[a-z]+\\.(?:com|net|org)){1,3}"
        for (seed in 0L..19L) {
            val a = RegexValueGenerator.generate(pattern, Random(seed))
            val b = RegexValueGenerator.generate(pattern, Random(seed))
            assertEquals(a, b, "seed=$seed should be deterministic")
        }
    }

    @Test
    fun different_seeds_produce_variety() {
        val pattern = "[a-z]{10}"
        val produced = (0L..19L).map { RegexValueGenerator.generate(pattern, Random(it)) }.toSet()
        assertTrue(produced.size >= 10, "expected variety, got ${produced.size}")
    }

    @Test
    fun alternation_determinism_array() {
        val pattern = "(red|green|blue|yellow|purple)"
        val first = (0L..19L).map { RegexValueGenerator.generate(pattern, Random(it)) }
        val second = (0L..19L).map { RegexValueGenerator.generate(pattern, Random(it)) }
        assertEquals(first, second)
    }

    // ---------------------------------------------------------------------
    // 15. マルチバイト文字
    // ---------------------------------------------------------------------

    @Test
    fun multibyte_literal_is_preserved() {
        repeat(5) { i ->
            assertEquals("あいう", RegexValueGenerator.generate("あいう", Random(i.toLong())))
        }
    }

    @Test
    fun multibyte_char_class_range() {
        // U+3042 (あ) .. U+304A (お) には小書き かな（ぃぅぇぉ）も含まれる。
        repeat(30) { i ->
            val value = RegexValueGenerator.generate("[あ-お]", Random(i.toLong()))
            assertEquals(1, value.length)
            assertTrue(value[0] in 'あ'..'お', "value=$value code=${value[0].code}")
        }
    }

    @Test
    fun surrogate_pair_char_class_does_not_throw() {
        // 😀-😎 はサロゲートペアなので Char の範囲では意味が壊れるが、少なくとも例外で落ちないこと。
        repeat(10) { i ->
            // 落ちなければよい
            RegexValueGenerator.generate("[😀-😎]", Random(i.toLong()))
        }
    }

    @Test
    fun multibyte_with_repeat() {
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("あ{3}", Random(i.toLong()))
            assertEquals("あああ", value)
        }
    }

    // ---------------------------------------------------------------------
    // 16. 極端な量指定子上限
    // ---------------------------------------------------------------------

    @Test
    fun large_exact_brace_produces_long_string() {
        repeat(5) { i ->
            val value = RegexValueGenerator.generate("a{100,100}", Random(i.toLong()))
            assertEquals(100, value.length)
            assertTrue(value.all { it == 'a' })
        }
    }

    @Test
    fun large_brace_range_within_bounds() {
        repeat(10) { i ->
            val value = RegexValueGenerator.generate("a{50,60}", Random(i.toLong()))
            assertTrue(value.length in 50..60, "length=${value.length}")
            assertTrue(value.all { it == 'a' })
        }
    }

    // ---------------------------------------------------------------------
    // 17. ネスト選択
    // ---------------------------------------------------------------------

    @Test
    fun side_by_side_alternation_groups_cover_all() {
        val pattern = "(a|b|c)|(d|e)"
        val allowed = setOf("a", "b", "c", "d", "e")
        val produced = (0L..39L).map { RegexValueGenerator.generate(pattern, Random(it)) }.toSet()
        assertTrue(produced.all { it in allowed }, "produced=$produced")
        assertTrue(produced.size >= 3, "expected variety, got $produced")
    }

    @Test
    fun nested_alternation_groups_cover_all() {
        val pattern = "((a|b)|(c|d))"
        val allowed = setOf("a", "b", "c", "d")
        val produced = (0L..39L).map { RegexValueGenerator.generate(pattern, Random(it)) }.toSet()
        assertTrue(produced.all { it in allowed }, "produced=$produced")
        assertTrue(produced.size >= 2, "expected variety, got $produced")
    }

    @Test
    fun nested_alternation_inside_sequence() {
        val pattern = "x(a|(b|c))y"
        val allowed = setOf("xay", "xby", "xcy")
        repeat(30) { i ->
            val value = RegexValueGenerator.generate(pattern, Random(i.toLong()))
            assertTrue(value in allowed, "value=$value")
        }
    }

    // ---------------------------------------------------------------------
    // 18. 文字クラス内エスケープ
    // ---------------------------------------------------------------------

    @Test
    fun digit_class_inside_char_class() {
        val re = Regex("^\\d$")
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("[\\d]", Random(i.toLong()))
            assertTrue(re.matches(value), "value=$value")
        }
    }

    @Test
    fun word_and_space_inside_char_class() {
        // \w \s の和集合。文字 1 つ出力される。
        repeat(30) { i ->
            val value = RegexValueGenerator.generate("[\\w\\s]", Random(i.toLong()))
            assertEquals(1, value.length)
            val c = value[0]
            val isWord = c.isLetterOrDigit() || c == '_'
            val isSpace = c == ' ' || c == '\t'
            assertTrue(isWord || isSpace, "value=$value code=${c.code}")
        }
    }

    @Test
    fun negated_digit_inside_char_class() {
        // `[\D]` は非 digit（PRINTABLE_ASCII から digits を除外した集合）。
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("[\\D]", Random(i.toLong()))
            assertEquals(1, value.length)
            assertTrue(value[0] !in '0'..'9', "value=$value")
            assertTrue(value[0] in ' '..'~', "value=$value")
        }
    }

    @Test
    fun negated_char_class_with_digit_escape() {
        // `[^\d]` は digit を除外した PRINTABLE_ASCII。
        repeat(20) { i ->
            val value = RegexValueGenerator.generate("[^\\d]", Random(i.toLong()))
            assertEquals(1, value.length)
            assertTrue(value[0] !in '0'..'9', "value=$value")
            assertTrue(value[0] in ' '..'~', "value=$value")
        }
    }
}
