package fe.linksheet.module.resolver.domainrule

import java.util.regex.Pattern

/**
 * A regular expression that matches a host name.
 *
 * `java.util.regex.Pattern` has no match timeout on Android, so a pattern that backtracks
 * exponentially would freeze the sheet while it waits for the resolver. The safety of a pattern is
 * therefore a property of the pattern itself: [validateHostRegex] only accepts a small subset that
 * cannot backtrack exponentially, and every pattern outside that subset is rejected - when the rule
 * is saved and again when it is loaded, so a crafted backup cannot smuggle a dangerous pattern in.
 *
 * The accepted subset:
 * - literals, `.`, character classes and the anchors `^` and `$`
 * - groups `(...)` and non-capturing groups `(?:...)`, at most [MaxNestingDepth] levels deep
 * - one quantifier per atom: `*`, `+`, `?`, `{n}`, `{n,}` and `{n,m}`
 * - alternation
 *
 * The rejected subset:
 * - backreferences, lookarounds, atomic groups, inline flags and named groups
 * - possessive quantifiers and quantifiers stacked on a quantifier
 * - a group quantified by `*`, `+` or `{n,m}` whose body contains a quantifier or an alternation -
 *   the classic catastrophic backtracking shape
 * - a group quantified by `?` or `{0,1}` unless its body holds exactly one quantifier on a plain atom
 *   and neither an alternation nor a nested group
 * - a sequence with more than one ambiguous quantifier (`a*a*`, `a?a?`, `.*.*z`), because two of
 *   them can match the same text in more than one way, which is the shape that backtracks
 *   catastrophically
 * - `\p{...}` outside the ASCII whitelist, patterns longer than [MaxPatternLength] characters and
 *   patterns that do not compile
 */
private const val MaxPatternLength = 200

/** The deepest group nesting a host pattern may use. */
private const val MaxNestingDepth = 3

/** The number of compiled patterns that are kept for reuse. */
private const val MaxCacheEntries = 64

/** The unicode categories a host pattern may use. Everything else is rejected. */
private val AllowedUnicodeCategories = setOf("Lu", "Ll", "Nd")

/**
 * Checks whether [pattern] is a host regular expression of the safe subset.
 *
 * The check is a hand written scan of the pattern, not a match against a hostile input: a pattern
 * outside the subset is refused before it is ever compiled, so it can neither hang nor throw later.
 */
fun validateHostRegex(pattern: String): Boolean = compileIfValid(pattern) != null

/**
 * Compiles [pattern] into a [Pattern], or returns null when the pattern is not safe.
 *
 * The compiled patterns are cached, so a pattern that is resolved over and over is only compiled
 * once. The cache is bounded and drops the least recently used entry when it is full.
 */
internal fun compileHostRegex(pattern: String): Pattern? {
    if (pattern.isBlank() || pattern.length > MaxPatternLength) return null

    synchronized(compiledPatterns) {
        compiledPatterns[pattern]?.let { return it }
    }

    val compiled = compileIfValid(pattern) ?: return null

    synchronized(compiledPatterns) {
        compiledPatterns[pattern] = compiled
    }
    return compiled
}

/** The compiled host patterns, bounded and ordered by their last use. */
private val compiledPatterns = object : LinkedHashMap<String, Pattern>(16, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pattern>?): Boolean =
        size > MaxCacheEntries
}

/** Compiles [pattern] when it belongs to the safe subset, and returns null otherwise. */
private fun compileIfValid(pattern: String): Pattern? {
    if (pattern.isBlank() || pattern.length > MaxPatternLength) return null
    if (!HostRegexParser(pattern).isSafe()) return null

    return try {
        Pattern.compile(pattern)
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** How often an atom may repeat. */
private enum class QuantifierKind {
    /** The atom repeats exactly once, so it changes nothing. */
    EXACTLY_ONE,

    /** The atom may be missing, so it repeats at most once. */
    OPTIONAL,

    /** The atom repeats an unbounded or a multi valued number of times. */
    REPEAT,
}

/** A quantifier of the safe subset. */
private class RegexQuantifier(val kind: QuantifierKind)

/** A node of the parsed pattern. */
private sealed interface RegexNode

/** An element that can carry a quantifier. */
private sealed class RegexElement : RegexNode {
    var quantifier: RegexQuantifier? = null
}

/** A literal, a dot, an anchor or a character class. */
private class RegexAtom : RegexElement()

/** A group, with the nodes of its body. */
private class RegexGroup(val body: List<RegexNode>) : RegexElement()

/** An alternation of branches. */
private class RegexAlternation(val branches: List<List<RegexNode>>) : RegexNode

/** What a subtree of the pattern contains. */
private data class NodeStats(
    val quantifierCount: Int,
    val hasAlternation: Boolean,
    val hasNestedGroup: Boolean,
    val quantifierOverGroup: Boolean,
) {
    companion object {
        val EMPTY = NodeStats(
            quantifierCount = 0,
            hasAlternation = false,
            hasNestedGroup = false,
            quantifierOverGroup = false,
        )
    }
}

/**
 * Reads a pattern and decides whether it belongs to the safe subset.
 *
 * The parser walks the pattern once, building a small tree of atoms, groups and alternations. It
 * knows the regex constructs that are refused outright and it remembers where the quantifiers are,
 * so the group rules can be checked afterwards.
 */
private class HostRegexParser(private val source: String) {

    private var position = 0
    private var depth = 0
    private var failed = false

    /** Checks the pattern and returns whether it is safe to use. */
    fun isSafe(): Boolean {
        val branches = parseBranches() ?: return false
        if (failed || position != source.length) return false
        if (!branches.all { branch -> branch.all { hasSafeGroupQuantifiers(it) } }) return false
        // A sequence may hold at most one ambiguous quantifier: two of them in the same sequence
        // can match the same text in more than one way, which is the shape that backtracks
        // catastrophically. An optional quantifier is ambiguous as well, because it may or may not
        // consume the text in front of it.
        return branches.all { branch -> ambiguityCountOf(branch) <= 1 }
    }

    /** Parses the branches of an alternation, the whole pattern when it is not inside a group. */
    private fun parseBranches(): List<List<RegexNode>>? {
        val branches = mutableListOf<List<RegexNode>>()
        while (true) {
            val branch = parseSequence() ?: return null
            branches += branch
            if (position < source.length && source[position] == '|') {
                position++
                continue
            }
            return branches
        }
    }

    /** Parses the elements of one branch of an alternation. */
    private fun parseSequence(): List<RegexNode>? {
        val nodes = mutableListOf<RegexNode>()
        while (position < source.length) {
            val current = source[position]
            if (current == '|' || current == ')') break
            val node = parseElement() ?: return null
            nodes += node
        }
        return nodes
    }

    /** Parses one element and the quantifier that belongs to it. */
    private fun parseElement(): RegexNode? {
        val element = when (source[position]) {
            '(' -> parseGroup() ?: return null
            '[' -> parseCharacterClass() ?: return null
            '\\' -> {
                if (!parseEscape()) return null
                RegexAtom()
            }
            '.', '^', '$' -> {
                position++
                RegexAtom()
            }
            // a quantifier or a counted quantifier without an atom in front of it
            '*', '+', '?', '{' -> return null
            else -> {
                position++
                RegexAtom()
            }
        }
        return applyQuantifier(element)
    }

    /** Parses a group. Only plain and non-capturing groups are part of the subset. */
    private fun parseGroup(): RegexGroup? {
        position++
        if (position < source.length && source[position] == '?') {
            // lookarounds, atomic groups, inline flags and named groups are not part of the subset
            if (!source.startsWith("?:", position)) return null
            position += 2
        }

        depth++
        if (depth > MaxNestingDepth) return null

        val branches = parseBranches() ?: return null
        if (position >= source.length || source[position] != ')') return null
        position++
        depth--

        val body = if (branches.size == 1) branches[0] else listOf(RegexAlternation(branches))
        return RegexGroup(body)
    }

    /** Parses a character class. */
    private fun parseCharacterClass(): RegexAtom? {
        position++
        if (position < source.length && source[position] == '^') position++

        var first = true
        var closed = false
        while (position < source.length) {
            val current = source[position]
            if (current == ']' && !first) {
                position++
                closed = true
                break
            }
            first = false
            if (current == '\\') {
                if (!parseEscape()) return null
            } else {
                position++
            }
        }
        if (!closed) return null
        return RegexAtom()
    }

    /** Parses an escape sequence. */
    private fun parseEscape(): Boolean {
        position++
        if (position >= source.length) return false

        val current = source[position]
        when (current) {
            // character classes
            'd', 'D', 's', 'S', 'w', 'W' -> position++
            // zero width assertions
            'b', 'B', 'A', 'G', 'Z', 'z' -> position++
            // control characters
            'a', 'e', 'f', 'n', 'r', 't', 'v' -> position++
            'x' -> {
                position++
                if (!consumeHexDigits(2)) return false
            }
            'u' -> {
                position++
                if (!consumeHexDigits(4)) return false
            }
            'c' -> {
                position++
                if (position >= source.length) return false
                position++
            }
            '0' -> {
                position++
                if (!consumeOctalDigits()) return false
            }
            'p' -> return parseUnicodeCategory()
            else -> return when {
                // backreferences
                current in '1'..'9' -> false
                // negated unicode properties, quoted literals, named backreferences and the
                // constructs that are not part of the subset
                current == 'P' || current == 'Q' || current == 'E' || current == 'k' ||
                    current == 'N' || current == 'h' || current == 'R' || current == 'X' -> false
                // an unknown escape
                current.isLetterOrDigit() -> false
                // an escaped punctuation character is a literal
                else -> {
                    position++
                    true
                }
            }
        }
        return true
    }

    /** Parses a `\p{...}` property and checks it against the whitelist. */
    private fun parseUnicodeCategory(): Boolean {
        position++
        if (position >= source.length || source[position] != '{') return false
        position++

        val start = position
        while (position < source.length && source[position] != '}') position++
        if (position >= source.length) return false

        val name = source.substring(start, position)
        position++
        return name in AllowedUnicodeCategories
    }

    /** Consumes exactly [count] hexadecimal digits. */
    private fun consumeHexDigits(count: Int): Boolean {
        var consumed = 0
        while (consumed < count && position < source.length && source[position].isHexDigit()) {
            position++
            consumed++
        }
        return consumed == count
    }

    /** Whether the character is a hexadecimal digit. */
    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    /** Consumes the octal digits of an octal escape. */
    private fun consumeOctalDigits(): Boolean {
        var consumed = 0
        while (consumed < 2 && position < source.length && source[position] in '0'..'7') {
            position++
            consumed++
        }
        return consumed > 0
    }

    /** Reads the quantifier of an element, if there is one. */
    private fun applyQuantifier(element: RegexElement): RegexNode? {
        val quantifier = readQuantifier()
        if (failed) return null
        if (quantifier == null) return element

        element.quantifier = quantifier
        return element
    }

    /** Reads a quantifier, its lazy modifier and checks that nothing is stacked on it. */
    private fun readQuantifier(): RegexQuantifier? {
        if (position >= source.length) return null

        val quantifier = when (source[position]) {
            '*' -> {
                position++
                RegexQuantifier(QuantifierKind.REPEAT)
            }
            '+' -> {
                position++
                RegexQuantifier(QuantifierKind.REPEAT)
            }
            '?' -> {
                position++
                RegexQuantifier(QuantifierKind.OPTIONAL)
            }
            '{' -> readCountedQuantifier() ?: return null
            else -> return null
        }

        if (position < source.length) {
            when (source[position]) {
                // the lazy (reluctant) modifier is harmless
                '?' -> position++
                // possessive quantifiers are not part of the subset
                '+' -> {
                    failed = true
                    return null
                }
                '*' -> {
                    failed = true
                    return null
                }
            }
        }

        // a second quantifier on the same element is a stacked quantifier
        if (position < source.length) {
            val next = source[position]
            if (next == '*' || next == '+' || next == '?' || next == '{') {
                failed = true
                return null
            }
        }

        return quantifier
    }

    /** Reads a counted quantifier such as `{2}` or `{1,3}`. */
    private fun readCountedQuantifier(): RegexQuantifier? {
        position++

        val minimumStart = position
        while (position < source.length && source[position] in '0'..'9') position++
        if (position == minimumStart) {
            failed = true
            return null
        }
        // A count that does not fit into an Int is not a count this subset knows: it is refused
        // instead of thrown, so the validator stays total for every input.
        val minimum = source.substring(minimumStart, position).toIntOrNull() ?: run {
            failed = true
            return null
        }

        var maximum = minimum
        if (position < source.length && source[position] == ',') {
            position++
            val maximumStart = position
            while (position < source.length && source[position] in '0'..'9') position++
            maximum = if (position == maximumStart) Int.MAX_VALUE else {
                source.substring(maximumStart, position).toIntOrNull() ?: run {
                    failed = true
                    return null
                }
            }
        }

        if (position >= source.length || source[position] != '}') {
            failed = true
            return null
        }
        position++

        if (maximum < minimum) {
            failed = true
            return null
        }

        val kind = when {
            minimum == 0 && maximum <= 1 -> QuantifierKind.OPTIONAL
            maximum == 1 -> QuantifierKind.EXACTLY_ONE
            else -> QuantifierKind.REPEAT
        }
        return RegexQuantifier(kind)
    }
}

/** Checks the group rules of the parsed pattern. */
private fun hasSafeGroupQuantifiers(node: RegexNode): Boolean = when (node) {
    is RegexAtom -> true
    is RegexAlternation -> node.branches.all { branch ->
        branch.all { hasSafeGroupQuantifiers(it) }
    }
    is RegexGroup -> {
        val quantifier = node.quantifier
        if (quantifier != null && !hasSafeGroupQuantifier(node, quantifier)) return false
        node.body.all { hasSafeGroupQuantifiers(it) }
    }
}

/**
 * Counts the ambiguous quantifiers of a sequence, including the ones inside its groups.
 *
 * Only the largest count of the alternation branches is used, because a pattern takes one branch.
 */
private fun ambiguityCountOf(nodes: List<RegexNode>): Int = nodes.sumOf { ambiguityCountOf(it) }

/** Counts the ambiguous quantifiers of a single node. */
private fun ambiguityCountOf(node: RegexNode): Int = when (node) {
    is RegexAtom -> when (node.quantifier?.kind) {
        // The atom may repeat many times: ambiguous.
        QuantifierKind.REPEAT -> 1
        // The atom may be missing: two optional atoms in the same sequence can match the same
        // text in more than one way, which is the exponential shape.
        QuantifierKind.OPTIONAL -> 1
        QuantifierKind.EXACTLY_ONE, null -> 0
    }
    is RegexGroup -> {
        val body = ambiguityCountOf(node.body)
        // The group's own quantifier only adds ambiguity when its body is unambiguous: an
        // ambiguous body already spends the budget of the sequence, so the group is not counted
        // twice. A group around an unambiguous body is ambiguous on its own, because it may be
        // missing or may repeat.
        val own = when {
            body != 0 -> 0
            node.quantifier?.kind == QuantifierKind.REPEAT -> 1
            node.quantifier?.kind == QuantifierKind.OPTIONAL -> 1
            else -> 0
        }
        maxOf(own, body)
    }
    is RegexAlternation -> node.branches.maxOf { ambiguityCountOf(it) }
}

/**
 * Checks the quantifier of a group against the body of that group.
 *
 * A group that repeats many times must not contain anything that can be matched in more than one
 * way, so it may not hold a quantifier or an alternation. A group that may be missing is allowed to
 * hold a single quantifier on a plain atom, which is the shape of the common host patterns.
 */
private fun hasSafeGroupQuantifier(group: RegexGroup, quantifier: RegexQuantifier): Boolean {
    val body = statsOf(group.body)
    return when (quantifier.kind) {
        QuantifierKind.REPEAT -> body.quantifierCount == 0 && !body.hasAlternation
        QuantifierKind.OPTIONAL -> body.quantifierCount == 1 && !body.hasAlternation &&
            !body.hasNestedGroup && !body.quantifierOverGroup
        QuantifierKind.EXACTLY_ONE -> true
    }
}

/** Collects what a list of nodes contains. */
private fun statsOf(nodes: List<RegexNode>): NodeStats {
    var stats = NodeStats.EMPTY
    for (node in nodes) {
        stats = stats.merge(statsOf(node))
    }
    return stats
}

/** Collects what a single node contains, including its own quantifier. */
private fun statsOf(node: RegexNode): NodeStats = when (node) {
    is RegexAtom -> NodeStats(
        quantifierCount = if (node.quantifier != null) 1 else 0,
        hasAlternation = false,
        hasNestedGroup = false,
        quantifierOverGroup = false,
    )
    is RegexAlternation -> {
        var stats = NodeStats.EMPTY
        for (branch in node.branches) {
            stats = stats.merge(statsOf(branch))
        }
        stats.copy(hasAlternation = true)
    }
    is RegexGroup -> {
        val body = statsOf(node.body)
        body.copy(
            quantifierCount = body.quantifierCount + if (node.quantifier != null) 1 else 0,
            hasNestedGroup = body.hasNestedGroup || node.body.any { it is RegexGroup },
            quantifierOverGroup = body.quantifierOverGroup || node.quantifier != null,
        )
    }
}

/** Merges two sets of statistics. */
private fun NodeStats.merge(other: NodeStats): NodeStats = NodeStats(
    quantifierCount = quantifierCount + other.quantifierCount,
    hasAlternation = hasAlternation || other.hasAlternation,
    hasNestedGroup = hasNestedGroup || other.hasNestedGroup,
    quantifierOverGroup = quantifierOverGroup || other.quantifierOverGroup,
)
