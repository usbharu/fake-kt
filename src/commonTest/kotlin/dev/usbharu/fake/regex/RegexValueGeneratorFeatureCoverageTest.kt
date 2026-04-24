package dev.usbharu.fake.regex

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `RegexValueGenerator` の全サポート構文を網羅的に検証する property-based 風のテスト群。
 *
 * - 同じ pattern を seed 違いで複数回 (30〜50 回) 生成し、互換 subset は Kotlin の [Regex] でマッチ検証する。
 * - Lookaround / コメント / 不正入力の best-effort 処理は、generator 固有の出力契約として検証する。
 * - 決定性 / 分散 / 組み合わせパターンを重点的にカバーする。
 * - 実装コードは変更せず、テストを追加するのみ。
 */
class RegexValueGeneratorFeatureCoverageTest {

    // ---------- 共通ヘルパ ----------

    /**
     * [pattern] を iters 回 seed 違いで生成し、全て [expect] にマッチすることを確認する。
     */
    private fun checkAll(
        pattern: String,
        expect: String,
        iters: Int = 30,
        maxRepeat: Int = 5,
    ) {
        val re = Regex(expect)
        repeat(iters) { i ->
            val value = RegexValueGenerator.generate(pattern, Random(i.toLong()), maxRepeat)
            assertTrue(
                re.matches(value),
                "pattern=$pattern expect=$expect seed=$i value=<$value>",
            )
        }
    }

    /** [pattern] を [iters] 回実行して、結果文字列の集合を返す。 */
    private fun sampleSet(pattern: String, iters: Int = 50, maxRepeat: Int = 5): Set<String> =
        (0 until iters).map {
            RegexValueGenerator.generate(pattern, Random(it.toLong()), maxRepeat)
        }.toSet()

    // ---------- 1. 実用パターン ----------

    @Test
    fun practical_postal_code() {
        checkAll("\\d{3}-\\d{4}", "^\\d{3}-\\d{4}$", 40)
    }

    @Test
    fun practical_phone_number() {
        checkAll("0\\d{1,3}-\\d{2,4}-\\d{4}", "^0\\d{1,3}-\\d{2,4}-\\d{4}$", 40)
    }

    @Test
    fun practical_hex_color() {
        checkAll("#[0-9a-fA-F]{6}", "^#[0-9a-fA-F]{6}$", 40)
    }

    @Test
    fun practical_mac_address() {
        checkAll("([0-9A-F]{2}:){5}[0-9A-F]{2}", "^([0-9A-F]{2}:){5}[0-9A-F]{2}$", 40)
    }

    @Test
    fun practical_ssn_like() {
        checkAll("\\d{3}-\\d{2}-\\d{4}", "^\\d{3}-\\d{2}-\\d{4}$", 40)
    }

    @Test
    fun practical_isbn10_like() {
        checkAll("\\d{9}[\\dX]", "^\\d{9}[\\dX]$", 40)
    }

    @Test
    fun practical_credit_card_like() {
        checkAll("\\d{4}-\\d{4}-\\d{4}-\\d{4}", "^\\d{4}-\\d{4}-\\d{4}-\\d{4}$", 30)
    }

    @Test
    fun practical_time_hhmmss() {
        checkAll("\\d{2}:\\d{2}:\\d{2}", "^\\d{2}:\\d{2}:\\d{2}$", 30)
    }

    // ---------- 2. OpenAPI で頻出の pattern ----------

    @Test
    fun openapi_username() {
        checkAll("^[a-zA-Z0-9_-]{3,32}$", "^[a-zA-Z0-9_-]{3,32}$", 40, maxRepeat = 32)
    }

    @Test
    fun openapi_boolean_string() {
        val results = sampleSet("^(true|false)$", iters = 40)
        assertTrue(results.all { it == "true" || it == "false" }, "results=$results")
        assertTrue(results.size == 2, "expected both branches, got $results")
    }

    @Test
    fun openapi_numeric_string() {
        checkAll("^[0-9]+(\\.[0-9]+)?$", "^[0-9]+(\\.[0-9]+)?$", 40)
    }

    @Test
    fun openapi_jwt_like() {
        checkAll(
            "[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+",
            "^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$",
            40,
        )
    }

    @Test
    fun openapi_slug() {
        checkAll("^[a-z][a-z0-9-]{2,30}$", "^[a-z][a-z0-9-]{2,30}$", 40, maxRepeat = 30)
    }

    // ---------- 3. 文字クラス全パターン ----------

    @Test
    fun charclass_lowercase() {
        checkAll("[a-z]", "^[a-z]$", 40)
    }

    @Test
    fun charclass_uppercase() {
        checkAll("[A-Z]", "^[A-Z]$", 40)
    }

    @Test
    fun charclass_digits() {
        checkAll("[0-9]", "^[0-9]$", 40)
    }

    @Test
    fun charclass_alpha() {
        checkAll("[a-zA-Z]{5}", "^[a-zA-Z]{5}$", 40)
    }

    @Test
    fun charclass_alnum() {
        checkAll("[a-zA-Z0-9]{8}", "^[a-zA-Z0-9]{8}$", 40)
    }

    @Test
    fun charclass_alnum_underscore_dash() {
        checkAll("[a-zA-Z0-9_-]{10}", "^[a-zA-Z0-9_-]{10}$", 40)
    }

    @Test
    fun charclass_negated_lowercase() {
        repeat(40) { i ->
            val value = RegexValueGenerator.generate("[^a-z]{5}", Random(i.toLong()))
            assertEquals(5, value.length)
            assertTrue(value.none { it in 'a'..'z' }, "value=$value seed=$i")
        }
    }

    @Test
    fun charclass_negated_digits() {
        repeat(40) { i ->
            val value = RegexValueGenerator.generate("[^0-9]{5}", Random(i.toLong()))
            assertEquals(5, value.length)
            assertTrue(value.none { it.isDigit() }, "value=$value seed=$i")
        }
    }

    @Test
    fun charclass_word_and_space_mix() {
        // \w と \s をクラス内で混ぜる。生成文字が WORD または SPACE のどちらかに入っていればよい。
        repeat(40) { i ->
            val value = RegexValueGenerator.generate("[\\w\\s]{6}", Random(i.toLong()))
            assertEquals(6, value.length)
            val wordOrSpace = Regex("^[A-Za-z0-9_ \\t]+$")
            assertTrue(wordOrSpace.matches(value), "value=<$value> seed=$i")
        }
    }

    @Test
    fun charclass_combined_hex_and_alpha() {
        checkAll("[a-fA-F0-9]{16}", "^[a-fA-F0-9]{16}$", 40)
    }

    @Test
    fun charclass_single_char_set() {
        checkAll("[z]{3}", "^zzz$", 30)
    }

    // ---------- 4. 量指定子フル ----------

    @Test
    fun quantifier_star_digit() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("\\d*", Random(i.toLong()), maxRepeat = 4)
            assertTrue(v.length in 0..4 && v.all { it.isDigit() }, "v=<$v>")
        }
    }

    @Test
    fun quantifier_plus_digit() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("\\d+", Random(i.toLong()), maxRepeat = 4)
            assertTrue(v.length in 1..5 && v.all { it.isDigit() }, "v=<$v>")
        }
    }

    @Test
    fun quantifier_optional_digit() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("\\d?", Random(i.toLong()))
            assertTrue(v.length in 0..1 && v.all { it.isDigit() }, "v=<$v>")
        }
    }

    @Test
    fun quantifier_exact_n_digit() {
        checkAll("\\d{7}", "^\\d{7}$", 40)
    }

    @Test
    fun quantifier_range_digit() {
        checkAll("\\d{2,6}", "^\\d{2,6}$", 40)
    }

    @Test
    fun quantifier_open_range_digit() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("\\d{3,}", Random(i.toLong()), maxRepeat = 5)
            assertTrue(v.length >= 3, "v=<$v>")
            assertTrue(v.all { it.isDigit() }, "v=<$v>")
        }
    }

    @Test
    fun quantifier_star_lower() {
        checkAll("[a-z]*", "^[a-z]*$", 40)
    }

    @Test
    fun quantifier_plus_lower() {
        checkAll("[a-z]+", "^[a-z]+$", 40)
    }

    @Test
    fun quantifier_optional_lower() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("[a-z]?", Random(i.toLong()))
            assertTrue(v.length in 0..1, "v=<$v>")
        }
    }

    @Test
    fun quantifier_exact_lower() {
        checkAll("[a-z]{4}", "^[a-z]{4}$", 40)
    }

    @Test
    fun quantifier_range_lower() {
        checkAll("[a-z]{1,4}", "^[a-z]{1,4}$", 40)
    }

    @Test
    fun quantifier_open_range_lower() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("[a-z]{2,}", Random(i.toLong()), maxRepeat = 5)
            assertTrue(v.length >= 2, "v=<$v>")
        }
    }

    @Test
    fun quantifier_star_group() {
        checkAll("(abc)*", "^(abc)*$", 40)
    }

    @Test
    fun quantifier_plus_group() {
        checkAll("(abc)+", "^(abc)+$", 40)
    }

    @Test
    fun quantifier_optional_group() {
        val results = sampleSet("(abc)?", iters = 40)
        assertTrue(results.all { it == "" || it == "abc" }, "results=$results")
    }

    @Test
    fun quantifier_exact_group() {
        checkAll("(abc){3}", "^(abc){3}$", 40)
    }

    @Test
    fun quantifier_range_group() {
        checkAll("(abc){1,3}", "^(abc){1,3}$", 40)
    }

    @Test
    fun quantifier_open_range_group() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("(abc){2,}", Random(i.toLong()), maxRepeat = 3)
            assertTrue(v.length % 3 == 0 && v.length >= 6, "v=<$v>")
            assertTrue(Regex("^(abc)+$").matches(v), "v=<$v>")
        }
    }

    // ---------- 5. 遅延/独占 ----------

    @Test
    fun lazy_star_digit() {
        checkAll("\\d*?b", "^\\d*b$", 30)
    }

    @Test
    fun lazy_plus_digit() {
        checkAll("\\d+?b", "^\\d+b$", 30)
    }

    @Test
    fun lazy_optional_digit() {
        checkAll("\\d??b", "^\\d?b$", 30)
    }

    @Test
    fun lazy_range_digit() {
        checkAll("\\d{2,4}?b", "^\\d{2,4}b$", 30)
    }

    @Test
    fun possessive_star_digit() {
        checkAll("\\d*+b", "^\\d*b$", 30)
    }

    @Test
    fun possessive_plus_digit() {
        checkAll("\\d++b", "^\\d+b$", 30)
    }

    @Test
    fun possessive_optional_digit() {
        checkAll("\\d?+b", "^\\d?b$", 30)
    }

    @Test
    fun possessive_range_digit() {
        checkAll("\\d{2,4}+b", "^\\d{2,4}b$", 30)
    }

    // ---------- 6. 選択の組み合わせ ----------

    @Test
    fun alternation_two_branches() {
        val results = sampleSet("yes|no", iters = 50)
        assertTrue(results.all { it == "yes" || it == "no" }, "results=$results")
        assertTrue(results.size == 2, "expected both, got $results")
    }

    @Test
    fun alternation_five_branches() {
        val expected = setOf("red", "green", "blue", "yellow", "purple")
        val results = sampleSet("red|green|blue|yellow|purple", iters = 50)
        assertTrue(results.all { it in expected }, "got $results")
        assertTrue(results.size >= 3, "expected variety, got $results")
    }

    @Test
    fun alternation_uneven_branch_lengths() {
        val results = sampleSet("a|bbbb|cc", iters = 50)
        assertTrue(results.all { it in setOf("a", "bbbb", "cc") }, "got $results")
    }

    @Test
    fun alternation_with_quantifier() {
        // (cat|dog){2} は各反復で独立に枝を選ぶため、4 パターンの出力があり得る
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("(cat|dog){2}", Random(i.toLong()))
            assertTrue(Regex("^(cat|dog){2}$").matches(v), "v=<$v>")
        }
    }

    @Test
    fun alternation_nested() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("(a|(b|c))(x|y)", Random(i.toLong()))
            assertTrue(Regex("^[abc][xy]$").matches(v), "v=<$v>")
        }
    }

    // ---------- 7. グループ全種 ----------

    @Test
    fun group_capturing() {
        checkAll("(abc)", "^abc$", 30)
    }

    @Test
    fun group_noncapturing() {
        checkAll("(?:abc)", "^abc$", 30)
    }

    @Test
    fun group_named_java_style() {
        checkAll("(?<name>[a-z]{4})", "^[a-z]{4}$", 30)
    }

    @Test
    fun group_named_python_style() {
        checkAll("(?P<name>\\d{4})", "^\\d{4}$", 30)
    }

    @Test
    fun group_flag_scoped() {
        checkAll("(?i:[a-z]{3})", "^[a-z]{3}$", 30)
    }

    @Test
    fun group_combinations() {
        // capturing + non-capturing + named を組み合わせる
        repeat(30) { i ->
            val v = RegexValueGenerator.generate(
                "(?:foo)(?<mid>[0-9]{2})(?P<end>[a-z]{2})",
                Random(i.toLong()),
            )
            assertTrue(Regex("^foo[0-9]{2}[a-z]{2}$").matches(v), "v=<$v>")
        }
    }

    // ---------- 8. ルックアラウンド ----------

    @Test
    fun lookahead_positive_is_skipped_by_generator() {
        // 実際の Regex では `(?=abc)xyz` は "xyz" にマッチしない。generator は lookahead を捨てる。
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("(?=abc)xyz", Random(i.toLong()))
            assertEquals("xyz", v)
        }
    }

    @Test
    fun lookahead_negative_is_skipped_by_generator() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("(?!abc)xyz", Random(i.toLong()))
            assertEquals("xyz", v)
        }
    }

    @Test
    fun lookbehind_positive_is_skipped_by_generator() {
        // 実際の Regex では `(?<=abc)xyz` は単独の "xyz" にマッチしない。
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("(?<=abc)xyz", Random(i.toLong()))
            assertEquals("xyz", v)
        }
    }

    @Test
    fun lookbehind_negative_is_skipped_by_generator() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("(?<!abc)xyz", Random(i.toLong()))
            assertEquals("xyz", v)
        }
    }

    @Test
    fun lookaround_with_complex_inner() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate(
                "(?=\\d{3}[a-z]+)hello",
                Random(i.toLong()),
            )
            assertEquals("hello", v)
        }
    }

    @Test
    fun lookaround_does_not_affect_output_between_atoms() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate(
                "foo(?=bar)baz",
                Random(i.toLong()),
            )
            assertEquals("foobaz", v)
        }
    }

    // ---------- 9. インラインフラグ ----------

    @Test
    fun inline_flag_case_insensitive() {
        checkAll("(?i)abc", "^abc$", 30)
    }

    @Test
    fun inline_flag_reset() {
        checkAll("(?-i)abc", "^abc$", 30)
    }

    @Test
    fun inline_flag_multiple() {
        checkAll("(?imsx)hello", "^hello$", 30)
    }

    @Test
    fun inline_flag_multiple_occurrences() {
        checkAll("(?i)foo(?m)bar", "^foobar$", 30)
    }

    // ---------- 10. コメントスキップ ----------

    @Test
    fun comment_group_skipped() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("(?#comment)hello", Random(i.toLong()))
            assertEquals("hello", v)
        }
    }

    @Test
    fun comment_group_multiple() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate(
                "(?#first)abc(?#second)def(?#third)",
                Random(i.toLong()),
            )
            assertEquals("abcdef", v)
        }
    }

    // ---------- 11. 16進 / Unicode エスケープ ----------

    @Test
    fun hex_escape_printable_A() {
        repeat(30) { i ->
            assertEquals("A", RegexValueGenerator.generate("\\x41", Random(i.toLong())))
        }
    }

    @Test
    fun hex_escape_tilde() {
        repeat(30) { i ->
            assertEquals("~", RegexValueGenerator.generate("\\x7E", Random(i.toLong())))
        }
    }

    @Test
    fun hex_escape_space() {
        repeat(30) { i ->
            assertEquals(" ", RegexValueGenerator.generate("\\x20", Random(i.toLong())))
        }
    }

    @Test
    fun hex_escape_control_low() {
        // \x00 は NUL
        repeat(30) { i ->
            assertEquals(" ", RegexValueGenerator.generate("\\x00", Random(i.toLong())))
        }
    }

    @Test
    fun hex_escape_repeated() {
        repeat(30) { i ->
            assertEquals("BBBB", RegexValueGenerator.generate("\\x42{4}", Random(i.toLong())))
        }
    }

    @Test
    fun unicode_escape_hiragana() {
        repeat(30) { i ->
            assertEquals("あ", RegexValueGenerator.generate("\\u3042", Random(i.toLong())))
        }
    }

    @Test
    fun unicode_escape_accented() {
        repeat(30) { i ->
            assertEquals("é", RegexValueGenerator.generate("\\u00E9", Random(i.toLong())))
        }
    }

    @Test
    fun unicode_escape_emoji_bmp() {
        // U+2603 SNOWMAN
        repeat(30) { i ->
            assertEquals("☃", RegexValueGenerator.generate("\\u2603", Random(i.toLong())))
        }
    }

    @Test
    fun hex_inside_char_class_alternatives() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("[\\xAA\\xBB]+", Random(i.toLong()), maxRepeat = 4)
            assertTrue(v.isNotEmpty())
            assertTrue(v.all { it == 'ª' || it == '»' }, "v=<$v>")
        }
    }

    @Test
    fun unicode_inside_char_class() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("[\\u0041\\u0042]{3}", Random(i.toLong()))
            assertEquals(3, v.length)
            assertTrue(v.all { it == 'A' || it == 'B' }, "v=<$v>")
        }
    }

    // ---------- 12. リテラル引用 \Q...\E ----------

    @Test
    fun literal_quote_preserves_metachars() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("\\Q.*+?[](){}|^$\\E", Random(i.toLong()))
            assertEquals(".*+?[](){}|^$", v)
        }
    }

    @Test
    fun literal_quote_with_following_content() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("\\Q[x]\\E\\d", Random(i.toLong()))
            assertTrue(v.startsWith("[x]"))
            assertEquals(4, v.length)
            assertTrue(v[3].isDigit(), "v=<$v>")
        }
    }

    @Test
    fun literal_quote_empty_body() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("\\Q\\Eabc", Random(i.toLong()))
            assertEquals("abc", v)
        }
    }

    @Test
    fun literal_quote_unterminated() {
        // \Q の後に \E がないケース: 残り全部をそのまま出すという実装仕様。
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("\\Q.*+?|", Random(i.toLong()))
            assertEquals(".*+?|", v)
        }
    }

    // ---------- 13. 追加アンカー ----------

    @Test
    fun anchor_big_A_zero_width() {
        repeat(30) { i ->
            assertEquals("x", RegexValueGenerator.generate("\\Ax", Random(i.toLong())))
        }
    }

    @Test
    fun anchor_big_Z_zero_width() {
        repeat(30) { i ->
            assertEquals("x", RegexValueGenerator.generate("x\\Z", Random(i.toLong())))
        }
    }

    @Test
    fun anchor_small_z_zero_width() {
        repeat(30) { i ->
            assertEquals("x", RegexValueGenerator.generate("x\\z", Random(i.toLong())))
        }
    }

    @Test
    fun anchor_word_boundary_zero_width() {
        repeat(30) { i ->
            assertEquals("cat", RegexValueGenerator.generate("\\bcat\\b", Random(i.toLong())))
        }
    }

    @Test
    fun anchor_nonword_boundary_zero_width() {
        repeat(30) { i ->
            assertEquals("cat", RegexValueGenerator.generate("\\Bcat\\B", Random(i.toLong())))
        }
    }

    @Test
    fun anchor_caret_dollar_ignored() {
        repeat(30) { i ->
            assertEquals("hi", RegexValueGenerator.generate("^hi$", Random(i.toLong())))
        }
    }

    @Test
    fun anchor_mixed_combinations() {
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("^\\A\\b\\d{3}\\b\\Z$", Random(i.toLong()))
            assertTrue(Regex("^\\d{3}$").matches(v), "v=<$v>")
        }
    }

    // ---------- 14. エスケープ組み合わせ ----------

    @Test
    fun escape_digit_plus() {
        checkAll("\\d+", "^\\d+$", 40)
    }

    @Test
    fun escape_word_range() {
        checkAll("\\w{5,10}", "^\\w{5,10}$", 40, maxRepeat = 10)
    }

    @Test
    fun escape_whitespace_plus() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("\\s+", Random(i.toLong()), maxRepeat = 4)
            assertTrue(v.isNotEmpty())
            assertTrue(v.all { it == ' ' || it == '\t' }, "v=<$v>")
        }
    }

    @Test
    fun escape_non_digit_range() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("\\D{3}", Random(i.toLong()))
            assertEquals(3, v.length)
            assertTrue(v.none { it.isDigit() }, "v=<$v>")
        }
    }

    @Test
    fun escape_non_word_range() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("\\W{3}", Random(i.toLong()))
            assertEquals(3, v.length)
            assertTrue(v.none { it.isLetterOrDigit() || it == '_' }, "v=<$v>")
        }
    }

    @Test
    fun escape_non_whitespace_range() {
        repeat(40) { i ->
            val v = RegexValueGenerator.generate("\\S{3}", Random(i.toLong()))
            assertEquals(3, v.length)
            assertTrue(v.none { it == ' ' || it == '\t' }, "v=<$v>")
        }
    }

    @Test
    fun escape_dot_tab_newline_literal() {
        repeat(30) { i ->
            assertEquals(".", RegexValueGenerator.generate("\\.", Random(i.toLong())))
            assertEquals("\t", RegexValueGenerator.generate("\\t", Random(i.toLong())))
            assertEquals("\n", RegexValueGenerator.generate("\\n", Random(i.toLong())))
            assertEquals("\r", RegexValueGenerator.generate("\\r", Random(i.toLong())))
        }
    }

    @Test
    fun escape_special_chars_as_literal() {
        // 未知のエスケープはそのまま文字として出る
        repeat(30) { i ->
            assertEquals("(", RegexValueGenerator.generate("\\(", Random(i.toLong())))
            assertEquals(")", RegexValueGenerator.generate("\\)", Random(i.toLong())))
            assertEquals("[", RegexValueGenerator.generate("\\[", Random(i.toLong())))
            assertEquals("+", RegexValueGenerator.generate("\\+", Random(i.toLong())))
        }
    }

    @Test
    fun escape_dot_char_matches_printable() {
        val printable = Regex("^[ -~]{5}$")
        repeat(40) { i ->
            val v = RegexValueGenerator.generate(".{5}", Random(i.toLong()))
            assertEquals(5, v.length)
            assertTrue(printable.matches(v), "v=<$v>")
        }
    }

    // ---------- 15. 決定性 ----------

    @Test
    fun determinism_across_patterns() {
        val patterns = listOf(
            "[a-z]{5,10}",
            "\\d{3}-\\d{4}",
            "(cat|dog|fish)",
            "[A-Z]{2}\\d{4}",
            "[a-zA-Z0-9_-]{3,32}",
            "#[0-9a-fA-F]{6}",
            "\\w+@\\w+\\.com",
            "0\\d{1,3}-\\d{2,4}-\\d{4}",
            "\\d{2}:\\d{2}:\\d{2}",
            "[A-Za-z]+",
            "(foo|bar|baz){1,3}",
            "\\x41\\x42\\x43",
            "\\u3042\\u3044\\u3046",
            "\\Q.*+?|\\E",
            "(?:abc)+",
            "(?<x>\\d+)",
            "(?P<y>[a-z]+)",
            "(?i:hello)",
            "[\\w\\s]{6}",
            "\\d{3,}",
        )
        for ((idx, pattern) in patterns.withIndex()) {
            val seed = (idx * 13L) + 1L
            val a = RegexValueGenerator.generate(pattern, Random(seed))
            val b = RegexValueGenerator.generate(pattern, Random(seed))
            val c = RegexValueGenerator.generate(pattern, Random(seed))
            assertEquals(a, b, "pattern=$pattern seed=$seed")
            assertEquals(a, c, "pattern=$pattern seed=$seed")
        }
    }

    @Test
    fun determinism_is_stable_across_many_iterations() {
        val pattern = "([a-z]{3}-\\d{2}|XYZ){2,4}"
        repeat(40) { i ->
            val seed = i.toLong() * 7
            val a = RegexValueGenerator.generate(pattern, Random(seed))
            val b = RegexValueGenerator.generate(pattern, Random(seed))
            assertEquals(a, b, "seed=$seed")
        }
    }

    // ---------- 16. 分散 ----------

    @Test
    fun distribution_three_way_alternation_covers_all() {
        val results = (0 until 100).map {
            RegexValueGenerator.generate("cat|dog|fish", Random(it.toLong()))
        }.toSet()
        assertEquals(setOf("cat", "dog", "fish"), results)
    }

    @Test
    fun distribution_four_way_alternation_covers_all() {
        val expected = setOf("alpha", "beta", "gamma", "delta")
        val results = (0 until 100).map {
            RegexValueGenerator.generate("alpha|beta|gamma|delta", Random(it.toLong()))
        }.toSet()
        assertEquals(expected, results)
    }

    @Test
    fun distribution_optional_shows_both() {
        val results = (0 until 100).map {
            RegexValueGenerator.generate("colou?r", Random(it.toLong()))
        }.toSet()
        assertEquals(setOf("color", "colour"), results)
    }

    @Test
    fun distribution_charclass_covers_all_chars() {
        val results = (0 until 100).map {
            RegexValueGenerator.generate("[abc]", Random(it.toLong()))
        }.toSet()
        assertEquals(setOf("a", "b", "c"), results)
    }
}
