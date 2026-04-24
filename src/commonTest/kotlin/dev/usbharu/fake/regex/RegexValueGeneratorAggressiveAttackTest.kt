package dev.usbharu.fake.regex

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * さらに攻撃的なテスト群。`parseBraceRepeat` が silently drop する疑い、
 * 未対応構文の挙動、ゼロ幅アトムへの量指定子、ランダムファジングで
 * 既存テストが拾えていない壊れ方を炙り出す。
 */
class RegexValueGeneratorAggressiveAttackTest {

    private fun gen(pattern: String, seed: Long = 0, maxRepeat: Int = 5): String =
        RegexValueGenerator.generate(pattern, Random(seed), maxRepeat)

    private fun noThrow(label: String, block: () -> Unit) {
        try { block() } catch (e: Throwable) {
            fail("unexpected throw for $label: ${e::class.simpleName}: ${e.message}")
        }
    }

    // =========================================================
    // 1. 不正ブレースはリテラル化されるべき（best-effort）
    //    現実装は pos を先に進めてから validate するため silently drop している。
    // =========================================================

    @Test
    fun malformed_brace_with_letters_is_literal() {
        repeat(5) { i ->
            assertEquals("a{xyz}", gen("a{xyz}", i.toLong()))
        }
    }

    @Test
    fun empty_brace_body_is_literal() {
        repeat(5) { i ->
            assertEquals("a{}", gen("a{}", i.toLong()))
        }
    }

    @Test
    fun too_many_commas_brace_is_literal() {
        repeat(5) { i ->
            assertEquals("a{1,2,3}", gen("a{1,2,3}", i.toLong()))
        }
    }

    @Test
    fun non_numeric_lower_in_range_is_literal() {
        repeat(5) { i ->
            assertEquals("a{abc,5}", gen("a{abc,5}", i.toLong()))
        }
    }

    @Test
    fun non_numeric_upper_in_range_is_literal() {
        repeat(5) { i ->
            assertEquals("a{5,abc}", gen("a{5,abc}", i.toLong()))
        }
    }

    @Test
    fun whitespace_only_brace_is_literal() {
        repeat(5) { i ->
            assertEquals("a{   }", gen("a{   }", i.toLong()))
        }
    }

    @Test
    fun brace_with_leading_zero_is_valid_quantifier() {
        // {03} が 3 と解釈されること
        repeat(5) { i ->
            assertEquals("aaa", gen("a{03}", i.toLong()))
        }
    }

    @Test
    fun comma_only_brace_expands_to_0_to_maxRepeat() {
        // {,} = {0, maxRepeat}
        repeat(30) { i ->
            val v = gen("a{,}", i.toLong(), maxRepeat = 4)
            assertTrue(v.length in 0..4, "len=${v.length}")
            assertTrue(v.all { it == 'a' })
        }
    }

    // =========================================================
    // 2. 負数量指定子は非負クランプされて正常に生成される
    // =========================================================

    @Test
    fun negative_single_brace_produces_empty_string() {
        repeat(30) { i ->
            assertEquals("", gen("a{-1}", i.toLong()))
        }
    }

    @Test
    fun negative_lower_brace_produces_bounded_length() {
        // {-1,3} の上限は 3、下限は 0 にクランプ
        repeat(100) { i ->
            val v = gen("a{-1,3}", i.toLong())
            assertTrue(v.length in 0..3, "len=${v.length}, v=\"$v\"")
            assertTrue(v.all { it == 'a' })
        }
    }

    @Test
    fun negative_upper_brace_produces_bounded_length() {
        // {3,-1} は maxOf(3,-1)=3 で {3,3} 同等
        repeat(30) { i ->
            val v = gen("a{3,-1}", i.toLong())
            assertTrue(v.length in 0..3, "len=${v.length}")
        }
    }

    @Test
    fun both_negative_brace_produces_empty_or_bounded() {
        repeat(30) { i ->
            val v = gen("a{-5,-1}", i.toLong())
            assertTrue(v.length in 0..5, "len=${v.length}")
        }
    }

    // =========================================================
    // 3. エスケープメタ文字はすべて正確にリテラル化
    // =========================================================

    @Test
    fun escaped_metacharacters_produce_exact_literals() {
        val cases = listOf(
            "\\*" to "*",
            "\\+" to "+",
            "\\?" to "?",
            "\\(" to "(",
            "\\)" to ")",
            "\\{" to "{",
            "\\}" to "}",
            "\\[" to "[",
            "\\]" to "]",
            "\\|" to "|",
            "\\." to ".",
            "\\/" to "/",
            "\\^" to "^",
            "\\$" to "$",
        )
        for ((pattern, expected) in cases) {
            repeat(5) { i ->
                assertEquals(expected, gen(pattern, i.toLong()), "pattern=$pattern")
            }
        }
    }

    @Test
    fun double_backslash_produces_single_backslash() {
        repeat(5) { i ->
            assertEquals("\\", gen("\\\\", i.toLong()))
        }
    }

    // =========================================================
    // 4. ゼロ幅アトムに量指定子
    // =========================================================

    @Test
    fun quantifier_on_start_anchor_yields_empty() {
        repeat(5) { i ->
            assertEquals("", gen("^{3}", i.toLong()))
        }
    }

    @Test
    fun quantifier_on_end_anchor_yields_empty() {
        repeat(5) { i ->
            assertEquals("", gen("${'$'}{5}", i.toLong()))
        }
    }

    @Test
    fun quantifier_on_word_boundary_yields_empty() {
        repeat(5) { i ->
            assertEquals("", gen("\\b{3}", i.toLong()))
        }
    }

    @Test
    fun quantifier_on_lookahead_yields_empty() {
        repeat(5) { i ->
            assertEquals("", gen("(?=abc){10}", i.toLong()))
        }
    }

    @Test
    fun quantifier_on_lookbehind_yields_empty() {
        repeat(5) { i ->
            assertEquals("", gen("(?<=abc){5}", i.toLong()))
        }
    }

    @Test
    fun quantifier_on_empty_Q_E_yields_empty() {
        repeat(5) { i ->
            assertEquals("", gen("\\Q\\E{100}", i.toLong()))
        }
    }

    @Test
    fun quantifier_on_empty_group_yields_empty() {
        repeat(5) { i ->
            assertEquals("", gen("(?:){10}", i.toLong()))
        }
    }

    // =========================================================
    // 5. 未対応構文は落ちず、後続も壊さない
    // =========================================================

    @Test
    fun unicode_property_does_not_throw() {
        repeat(10) { i ->
            noThrow("\\p{L} seed=$i") { gen("\\p{L}", i.toLong()) }
            noThrow("\\p{Digit} seed=$i") { gen("\\p{Digit}", i.toLong()) }
            noThrow("\\P{L} seed=$i") { gen("\\P{L}", i.toLong()) }
        }
    }

    @Test
    fun backreference_does_not_throw() {
        repeat(10) { i ->
            noThrow("(a)\\1 seed=$i") { gen("(a)\\1", i.toLong()) }
            noThrow("(\\w+)\\1 seed=$i") { gen("(\\w+)\\1", i.toLong()) }
        }
    }

    @Test
    fun atomic_group_does_not_throw() {
        repeat(10) { i ->
            noThrow("(?>abc) seed=$i") { gen("(?>abc)", i.toLong()) }
        }
    }

    @Test
    fun conditional_group_does_not_throw() {
        repeat(10) { i ->
            noThrow("(?(1)yes|no) seed=$i") { gen("(?(1)yes|no)", i.toLong()) }
        }
    }

    @Test
    fun posix_class_does_not_throw() {
        repeat(10) { i ->
            noThrow("[[:alpha:]] seed=$i") { gen("[[:alpha:]]", i.toLong()) }
            noThrow("[[:digit:]] seed=$i") { gen("[[:digit:]]", i.toLong()) }
        }
    }

    // =========================================================
    // 6. ランダムパターンファジング（例外が出ない）
    // =========================================================

    @Test
    fun fuzz_random_patterns_do_not_throw() {
        val alphabet = "abc0 .[]{}()|*+?\\^\$-dwsDWS,:!=<>P#Qquxn/".toCharArray()
        val rnd = Random(1234)
        repeat(500) { iter ->
            val len = 1 + rnd.nextInt(25)
            val pattern = buildString {
                repeat(len) { append(alphabet[rnd.nextInt(alphabet.size)]) }
            }
            try {
                gen(pattern, iter.toLong(), maxRepeat = 3)
            } catch (e: Throwable) {
                fail("pattern=\"$pattern\", seed=$iter, err=${e::class.simpleName}: ${e.message}")
            }
        }
    }

    @Test
    fun fuzz_random_ascii_patterns_do_not_throw() {
        // 任意の ASCII 可印字 + バックスラッシュ + タブ + 改行
        val rnd = Random(5678)
        repeat(500) { iter ->
            val len = 1 + rnd.nextInt(20)
            val pattern = buildString {
                repeat(len) {
                    val c = (32 + rnd.nextInt(95)).toChar()
                    append(c)
                }
            }
            try {
                gen(pattern, iter.toLong(), maxRepeat = 3)
            } catch (e: Throwable) {
                fail("pattern=\"$pattern\", seed=$iter, err=${e::class.simpleName}: ${e.message}")
            }
        }
    }

    @Test
    fun fuzz_bracket_heavy_patterns_do_not_throw() {
        val rnd = Random(9999)
        val chars = "()[]{}|*+?\\".toCharArray()
        repeat(300) { iter ->
            val len = 1 + rnd.nextInt(30)
            val pattern = buildString {
                repeat(len) { append(chars[rnd.nextInt(chars.size)]) }
            }
            noThrow("pattern=\"$pattern\" seed=$iter") { gen(pattern, iter.toLong()) }
        }
    }

    // =========================================================
    // 7. 分布: n-way アルタネーションの全枝到達
    // =========================================================

    @Test
    fun ten_way_alternation_visits_all_branches() {
        val branches = ('0'..'9').map { it.toString() }
        val produced = (0 until 2000).map { i ->
            gen("(?:0|1|2|3|4|5|6|7|8|9)", i.toLong())
        }.toSet()
        for (b in branches) {
            assertTrue(b in produced, "branch $b never produced")
        }
    }

    @Test
    fun hundred_branch_alternation_survives() {
        val pattern = (0..99).joinToString("|") { "x$it" }
        repeat(50) { i ->
            val v = gen(pattern, i.toLong())
            assertTrue(v.startsWith("x"), "v=$v")
        }
    }

    // =========================================================
    // 8. 大きな量指定子の正確性
    // =========================================================

    @Test
    fun exact_brace_1000_produces_exact_length() {
        repeat(3) { i ->
            val v = gen("a{1000}", i.toLong())
            assertEquals(1000, v.length)
            assertTrue(v.all { it == 'a' })
        }
    }

    @Test
    fun exact_brace_10000_produces_exact_length() {
        val v = gen("a{10000}", 0)
        assertEquals(10000, v.length)
    }

    @Test
    fun range_brace_500_1000_respects_bounds() {
        repeat(20) { i ->
            val v = gen("a{500,1000}", i.toLong())
            assertTrue(v.length in 500..1000, "len=${v.length}")
        }
    }

    // =========================================================
    // 9. 文字クラス境界
    // =========================================================

    @Test
    fun empty_char_class_produces_empty_string() {
        repeat(5) { i ->
            assertEquals("", gen("[]", i.toLong()))
        }
    }

    @Test
    fun empty_negated_char_class_is_any_printable() {
        repeat(50) { i ->
            val v = gen("[^]", i.toLong())
            assertEquals(1, v.length)
            assertTrue(v[0] in ' '..'~', "v=$v")
        }
    }

    @Test
    fun char_class_hex_escape_generates_exact_char() {
        repeat(20) { i ->
            val v = gen("[\\x41]", i.toLong())
            assertEquals("A", v)
        }
    }

    @Test
    fun char_class_unicode_escape_generates_exact_char() {
        repeat(20) { i ->
            val v = gen("[\\u3042]", i.toLong())
            assertEquals("あ", v)
        }
    }

    // =========================================================
    // 10. \s は space/tab のみ
    // =========================================================

    @Test
    fun whitespace_escape_emits_only_space_or_tab() {
        val samples = (0 until 2000).map { gen("\\s", it.toLong()) }
        for (s in samples) {
            assertEquals(1, s.length)
            assertTrue(s[0] == ' ' || s[0] == '\t', "unexpected whitespace: \\u${s[0].code.toString(16)}")
        }
    }

    @Test
    fun whitespace_escape_emits_both_space_and_tab() {
        val samples = (0 until 2000).map { gen("\\s", it.toLong())[0] }.toSet()
        assertTrue(' ' in samples, "space never produced")
        assertTrue('\t' in samples, "tab never produced")
    }

    // =========================================================
    // 11. 連続量指定子
    // =========================================================

    @Test
    fun stacked_star_after_star_survives() {
        // a** は `a*` + リテラル `*`
        repeat(10) { i ->
            noThrow("a** seed=$i") { gen("a**", i.toLong()) }
        }
    }

    @Test
    fun star_after_plus_survives() {
        repeat(10) { i ->
            noThrow("a+* seed=$i") { gen("a+*", i.toLong()) }
        }
    }

    @Test
    fun quantifier_at_start_of_pattern_is_literal() {
        repeat(5) { i ->
            assertEquals("*abc", gen("*abc", i.toLong()))
        }
    }

    @Test
    fun plus_at_start_of_pattern_is_literal() {
        repeat(5) { i ->
            assertEquals("+abc", gen("+abc", i.toLong()))
        }
    }

    @Test
    fun question_at_start_of_pattern_is_literal() {
        repeat(5) { i ->
            assertEquals("?abc", gen("?abc", i.toLong()))
        }
    }

    // =========================================================
    // 12. 決定性をさらに強く
    // =========================================================

    @Test
    fun same_seed_produces_identical_output_100_times() {
        val pattern = "([a-z]{3,8}-\\d{2,5}){1,3}"
        val first = gen(pattern, 42L)
        repeat(100) { _ ->
            assertEquals(first, gen(pattern, 42L))
        }
    }

    @Test
    fun different_seeds_produce_different_outputs() {
        val pattern = "[a-z]{10,20}"
        val set = (0 until 100).map { gen(pattern, it.toLong()) }.toSet()
        assertTrue(set.size > 80, "too few unique: ${set.size}")
    }

    // =========================================================
    // 13. 制御文字 / 境界コードポイント
    // =========================================================

    @Test
    fun null_char_via_hex_escape() {
        repeat(5) { i ->
            val v = gen("\\x00", i.toLong())
            assertEquals(1, v.length)
            assertEquals(0, v[0].code)
        }
    }

    @Test
    fun high_ascii_via_hex_escape() {
        repeat(5) { i ->
            val v = gen("\\x7F", i.toLong())
            assertEquals(0x7F, v[0].code)
        }
    }

    @Test
    fun byte_max_via_hex_escape() {
        repeat(5) { i ->
            val v = gen("\\xFF", i.toLong())
            assertEquals(0xFF, v[0].code)
        }
    }

    @Test
    fun basic_plane_via_unicode_escape() {
        repeat(5) { i ->
            assertEquals(" ", gen("\\u0000", i.toLong()))
            assertEquals("�", gen("\\uFFFD", i.toLong()))
        }
    }

    // =========================================================
    // 14. emit の非破壊性（同じパターン構築済みツリーを複数回使うわけでは
    //     ないが、同一入力に対する呼び出し間で状態が漏れないこと）
    // =========================================================

    @Test
    fun repeated_calls_with_fresh_random_are_independent() {
        val patterns = listOf("\\d{5}", "[a-z]+", "(cat|dog|fish)", "\\w{3,6}")
        for (p in patterns) {
            val seeds = listOf(1L, 2L, 3L, 4L, 5L)
            val first = seeds.map { gen(p, it) }
            val second = seeds.map { gen(p, it) }
            assertEquals(first, second, "pattern=$p not deterministic across runs")
        }
    }

    // =========================================================
    // 15. 深いネスト（Stack ぎりぎり）
    // =========================================================

    @Test
    fun deep_group_nesting_500_survives() {
        val opens = "(".repeat(500)
        val closes = ")".repeat(500)
        val pattern = "${opens}a${closes}"
        repeat(3) { i ->
            noThrow("depth=500 seed=$i") {
                assertEquals("a", gen(pattern, i.toLong()))
            }
        }
    }

    @Test
    fun deep_alternation_nesting_200_survives() {
        // (a|(a|(a|(a|...a))))
        var pattern = "a"
        repeat(200) { pattern = "(a|$pattern)" }
        repeat(3) { i ->
            noThrow("alt depth=200 seed=$i") { gen(pattern, i.toLong()) }
        }
    }

    // =========================================================
    // 16. Sequence of mixed weird constructs
    // =========================================================

    @Test
    fun mixed_anchors_quantifiers_empty_group_compiles_and_generates() {
        val patterns = listOf(
            "^a\\Z",
            "\\A\\b\\B\\z",
            "(?=a)^(?!b)\\w+\$(?<=\\w)",
            "(?:)(?=x)(?!y)$",
            "\\Q\\E\\A\\Z"
        )
        for (p in patterns) {
            repeat(5) { i ->
                noThrow("pattern=\"$p\" seed=$i") { gen(p, i.toLong()) }
            }
        }
    }

    // =========================================================
    // 17. 文字クラス: 記号の扱い
    // =========================================================

    @Test
    fun hyphen_only_char_class_produces_hyphen() {
        repeat(5) { i ->
            assertEquals("-", gen("[-]", i.toLong()))
        }
    }

    @Test
    fun hyphen_at_start_is_literal() {
        repeat(30) { i ->
            val v = gen("[-a]", i.toLong())
            assertTrue(v == "-" || v == "a")
        }
    }

    @Test
    fun hyphen_at_end_is_literal() {
        repeat(30) { i ->
            val v = gen("[a-]", i.toLong())
            assertTrue(v == "-" || v == "a")
        }
    }

    @Test
    fun caret_not_at_first_is_literal() {
        repeat(30) { i ->
            val v = gen("[a^b]", i.toLong())
            assertTrue(v in setOf("a", "^", "b"))
        }
    }

    // =========================================================
    // 18. 合成正規表現パターン（実用的）
    // =========================================================

    @Test
    fun semver_pattern_matches_semver() {
        val re = Regex("^\\d+\\.\\d+\\.\\d+$")
        repeat(30) { i ->
            val v = gen("\\d+\\.\\d+\\.\\d+", i.toLong())
            assertTrue(re.matches(v), "v=$v")
        }
    }

    @Test
    fun ipv4_like_pattern_matches() {
        val re = Regex("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$")
        repeat(30) { i ->
            val v = gen("\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}", i.toLong())
            assertTrue(re.matches(v), "v=$v")
        }
    }

    @Test
    fun hex_color_pattern_matches() {
        val re = Regex("^#[0-9a-fA-F]{6}$")
        repeat(30) { i ->
            val v = gen("#[0-9a-fA-F]{6}", i.toLong())
            assertTrue(re.matches(v), "v=$v")
        }
    }

    // =========================================================
    // 19. 量指定子のゼロ回反復は確実に空
    // =========================================================

    @Test
    fun zero_brace_on_any_atom_is_empty() {
        val atoms = listOf("a", "\\d", "\\w", "[a-z]", "(abc)", ".", "(?:x|y)")
        for (a in atoms) {
            repeat(5) { i ->
                assertEquals("", gen("$a{0}", i.toLong()), "atom=$a seed=$i")
            }
        }
    }
}
