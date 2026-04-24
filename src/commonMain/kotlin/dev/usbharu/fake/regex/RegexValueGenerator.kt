package dev.usbharu.fake.regex

import kotlin.random.Random

/**
 * 任意の正規表現文字列から、その表現にマッチするサンプル文字列を生成する。
 *
 * サポートする構文:
 *   - リテラル / エスケープ (`\d \w \s \D \W \S \n \t \r \\` ほか任意文字のエスケープ)
 *   - 16 進エスケープ `\xHH` / Unicode エスケープ `\uHHHH`
 *   - リテラル引用 `\Q...\E`
 *   - 任意文字 `.`
 *   - 文字クラス `[a-z]` / `[^abc]`
 *   - 量指定子 `*` `+` `?` `{n}` `{n,m}` `{n,}`（末尾の `?` / `+` 修飾子 = 遅延・独占は許容して無視）
 *   - 選択 `|`
 *   - グループ `(...)` / 非捕獲 `(?:...)` / 名前付き `(?<name>...)` `(?P<name>...)`
 *   - インラインフラグ `(?i)` `(?i:...)` / コメント `(?#...)` はスキップ（意味は無視）
 *   - ルックアラウンド `(?=...)` `(?!...)` `(?<=...)` `(?<!...)` は長さ 0 として無視
 *   - アンカー `^` `$` `\A` `\Z` `\z` `\b` `\B`（生成時は無視）
 *
 * 未サポート: 後方参照、POSIX 文字クラス、Unicode カテゴリ、大文字小文字変換のフラグ意味論など。
 *
 * 無限量指定子 (`*` `+` `{n,}`) の上限は [maxRepeat] で制御する。
 * 不正な入力はできるだけ例外を投げずに best-effort で値を返す。
 */
public object RegexValueGenerator {

    /**
     * [pattern] にマッチする文字列を 1 つ返す。同じ [random] と同じ [pattern] なら
     * 同じ結果が返る（決定性）。
     */
    public fun generate(
        pattern: String,
        random: Random = Random.Default,
        maxRepeat: Int = 5,
    ): String {
        val node = RegexParser(pattern, maxRepeat).parseRegex()
        return emit(node, random)
    }

    private fun emit(node: RegexNode, random: Random): String = when (node) {
        RegexNode.Empty -> ""
        is RegexNode.Literal -> {
            if (node.chars.isEmpty()) ""
            else node.chars[random.nextInt(node.chars.size)].toString()
        }
        is RegexNode.Sequence -> node.parts.joinToString("") { emit(it, random) }
        is RegexNode.Alternation -> emit(node.options[random.nextInt(node.options.size)], random)
        is RegexNode.Repeat -> {
            val range = node.max - node.min + 1
            val count = if (range <= 1) node.min else node.min + random.nextInt(range)
            buildString { repeat(count) { append(emit(node.inner, random)) } }
        }
    }
}

internal sealed interface RegexNode {
    data object Empty : RegexNode
    data class Literal(val chars: List<Char>) : RegexNode
    data class Sequence(val parts: List<RegexNode>) : RegexNode
    data class Alternation(val options: List<RegexNode>) : RegexNode
    data class Repeat(val inner: RegexNode, val min: Int, val max: Int) : RegexNode
}

private val PRINTABLE_ASCII = (' '..'~').toList()
private val DIGITS = ('0'..'9').toList()
private val WORD = ('a'..'z').toList() + ('A'..'Z').toList() + DIGITS + '_'
private val WHITESPACE = listOf(' ', '\t')

internal class RegexParser(private val pattern: String, private val maxRepeat: Int) {
    private var pos = 0

    fun parseRegex(): RegexNode {
        // トップレベルでは stray `)` をリテラル扱いにして続行する。
        // `parseAlternation` 内で `)` を literal にしてしまうと、本来の group 内で
        // 終端を見落とすので、ここトップでだけ吸収する。
        val parts = mutableListOf<RegexNode>()
        while (pos < pattern.length) {
            val before = pos
            parts += parseAlternation()
            if (pos < pattern.length && pattern[pos] == ')') {
                parts += RegexNode.Literal(listOf(')'))
                pos++
            } else if (pos == before) {
                // 進まない場合のセーフティ。想定外の文字を 1 つ消費してループ無限化を防ぐ。
                pos++
            }
        }
        return when (parts.size) {
            0 -> RegexNode.Empty
            1 -> parts[0]
            else -> RegexNode.Sequence(parts)
        }
    }

    private fun parseAlternation(): RegexNode {
        val first = parseSequence()
        if (pos >= pattern.length || pattern[pos] != '|') return first
        val options = mutableListOf(first)
        while (pos < pattern.length && pattern[pos] == '|') {
            pos++
            options += parseSequence()
        }
        return RegexNode.Alternation(options)
    }

    private fun parseSequence(): RegexNode {
        val parts = mutableListOf<RegexNode>()
        while (pos < pattern.length && pattern[pos] != '|' && pattern[pos] != ')') {
            parts += parseRepeated()
        }
        return when (parts.size) {
            0 -> RegexNode.Empty
            1 -> parts[0]
            else -> RegexNode.Sequence(parts)
        }
    }

    private fun parseRepeated(): RegexNode {
        val atom = parseAtom()
        if (pos >= pattern.length) return atom
        val node: RegexNode = when (pattern[pos]) {
            '*' -> { pos++; RegexNode.Repeat(atom, 0, maxRepeat) }
            '+' -> { pos++; RegexNode.Repeat(atom, 1, maxRepeat + 1) }
            '?' -> { pos++; RegexNode.Repeat(atom, 0, 1) }
            '{' -> {
                val r = parseBraceRepeat(atom)
                if (r === atom) return atom
                r
            }
            else -> return atom
        }
        // 遅延量指定子 `?` / 独占量指定子 `+` は、マッチする文字列の集合を変えないため無視する。
        if (pos < pattern.length && (pattern[pos] == '?' || pattern[pos] == '+')) pos++
        return node
    }

    private fun parseBraceRepeat(atom: RegexNode): RegexNode {
        val end = pattern.indexOf('}', pos + 1)
        if (end < 0) return atom
        val body = pattern.substring(pos + 1, end)
        val parts = body.split(",")
        // まず validate する。無効なら pos を進めず atom を返し、呼び出し側の
        // parseSequence が `{`, body, `}` を個別のリテラルとして拾う。
        val (rawMin, rawMax) = when (parts.size) {
            1 -> {
                val n = parts[0].trim().toIntOrNull() ?: return atom
                n to n
            }
            2 -> {
                val leftRaw = parts[0].trim()
                val n = if (leftRaw.isEmpty()) 0 else (leftRaw.toIntOrNull() ?: return atom)
                val rightRaw = parts[1].trim()
                val m = when {
                    rightRaw.isEmpty() -> n + maxRepeat
                    else -> rightRaw.toIntOrNull() ?: return atom
                }
                n to m
            }
            else -> return atom
        }
        pos = end + 1
        // 負数や逆順は非負にクランプ。min <= max を保証。
        val min = maxOf(rawMin, 0)
        val max = maxOf(min, maxOf(rawMax, 0))
        return RegexNode.Repeat(atom, min, max)
    }

    private fun parseAtom(): RegexNode {
        if (pos >= pattern.length) return RegexNode.Empty
        return when (val c = pattern[pos]) {
            '(' -> parseGroup()
            '[' -> parseCharClass()
            '.' -> { pos++; RegexNode.Literal(PRINTABLE_ASCII) }
            '^', '$' -> { pos++; RegexNode.Empty }
            '\\' -> parseEscape()
            else -> { pos++; RegexNode.Literal(listOf(c)) }
        }
    }

    private fun parseGroup(): RegexNode {
        pos++ // consume '('
        if (pos < pattern.length && pattern[pos] == '?') {
            return parseSpecialGroup()
        }
        val inner = parseAlternation()
        if (pos < pattern.length && pattern[pos] == ')') pos++
        return inner
    }

    /** `(?` まで来ている前提で、拡張グループ構文を処理する。 */
    private fun parseSpecialGroup(): RegexNode {
        pos++ // consume '?'
        if (pos >= pattern.length) return RegexNode.Empty
        return when (pattern[pos]) {
            ':' -> { pos++; parseInnerGroup() }
            '#' -> { skipToMatchingClose(); RegexNode.Empty }
            '=', '!' -> { skipToMatchingClose(); RegexNode.Empty }
            '<' -> {
                // (?<=...) (?<!...) はルックビハインド、(?<name>...) は名前付きグループ。
                if (pos + 1 < pattern.length && (pattern[pos + 1] == '=' || pattern[pos + 1] == '!')) {
                    skipToMatchingClose()
                    RegexNode.Empty
                } else {
                    val gt = pattern.indexOf('>', pos)
                    if (gt >= 0) pos = gt + 1
                    parseInnerGroup()
                }
            }
            'P' -> {
                // Python: (?P<name>...) 名前付き、 (?P=name) 後方参照
                if (pos + 1 < pattern.length && pattern[pos + 1] == '<') {
                    val gt = pattern.indexOf('>', pos)
                    if (gt >= 0) pos = gt + 1
                    parseInnerGroup()
                } else {
                    skipToMatchingClose()
                    RegexNode.Empty
                }
            }
            else -> {
                // (?i) (?-i) (?imsx) はフラグのみ、 (?i:...) はフラグ付きグループ。
                while (pos < pattern.length && pattern[pos] != ')' && pattern[pos] != ':') pos++
                if (pos < pattern.length && pattern[pos] == ':') {
                    pos++
                    parseInnerGroup()
                } else {
                    if (pos < pattern.length && pattern[pos] == ')') pos++
                    RegexNode.Empty
                }
            }
        }
    }

    private fun parseInnerGroup(): RegexNode {
        val inner = parseAlternation()
        if (pos < pattern.length && pattern[pos] == ')') pos++
        return inner
    }

    /** ネストを考慮して、対応する `)` の直後まで [pos] を進める。 */
    private fun skipToMatchingClose() {
        var depth = 1
        while (pos < pattern.length && depth > 0) {
            when (pattern[pos]) {
                '\\' -> pos = minOf(pos + 2, pattern.length)
                '(' -> { depth++; pos++ }
                ')' -> { depth--; pos++ }
                else -> pos++
            }
        }
    }

    private fun parseCharClass(): RegexNode {
        pos++
        var negate = false
        if (pos < pattern.length && pattern[pos] == '^') {
            negate = true
            pos++
        }
        val chars = mutableSetOf<Char>()
        while (pos < pattern.length && pattern[pos] != ']') {
            if (pattern[pos] == '\\' && pos + 1 < pattern.length) {
                pos++
                chars += readClassEscape()
                continue
            }
            val start = pattern[pos]
            pos++
            if (pos < pattern.length && pattern[pos] == '-' && pos + 1 < pattern.length && pattern[pos + 1] != ']') {
                pos++
                val end = pattern[pos]
                pos++
                if (start <= end) for (ch in start..end) chars += ch
                else chars += start
            } else {
                chars += start
            }
        }
        if (pos < pattern.length && pattern[pos] == ']') pos++
        return if (negate) {
            RegexNode.Literal(PRINTABLE_ASCII.filter { it !in chars })
        } else {
            RegexNode.Literal(chars.toList())
        }
    }

    /** `[...]` 内のエスケープ。`\xHH` / `\uHHHH` も受ける。 */
    private fun readClassEscape(): List<Char> {
        val c = pattern[pos]
        pos++
        return when (c) {
            'x' -> readHex(2)?.let { listOf(it.toChar()) } ?: listOf('x')
            'u' -> readHex(4)?.let { listOf(it.toChar()) } ?: listOf('u')
            else -> escapeChars(c)
        }
    }

    private fun parseEscape(): RegexNode {
        pos++ // consume backslash
        if (pos >= pattern.length) return RegexNode.Literal(listOf('\\'))
        return when (val c = pattern[pos]) {
            'Q' -> { pos++; parseLiteralQuote() }
            'A', 'z', 'Z', 'b', 'B' -> { pos++; RegexNode.Empty }
            'x' -> {
                pos++
                readHex(2)?.let { RegexNode.Literal(listOf(it.toChar())) }
                    ?: RegexNode.Literal(listOf('x'))
            }
            'u' -> {
                pos++
                readHex(4)?.let { RegexNode.Literal(listOf(it.toChar())) }
                    ?: RegexNode.Literal(listOf('u'))
            }
            else -> { pos++; RegexNode.Literal(escapeChars(c)) }
        }
    }

    private fun readHex(digits: Int): Int? {
        if (pos + digits > pattern.length) return null
        val hex = pattern.substring(pos, pos + digits)
        val code = hex.toIntOrNull(16) ?: return null
        pos += digits
        return code
    }

    /** `\Q` まで来た状態で呼ばれ、対応する `\E`（または文字列末尾）まで読む。 */
    private fun parseLiteralQuote(): RegexNode {
        val end = pattern.indexOf("\\E", pos)
        val raw = if (end < 0) {
            pattern.substring(pos).also { pos = pattern.length }
        } else {
            pattern.substring(pos, end).also { pos = end + 2 }
        }
        return when {
            raw.isEmpty() -> RegexNode.Empty
            raw.length == 1 -> RegexNode.Literal(listOf(raw[0]))
            else -> RegexNode.Sequence(raw.map { RegexNode.Literal(listOf(it)) })
        }
    }

    private fun escapeChars(c: Char): List<Char> = when (c) {
        'd' -> DIGITS
        'D' -> PRINTABLE_ASCII.filter { it !in DIGITS }
        'w' -> WORD
        'W' -> PRINTABLE_ASCII.filter { it !in WORD }
        's' -> WHITESPACE
        'S' -> PRINTABLE_ASCII.filter { it !in WHITESPACE }
        'n' -> listOf('\n')
        't' -> listOf('\t')
        'r' -> listOf('\r')
        else -> listOf(c)
    }
}
