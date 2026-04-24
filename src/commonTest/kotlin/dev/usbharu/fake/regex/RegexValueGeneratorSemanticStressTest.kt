package dev.usbharu.fake.regex

import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `RegexValueGenerator` の生成値に対する意味論的な正しさを強く検証するストレステスト群。
 *
 * - 「マッチするか」だけでなく「分布の偏り」「量指定子の厳密な上限下限」
 *   「文字クラス母集合の正確さ」「決定性」などを細かく確かめる。
 * - Lookaround は AGENTS.md の仕様どおり generator が捨てるため、実際の Regex と
 *   同じマッチ条件を主張するテストではない。
 * - 実装コードは変更せず、追加のみ。
 */
class RegexValueGeneratorSemanticStressTest {

    // ---------- 共通補助関数 ----------

    private fun samples(pattern: String, n: Int, maxRepeat: Int = 5): List<String> =
        (0 until n).map {
            RegexValueGenerator.generate(pattern, Random(it.toLong()), maxRepeat)
        }

    /** 出現回数のヒストグラムを作る。 */
    private fun histogram(values: List<String>): Map<String, Int> =
        values.groupingBy { it }.eachCount()

    /** 生成値全てが [lengthRange] に収まることを検査する。 */
    private fun assertLengthsAllIn(values: List<String>, lengthRange: IntRange, label: String) {
        for ((i, v) in values.withIndex()) {
            assertTrue(
                v.length in lengthRange,
                "$label seed=$i len=${v.length} range=$lengthRange value=<$v>",
            )
        }
    }

    // ---------- 1. 量指定子の厳密な上限/下限 ----------

    @Test
    fun star_strictly_bounded_between_0_and_maxRepeat() {
        val values = samples("a*", 200, maxRepeat = 5)
        assertLengthsAllIn(values, 0..5, "a*")
        assertTrue(values.all { it.all { c -> c == 'a' } })
    }

    @Test
    fun plus_strictly_bounded_between_1_and_maxRepeatPlusOne() {
        // 実装: `+` は min=1, max=maxRepeat+1
        val values = samples("a+", 200, maxRepeat = 5)
        assertLengthsAllIn(values, 1..6, "a+")
        assertTrue(values.all { it.all { c -> c == 'a' } })
    }

    @Test
    fun brace_exact_is_exactly_n() {
        val values = samples("a{3}", 200)
        for ((i, v) in values.withIndex()) {
            assertEquals(3, v.length, "seed=$i v=<$v>")
            assertEquals("aaa", v, "seed=$i")
        }
    }

    @Test
    fun brace_range_strictly_respects_bounds() {
        val values = samples("a{3,7}", 200)
        assertLengthsAllIn(values, 3..7, "a{3,7}")
        assertTrue(values.all { it.all { c -> c == 'a' } })
    }

    @Test
    fun brace_zero_comma_open_is_0_to_maxRepeat() {
        // {0,} は min=0, max=0+maxRepeat=maxRepeat
        val values = samples("a{0,}", 200, maxRepeat = 4)
        assertLengthsAllIn(values, 0..4, "a{0,}")
    }

    @Test
    fun brace_five_comma_open_is_5_to_5_plus_maxRepeat() {
        // {5,} は min=5, max=5+maxRepeat
        val values = samples("a{5,}", 200, maxRepeat = 3)
        assertLengthsAllIn(values, 5..8, "a{5,}")
    }

    @Test
    fun brace_range_zero_upper_is_exactly_n() {
        // {3,3} は常に 3
        val values = samples("a{3,3}", 100)
        assertTrue(values.all { it.length == 3 })
    }

    // ---------- 2. 分布の公平性（統計） ----------

    @Test
    fun two_way_alternation_is_roughly_fair() {
        val values = samples("a|b", 500)
        val h = histogram(values)
        assertTrue((h["a"] ?: 0) >= 50, "a count=${h["a"]} h=$h")
        assertTrue((h["b"] ?: 0) >= 50, "b count=${h["b"]} h=$h")
    }

    @Test
    fun three_way_alternation_covers_all() {
        val values = samples("cat|dog|fish", 300)
        val h = histogram(values)
        assertTrue((h["cat"] ?: 0) > 0, "h=$h")
        assertTrue((h["dog"] ?: 0) > 0, "h=$h")
        assertTrue((h["fish"] ?: 0) > 0, "h=$h")
    }

    @Test
    fun charclass_two_chars_is_fair() {
        val values = samples("[ab]", 100)
        val h = histogram(values)
        assertTrue((h["a"] ?: 0) >= 20, "a count=${h["a"]} h=$h")
        assertTrue((h["b"] ?: 0) >= 20, "b count=${h["b"]} h=$h")
    }

    @Test
    fun charclass_lowercase_covers_most_letters() {
        val values = samples("[a-z]", 500)
        val h = histogram(values)
        assertTrue(h.size >= 20, "unique=${h.size} h=$h")
    }

    @Test
    fun digit_class_covers_all_ten_digits() {
        val values = samples("\\d", 500)
        val h = histogram(values)
        for (c in '0'..'9') {
            assertTrue((h[c.toString()] ?: 0) > 0, "missing digit $c h=$h")
        }
    }

    @Test
    fun five_digit_brace_has_roughly_uniform_digits() {
        val values = samples("[0-9]{5}", 500)
        // 全桁を 1 つにまとめる
        val allDigits = values.flatMap { s -> s.toList() }
        val counts = ('0'..'9').map { d -> allDigits.count { it == d } }
        val mean = counts.sum().toDouble() / 10.0
        val variance = counts.sumOf { (it - mean) * (it - mean) } / 10.0
        val stddev = sqrt(variance)
        // 平均 = 2500/10 = 250, 一様なら stddev は十分に小さい。
        // stddev が平均の半分を超えるようなら偏りすぎとみなす。
        assertTrue(stddev < mean * 0.5, "stddev=$stddev mean=$mean counts=$counts")
    }

    // ---------- 3. 文字クラス母集合の正確性 ----------

    @Test
    fun d_class_contains_only_digits() {
        val values = samples("\\d", 1000)
        assertTrue(values.all { it.length == 1 && it[0] in '0'..'9' }, "bad=${values.filter { it[0] !in '0'..'9' }}")
    }

    @Test
    fun w_class_contains_only_word_chars() {
        val values = samples("\\w", 1000)
        assertTrue(values.all {
            it.length == 1 && (it[0].isLetterOrDigit() || it[0] == '_')
        }, "bad=${values.filter { !(it[0].isLetterOrDigit() || it[0] == '_') }}")
    }

    @Test
    fun s_class_contains_only_space_and_tab() {
        val values = samples("\\s", 1000)
        assertTrue(values.all { it == " " || it == "\t" })
    }

    @Test
    fun big_D_class_never_contains_digit() {
        val values = samples("\\D", 1000)
        assertTrue(values.all { it.length == 1 && it[0] !in '0'..'9' })
    }

    @Test
    fun big_W_class_never_contains_word_char() {
        val values = samples("\\W", 1000)
        assertTrue(values.all { it.length == 1 && !(it[0].isLetterOrDigit() || it[0] == '_') })
    }

    @Test
    fun big_S_class_never_contains_space_or_tab() {
        val values = samples("\\S", 1000)
        assertTrue(values.all { it != " " && it != "\t" })
    }

    @Test
    fun lowercase_range_never_contains_uppercase() {
        val values = samples("[a-z]", 500)
        assertTrue(values.all { it.length == 1 && it[0] in 'a'..'z' })
        assertTrue(values.none { it[0] in 'A'..'Z' })
    }

    @Test
    fun uppercase_range_never_contains_lowercase() {
        val values = samples("[A-Z]", 500)
        assertTrue(values.all { it.length == 1 && it[0] in 'A'..'Z' })
        assertTrue(values.none { it[0] in 'a'..'z' })
    }

    @Test
    fun negated_digit_class_contains_no_digits() {
        val values = samples("[^0-9]", 500)
        assertTrue(values.all { it.length == 1 && it[0] !in '0'..'9' })
    }

    @Test
    fun negated_lowercase_class_contains_no_lowercase() {
        val values = samples("[^a-z]", 500)
        assertTrue(values.all { it.length == 1 && it[0] !in 'a'..'z' })
    }

    // ---------- 4. グループと量指定子の相互作用 ----------

    @Test
    fun group_ab_repeated_three_times_is_ababab() {
        val values = samples("(ab){3}", 100)
        assertTrue(values.all { it == "ababab" }, "non-ababab found: ${values.filter { it != "ababab" }}")
    }

    @Test
    fun group_alternation_repeated_five_is_length_five_of_ab() {
        val values = samples("(a|b){5}", 200)
        assertTrue(values.all { it.length == 5 })
        assertTrue(values.all { s -> s.all { it == 'a' || it == 'b' } })
    }

    @Test
    fun group_optional_is_empty_or_abc() {
        val values = samples("(abc)?", 200)
        assertTrue(values.all { it == "" || it == "abc" }, "bad=${values.filter { it !in setOf("", "abc") }}")
        // 両方出るはず
        assertTrue(values.any { it == "" })
        assertTrue(values.any { it == "abc" })
    }

    @Test
    fun noncapturing_group_alternation_repeated_has_correct_chars() {
        val values = samples("(?:a|b|c){2,4}", 300)
        assertTrue(values.all { it.length in 2..4 }, "bad-lens=${values.filter { it.length !in 2..4 }}")
        assertTrue(values.all { s -> s.all { it in setOf('a', 'b', 'c') } })
    }

    @Test
    fun deeply_nested_group_produces_abc() {
        val values = samples("(a(b(c)))", 50)
        assertTrue(values.all { it == "abc" })
    }

    @Test
    fun alternation_with_quantifier_covers_all_branches_correctly() {
        val values = samples("(cat|dog){3}", 200)
        // 各反復は独立に選ばれるので 2^3 = 8 パターン
        val allowed = setOf("cat", "dog")
        for (v in values) {
            assertTrue(v.length == 9, "v=<$v>")
            // 3 分割して各枠がどちらかであることを確認
            assertTrue(v.substring(0, 3) in allowed, "v=<$v>")
            assertTrue(v.substring(3, 6) in allowed, "v=<$v>")
            assertTrue(v.substring(6, 9) in allowed, "v=<$v>")
        }
    }

    // ---------- 5. 選択 + 量指定子の優先順位 ----------

    @Test
    fun alternation_with_star_on_right_branch() {
        // `a|b*` は枝が 2 つ: [a] か [b*]。
        val values = samples("a|b*", 300, maxRepeat = 3)
        for (v in values) {
            val okA = v == "a"
            val okB = v.all { it == 'b' } && v.length <= 3
            assertTrue(okA || okB, "v=<$v>")
        }
        // 'a' 枝も 'b*' 枝 (b が 1 文字以上の例) も少なくとも 1 回は出る
        assertTrue(values.any { it == "a" }, "never saw 'a' in $values")
        assertTrue(values.any { it.isNotEmpty() && it.all { c -> c == 'b' } }, "never saw non-empty b*")
    }

    @Test
    fun alternation_picks_whole_branch_not_mixed() {
        // `ab|cd` は ab or cd のみで、ad / bc は絶対出ない
        val values = samples("ab|cd", 300)
        assertTrue(values.all { it == "ab" || it == "cd" })
        assertTrue(values.none { it == "ad" })
        assertTrue(values.none { it == "bc" })
    }

    @Test
    fun four_way_alternation_all_branches_reachable() {
        val values = samples("a|bc|def|ghij", 400)
        val expected = setOf("a", "bc", "def", "ghij")
        assertTrue(values.all { it in expected }, "bad=${values.filterNot { it in expected }}")
        val seen = values.toSet()
        assertEquals(expected, seen, "missing some branches: $seen")
    }

    // ---------- 6. エスケープと文字クラスの組み合わせ ----------

    @Test
    fun d_brace5_is_exactly_5_digits() {
        val values = samples("\\d{5}", 100)
        for (v in values) {
            assertEquals(5, v.length)
            assertTrue(v.all { it in '0'..'9' }, "v=<$v>")
        }
    }

    @Test
    fun w_brace10_is_exactly_10_word_chars() {
        val values = samples("\\w{10}", 100)
        for (v in values) {
            assertEquals(10, v.length)
            assertTrue(v.all { it.isLetterOrDigit() || it == '_' }, "v=<$v>")
        }
    }

    @Test
    fun d_w_combined_char_class_subsets_word() {
        // [\d\w] は \w と同じ母集合
        val values = samples("[\\d\\w]", 500)
        assertTrue(values.all { it.length == 1 && (it[0].isLetterOrDigit() || it[0] == '_') })
    }

    @Test
    fun ambiguous_d_dash_w_does_not_throw() {
        // 正規表現的には曖昧だが、落ちずに値を返すこと。
        repeat(30) { i ->
            val v = RegexValueGenerator.generate("[\\d-\\w]", Random(i.toLong()))
            // 1 文字の何か
            assertEquals(1, v.length, "v=<$v>")
        }
    }

    // ---------- 7. 決定性の厳格検証 ----------

    @Test
    fun deterministic_across_100_runs_for_complex_patterns() {
        val patterns = listOf(
            "[a-z]{5,10}",
            "\\d{3}-\\d{4}",
            "(cat|dog|fish){2,4}",
            "[A-Za-z0-9_-]{3,20}",
            "(?:foo|bar)(?:\\d+)(?:[a-z]{2})",
            "\\w+@\\w+\\.(com|org)",
            "#[0-9a-fA-F]{6}",
            "([a-z]{3}|\\d{3}){2,3}",
            "(?i:hello)-\\d{2,4}",
            "(?:abc|def){1,5}\\s\\w{5}",
        )
        for (p in patterns) {
            val first = RegexValueGenerator.generate(p, Random(42))
            repeat(100) {
                val again = RegexValueGenerator.generate(p, Random(42))
                assertEquals(first, again, "pattern=$p iter=$it")
            }
        }
    }

    @Test
    fun two_separate_random_instances_with_same_seed_agree() {
        val p = "[a-zA-Z0-9]{1,8}-(cat|dog)"
        for (seed in 0L..50L) {
            val a = RegexValueGenerator.generate(p, Random(seed))
            val b = RegexValueGenerator.generate(p, Random(seed))
            assertEquals(a, b, "seed=$seed")
        }
    }

    @Test
    fun nested_alternation_quantifier_is_deterministic_per_seed() {
        val p = "([a-z]{3,5}|\\d{3,5}){3}"
        for (seed in 0L..100L) {
            val a = RegexValueGenerator.generate(p, Random(seed))
            val b = RegexValueGenerator.generate(p, Random(seed))
            assertEquals(a, b, "seed=$seed")
        }
    }

    // ---------- 8. エッジ量指定子 ----------

    @Test
    fun brace_ten_thousand_produces_exact_length() {
        // 巨大ケース: n=10000 で長さ 10000 の 'a' が返る
        val v = RegexValueGenerator.generate("a{10000}", Random(0))
        assertEquals(10000, v.length)
        assertTrue(v.all { it == 'a' })
    }

    @Test
    fun star_with_maxRepeat_zero_is_always_empty() {
        val values = samples("a*", 100, maxRepeat = 0)
        assertTrue(values.all { it == "" }, "non-empty=${values.filter { it != "" }}")
    }

    @Test
    fun plus_with_maxRepeat_zero_is_always_single_char() {
        // min=1, max=maxRepeat+1=1
        val values = samples("a+", 100, maxRepeat = 0)
        assertTrue(values.all { it == "a" })
    }

    @Test
    fun optional_is_empty_or_single_char() {
        val values = samples("a?", 300)
        assertTrue(values.all { it == "" || it == "a" })
        assertTrue(values.any { it == "" })
        assertTrue(values.any { it == "a" })
    }

    // ---------- 9. ネスト構造 ----------

    @Test
    fun nested_alternation_two_level_is_single_char_abc() {
        val values = samples("((a|b)|c)", 300)
        assertTrue(values.all { it == "a" || it == "b" || it == "c" }, "bad=${values.filterNot { it in setOf("a", "b", "c") }}")
        assertEquals(setOf("a", "b", "c"), values.toSet())
    }

    @Test
    fun nested_grouped_alternations_pairs() {
        val values = samples("((a|b)(c|d))", 300)
        val allowed = setOf("ac", "ad", "bc", "bd")
        assertTrue(values.all { it in allowed }, "bad=${values.filterNot { it in allowed }}")
        // 4 通りが全部出る想定（300 seed あれば非常に高確率）
        assertEquals(allowed, values.toSet())
    }

    @Test
    fun nested_alternation_plus_is_nonempty_and_abc_only() {
        val values = samples("(a|(b|c))+", 300, maxRepeat = 5)
        assertTrue(values.all { it.isNotEmpty() }, "empty found")
        assertTrue(values.all { s -> s.all { it in setOf('a', 'b', 'c') } })
    }

    // ---------- 10. 決定的 Sanity ----------

    @Test
    fun empty_pattern_is_always_empty() {
        repeat(30) { i ->
            assertEquals("", RegexValueGenerator.generate("", Random(i.toLong())))
        }
    }

    @Test
    fun single_literal_a_is_always_a() {
        repeat(30) { i ->
            assertEquals("a", RegexValueGenerator.generate("a", Random(i.toLong())))
        }
    }

    @Test
    fun literal_abc_is_always_abc() {
        repeat(30) { i ->
            assertEquals("abc", RegexValueGenerator.generate("abc", Random(i.toLong())))
        }
    }

    @Test
    fun escaped_dot_alone_is_always_dot() {
        repeat(30) { i ->
            assertEquals(".", RegexValueGenerator.generate("\\.", Random(i.toLong())))
        }
    }

    @Test
    fun caret_dollar_alone_is_always_empty() {
        repeat(30) { i ->
            assertEquals("", RegexValueGenerator.generate("^$", Random(i.toLong())))
        }
    }

    @Test
    fun big_A_big_Z_alone_is_always_empty() {
        repeat(30) { i ->
            assertEquals("", RegexValueGenerator.generate("\\A\\Z", Random(i.toLong())))
        }
    }

    // ---------- 11. アルタネーション境界の偏り検出 ----------

    @Test
    fun five_way_alternation_is_roughly_uniform() {
        val values = samples("a|b|c|d|e", 1000)
        val h = histogram(values)
        for (k in listOf("a", "b", "c", "d", "e")) {
            val c = h[k] ?: 0
            // 一様なら期待値 200、ある程度ゆるい閾値で 100..300
            assertTrue(c in 100..300, "$k count=$c h=$h")
        }
    }

    @Test
    fun uneven_branch_lengths_still_balanced_frequency() {
        // `aa|b` でも実装は枝を等確率で引くため、a と b の頻度はおおむね半々になる
        val values = samples("aa|b", 400)
        val countAA = values.count { it == "aa" }
        val countB = values.count { it == "b" }
        assertEquals(400, countAA + countB, "unexpected values=$values")
        assertTrue(countAA in 120..280, "aa=$countAA b=$countB")
        assertTrue(countB in 120..280, "aa=$countAA b=$countB")
    }

    // ---------- 12. Lookaround は長さ 0 ----------

    @Test
    fun lookahead_then_x_is_generator_skipped_to_x() {
        // 実際の Regex では先読み条件も満たす必要がある。ここでは generator 固有の skip 契約を検証する。
        val values = samples("(?=.*)x", 100)
        assertTrue(values.all { it == "x" })
    }

    @Test
    fun x_then_lookahead_then_y_is_generator_skipped_to_xy() {
        val values = samples("x(?=.*)y", 100)
        assertTrue(values.all { it == "xy" })
    }

    @Test
    fun negative_lookahead_is_generator_skipped_to_outer_value() {
        val values = samples("(?!abc)xyz", 100)
        assertTrue(values.all { it == "xyz" })
    }

    @Test
    fun lookbehind_positive_is_generator_skipped_to_outer_value() {
        val values = samples("(?<=\\d+)foo", 50)
        assertTrue(values.all { it == "foo" })
    }

    // ---------- 13. その他の細部検証 ----------

    @Test
    fun single_char_brace_range_covers_full_span() {
        // {2,6} で 2 から 6 の長さが seed 200 のうちに全部出ることを期待
        val lengths = samples("a{2,6}", 300).map { it.length }.toSet()
        assertEquals(setOf(2, 3, 4, 5, 6), lengths)
    }

    @Test
    fun star_covers_all_lengths_zero_through_max() {
        val lengths = samples("a*", 300, maxRepeat = 5).map { it.length }.toSet()
        assertEquals(setOf(0, 1, 2, 3, 4, 5), lengths)
    }

    @Test
    fun plus_covers_lengths_one_through_maxRepeat_plus_one() {
        val lengths = samples("a+", 300, maxRepeat = 5).map { it.length }.toSet()
        assertEquals(setOf(1, 2, 3, 4, 5, 6), lengths)
    }

    @Test
    fun digit_brace_3_never_produces_non_digit_character() {
        // \d{3} はきっかり 3 桁の数字
        val values = samples("\\d{3}", 500)
        for (v in values) {
            assertEquals(3, v.length, "v=<$v>")
            assertTrue(v.all { it in '0'..'9' }, "v=<$v>")
        }
    }

    @Test
    fun charclass_fullword_minus_underscore_has_no_underscore_oh_wait_ok_noop() {
        // [a-zA-Z0-9] は '_' を含まない
        val values = samples("[a-zA-Z0-9]", 500)
        assertTrue(values.none { it == "_" })
        assertTrue(values.all { it.length == 1 && (it[0].isLetterOrDigit()) })
    }
}
