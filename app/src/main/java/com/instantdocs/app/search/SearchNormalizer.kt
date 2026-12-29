package com.instantdocs.app.search

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToLong

data class ParsedQuery(
    val raw: String,
    val concepts: List<QueryConcept>,
    val amountMinorTargets: Set<Long>,
    val dateHintRange: LongRange?,
    val rawHighlightTerms: List<String>,
) {
    val isEmpty: Boolean get() = concepts.isEmpty() && amountMinorTargets.isEmpty()
}

data class QueryConcept(
    val primary: String,
    val isNumeric: Boolean,
    val synonyms: Set<String>,
    val isDocTypeTerm: Boolean,
)

/**
 * Pure Kotlin deterministic NLP normalizer, amount extractor, synonym expander,
 * multi-signal document type classifier, OCR-aware edit distance, and snippet builder.
 */
object SearchNormalizer {
    private val diacriticsRegex = Regex("\\p{Mn}+")
    private val hyphenLineBreakRegex = Regex("([A-Za-z])-\\s*\\r?\\n\\s*([A-Za-z])")
    private val camelBoundaryRegex = Regex("([a-z0-9])([A-Z])")
    private val separatorSplitRegex = Regex("[_\\-./\\\\]+")
    private val nonWordRegex = Regex("[^a-z0-9\\s]+")
    internal val whitespaceRegex = Regex("\\s+")
    private val queryCommaDigitRegex = Regex("(\\d),(\\d{3})\\b")
    private val queryCurrencyStripRegex = Regex("(?i)(?:₦|ngn|=n=|#|\\$|£|€)")
    private val queryPunctStripRegex = Regex("[^a-zA-Z0-9.\\s]+")
    internal val nonAlnumRegex = Regex("[^a-z0-9]+")

    // OCR repair: "30, 000" -> "30,000" when near currency symbol or money word.
    private val ocrMoneySpaceRegex =
        Regex(
            "((?:₦|ngn|=n=|#|\\$|£|€|\\bn\\s*|amount|total|paid|fee|tuition|payment|" +
                "price|sum|balance)\\D{0,10})(\\d{1,3}),\\s+(\\d{3})\\b",
            RegexOption.IGNORE_CASE,
        )

    // Currency-prefixed amounts: ₦30,000.00 | N30,000 | NGN 30000 | =N=30,000 | #30,000 | $30k
    private val currencyAmountRegex =
        Regex(
            "(?i)(?:(₦|ngn|=n=|#|n(?=\\s*\\d)|\\$|usd|£|gbp|€|eur)\\s*)" +
                "(\\d{1,3}(?:,\\d{3})+(?:\\.\\d{1,2})?|\\d+(?:\\.\\d{1,2})?(?:[km])?)\\b",
        )

    // Comma-formatted money or shorthand without explicit symbol (e.g. "30,000", "30,000.00", "30k", "1.5m").
    private val formattedAmountRegex =
        Regex("(?i)\\b(\\d{1,3}(?:,\\d{3})+(?:\\.\\d{1,2})?|\\d+(?:\\.\\d{1,2})?[km])\\b")

    // Keyword-adjacent plain integer (e.g. "amount 30000", "paid 30000").
    private val keywordAmountRegex =
        Regex(
            "(?i)\\b(?:amount|total|paid|fee|fees|tuition|payment|price|sum|balance|cost)" +
                "\\s*[:=-]?\\s*(\\d{3,8}(?:\\.\\d{1,2})?)\\b",
        )

    // Plain integer/shorthand token used during query parsing ("30000", "30k", "1.5m").
    private val numericTokenRegex = Regex("^\\d+(?:\\.\\d{1,2})?[km]?$")

    private val stopWords =
        setOf(
            "my",
            "the",
            "a",
            "an",
            "of",
            "for",
            "to",
            "in",
            "on",
            "at",
            "is",
            "with",
            "from",
            "show",
            "find",
            "get",
            "me",
            "please",
            "document",
            "documents",
            "doc",
            "docs",
            "file",
            "files",
            "that",
            "this",
            "i",
            "saved",
            "scanned",
            "uploaded",
        )

    private val docTypeKeywords =
        setOf(
            "cv",
            "resume",
            "curriculum",
            "vitae",
            "receipt",
            "receipts",
            "invoice",
            "payment",
            "pitch",
            "deck",
            "presentation",
            "slides",
            "certificate",
            "diploma",
            "transcript",
            "admission",
            "passport",
            "license",
            "licence",
            "id",
            "nin",
        )

    private val synonymGroups: List<Set<String>> =
        listOf(
            setOf("resume", "cv", "curriculum", "vitae"),
            setOf("receipt", "receipts", "payment", "paid", "invoice", "transaction", "fee", "fees", "proof"),
            setOf("deck", "pitch", "presentation", "slides"),
            setOf("license", "licence", "driver", "drivers", "driving"),
            setOf("passport", "visa", "identity", "identification", "id", "nin"),
            setOf("diploma", "degree", "graduation", "certificate", "certificates"),
            setOf("transcript", "grades", "academic"),
            setOf("admission", "enrollment", "registration", "matric", "student"),
            setOf("employment", "contract", "agreement", "offer", "appointment", "work", "job"),
            setOf("tuition", "school", "college", "university", "exam"),
        )

    private val synonymLookup: Map<String, Set<String>> =
        buildMap {
            for (group in synonymGroups) {
                for (term in group) {
                    val existing = this[term].orEmpty()
                    this[term] = (existing + group) - term
                }
            }
        }

    fun normalizeForIndex(raw: String): String {
        if (raw.isBlank()) return ""
        val dehyphenated = hyphenLineBreakRegex.replace(raw, "$1$2")
        val repairedMoney = repairOcrMoneySpacing(dehyphenated)
        val nfkc = Normalizer.normalize(repairedMoney, Normalizer.Form.NFKC)
        val noDiacritics = diacriticsRegex.replace(nfkc, "")

        val tokens = LinkedHashSet<String>()

        // Preserve canonical numeric forms for all extracted money/number tokens.
        for (amt in extractAmounts(repairedMoney)) {
            val whole = amt.minor / 100L
            tokens.add(whole.toString())
        }

        // Preserve joined form + camelCase split forms for identifiers like PromptDock.
        val joinedRaw =
            noDiacritics
                .lowercase(Locale.US)
                .replace(separatorSplitRegex, " ")
                .replace(nonWordRegex, " ")
        for (t in whitespaceRegex.split(joinedRaw)) {
            if (t.isNotBlank()) tokens.add(t)
        }

        val camelSplit =
            camelBoundaryRegex
                .replace(noDiacritics, "$1 $2")
                .lowercase(Locale.US)
                .replace(separatorSplitRegex, " ")
                .replace(nonWordRegex, " ")
        for (t in whitespaceRegex.split(camelSplit)) {
            if (t.isNotBlank()) {
                val expanded = expandShorthandNumber(t)
                tokens.add(expanded ?: t)
            }
        }

        // Normalize comma-separated integers like 30,000 -> 30000 in token list too.
        val commaNumbers = Regex("\\b\\d{1,3}(?:,\\d{3})+(?:\\.\\d{1,2})?\\b").findAll(noDiacritics)
        for (m in commaNumbers) {
            parseMajorWhole(m.value)?.let { tokens.add(it.toString()) }
        }

        return tokens.joinToString(" ")
    }

    /** Normalized title text preserving camelCase splits and hyphen/underscore splits. */
    fun tokenizeTitle(rawTitle: String): String {
        val noExt = rawTitle.substringBeforeLast('.').ifBlank { rawTitle }
        val camel = camelBoundaryRegex.replace(noExt, "$1 $2")
        val cleaned =
            Normalizer
                .normalize(camel, Normalizer.Form.NFKC)
                .let { diacriticsRegex.replace(it, "") }
                .lowercase(Locale.US)
                .replace(separatorSplitRegex, " ")
                .replace(nonWordRegex, " ")
        val joined =
            noExt
                .lowercase(Locale.US)
                .replace(separatorSplitRegex, "")
                .replace(Regex("[^a-z0-9]"), "")
        val parts = whitespaceRegex.split(cleaned).filter { it.isNotBlank() }.toMutableSet()
        if (joined.length >= 3) parts.add(joined)
        return parts.joinToString(" ")
    }

    fun repairOcrMoneySpacing(text: String): String =
        ocrMoneySpaceRegex.replace(text) { m ->
            "${m.groupValues[1]}${m.groupValues[2]},${m.groupValues[3]}"
        }

    /**
     * Extracts monetary amounts in integer minor units (e.g. kobo/cents).
     * Phone numbers, long raw account numbers, and reference codes are ignored.
     */
    fun extractAmounts(raw: String): List<ExtractedAmount> {
        if (raw.isBlank()) return emptyList()
        val repaired = repairOcrMoneySpacing(raw)
        val seen = LinkedHashMap<Long, ExtractedAmount>()

        for (m in currencyAmountRegex.findAll(repaired)) {
            val symbol = m.groupValues[1]
            val numStr = m.groupValues[2]
            if (isLikelyNonAmountDigits(numStr, hasCurrency = true)) continue
            val minor = parseToMinorUnits(numStr) ?: continue
            val currency = normalizeCurrency(symbol)
            seen.putIfAbsent(minor, ExtractedAmount(minor = minor, currency = currency, raw = m.value.trim()))
        }

        for (m in formattedAmountRegex.findAll(repaired)) {
            val numStr = m.groupValues[1]
            if (isLikelyNonAmountDigits(numStr, hasCurrency = false)) continue
            val minor = parseToMinorUnits(numStr) ?: continue
            seen.putIfAbsent(minor, ExtractedAmount(minor = minor, currency = null, raw = m.value.trim()))
        }

        for (m in keywordAmountRegex.findAll(repaired)) {
            val numStr = m.groupValues[1]
            if (isLikelyNonAmountDigits(numStr, hasCurrency = false)) continue
            val minor = parseToMinorUnits(numStr) ?: continue
            seen.putIfAbsent(minor, ExtractedAmount(minor = minor, currency = null, raw = numStr))
        }

        return seen.values.toList()
    }

    private fun isLikelyNonAmountDigits(
        numStr: String,
        hasCurrency: Boolean,
    ): Boolean {
        val digitsOnly = numStr.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return true
        // Raw 10+ digit strings without comma grouping/currency are usually phone or account numbers.
        if (!hasCurrency && !numStr.contains(',') && !numStr.endsWith('k', true) && !numStr.endsWith('m', true)) {
            if (digitsOnly.length >= 10) return true
            if (digitsOnly.startsWith("0") && digitsOnly.length >= 7) return true
        }
        return false
    }

    private fun normalizeCurrency(rawSymbol: String): String? {
        val s = rawSymbol.lowercase(Locale.US).trim()
        return when {
            s == "₦" || s == "ngn" || s == "=n=" || s == "#" || s == "n" -> "NGN"
            s == "$" || s == "usd" -> "USD"
            s == "£" || s == "gbp" -> "GBP"
            s == "€" || s == "eur" -> "EUR"
            else -> null
        }
    }

    fun parseToMinorUnits(token: String): Long? {
        val cleaned =
            token
                .lowercase(Locale.US)
                .replace(",", "")
                .replace("₦", "")
                .replace("ngn", "")
                .replace("=n=", "")
                .replace("$", "")
                .replace("£", "")
                .replace("€", "")
                .replace("#", "")
                .trim()
        if (cleaned.isEmpty()) return null
        val multiplier =
            when {
                cleaned.endsWith("k") -> 1_000.0
                cleaned.endsWith("m") -> 1_000_000.0
                else -> 1.0
            }
        val numericPart = cleaned.trimEnd('k', 'm')
        if (numericPart.isEmpty()) return null
        val value = numericPart.toDoubleOrNull() ?: return null
        if (value <= 0.0 || value > 10_000_000_000.0) return null
        return (value * multiplier * 100.0).roundToLong()
    }

    private fun parseMajorWhole(raw: String): Long? = parseToMinorUnits(raw)?.let { it / 100L }

    private fun expandShorthandNumber(token: String): String? {
        if (!numericTokenRegex.matches(token)) return null
        if (!token.endsWith("k") && !token.endsWith("m")) return null
        val minor = parseToMinorUnits(token) ?: return null
        return (minor / 100L).toString()
    }

    /** Multi-signal rule classifier requiring at least 2 signals per document type. */
    fun classifyDocTypeTags(
        title: String,
        fullText: String,
        amounts: List<ExtractedAmount>,
    ): Pair<String?, String> {
        val combined = "$title\n$fullText".lowercase(Locale.US)

        fun countHits(vararg terms: String): Int = terms.count { combined.contains(it) }

        val cvSignals =
            countHits(
                "experience",
                "education",
                "skills",
                "profile",
                "curriculum vitae",
                "resume",
                "references",
                "projects",
            ) +
                if (combined.contains("@") && combined.contains("work")) 1 else 0
        val pitchSignals =
            countHits(
                "problem",
                "solution",
                "market",
                "traction",
                "business model",
                "revenue",
                "team",
                "investors",
                "pitch",
                "deck",
                "roadmap",
            )
        val receiptSignals =
            countHits(
                "receipt",
                "amount",
                "paid",
                "transaction successful",
                "beneficiary",
                "recipient",
                "sender",
                "narration",
                "remark",
                "session id",
                "reference",
                "invoice",
                "payment",
                "fee",
                "total",
            ) +
                if (amounts.isNotEmpty()) 1 else 0
        val certSignals =
            countHits(
                "certificate",
                "diploma",
                "degree",
                "graduation",
                "awarded",
                "hereby certify",
                "transcript",
                "university",
            )
        val idSignals =
            countHits(
                "passport",
                "driver's license",
                "drivers license",
                "driving licence",
                "national identity",
                "identity card",
                "date of birth",
                "nationality",
                "nin",
            )
        val letterSignals =
            countHits("dear ", "sincerely", "regards", "admission letter", "offer letter", "appointment", "agreement")

        val candidates =
            listOf(
                Triple("cv", cvSignals, "cv resume curriculum vitae work history"),
                Triple("pitch_deck", pitchSignals, "pitch deck presentation slides"),
                Triple("receipt", receiptSignals, "receipt payment proof of payment invoice transaction"),
                Triple("certificate", certSignals, "certificate diploma degree graduation transcript"),
                Triple("id_card", idSignals, "id identity passport license"),
                Triple("letter", letterSignals, "letter offer admission agreement"),
            ).filter { it.second >= 2 }
                .sortedByDescending { it.second }

        val winner = candidates.firstOrNull() ?: return null to ""
        return winner.first to winner.third
    }

    fun parseQuery(
        rawQuery: String,
        now: Long = System.currentTimeMillis(),
    ): ParsedQuery {
        val repaired = repairOcrMoneySpacing(rawQuery)
        val nfkc = Normalizer.normalize(repaired, Normalizer.Form.NFKC)
        val noDiacritics = diacriticsRegex.replace(nfkc, "")

        val amountTargets = LinkedHashSet<Long>()
        for (m in currencyAmountRegex.findAll(noDiacritics)) {
            parseToMinorUnits(m.groupValues[2])?.let { amountTargets.add(it) }
        }
        for (m in formattedAmountRegex.findAll(noDiacritics)) {
            parseToMinorUnits(m.groupValues[1])?.let { amountTargets.add(it) }
        }

        // Tokenize preserving decimal/shorthand money tokens before punctuation stripping.
        val prepped =
            noDiacritics
                .replace(queryCommaDigitRegex, "$1$2")
                .replace(queryCurrencyStripRegex, " ")
                .replace(queryPunctStripRegex, " ")
                .lowercase(Locale.US)

        val rawTokens =
            whitespaceRegex
                .split(prepped)
                .map { it.trim('.') }
                .filter { it.isNotBlank() }

        val filtered = rawTokens.filterNot { it in stopWords }
        val activeTokens = if (filtered.isEmpty()) rawTokens else filtered

        val concepts = mutableListOf<QueryConcept>()
        val seenPrimary = HashSet<String>()
        val highlightTerms = LinkedHashSet<String>()

        for (rawTok in activeTokens) {
            val isNumLike = numericTokenRegex.matches(rawTok)
            val expandedNum = if (isNumLike) expandShorthandNumber(rawTok) else null
            val primary = expandedNum ?: rawTok.replace(".", "")
            if (primary.isBlank()) continue

            if (isNumLike) {
                parseToMinorUnits(rawTok)?.let { amountTargets.add(it) }
                highlightTerms.add(primary)
                if (rawTok != primary) highlightTerms.add(rawTok)
            } else {
                highlightTerms.add(primary)
            }

            if (seenPrimary.add(primary)) {
                val syns = if (isNumLike) emptySet() else synonymLookup[primary].orEmpty()
                concepts.add(
                    QueryConcept(
                        primary = primary,
                        isNumeric = isNumLike,
                        synonyms = syns,
                        isDocTypeTerm = primary in docTypeKeywords,
                    ),
                )
            }
        }

        val dateHint = extractDateHint(rawTokens, now)
        return ParsedQuery(
            raw = rawQuery,
            concepts = concepts,
            amountMinorTargets = amountTargets,
            dateHintRange = dateHint,
            rawHighlightTerms = highlightTerms.toList(),
        )
    }

    private fun extractDateHint(
        tokens: List<String>,
        now: Long,
    ): LongRange? {
        val day = 24L * 60L * 60L * 1000L
        val joined = tokens.joinToString(" ")
        return when {
            "yesterday" in joined -> (now - 2 * day)..(now - day + 1)
            "today" in joined -> (now - day)..now
            "last week" in joined || "this week" in joined -> (now - 7 * day)..now
            "last month" in joined || "this month" in joined -> (now - 30 * day)..now
            "last year" in joined -> (now - 365 * day)..now
            else -> null
        }
    }

    /** Safely quotes a single literal token for SQLite FTS5 MATCH syntax. */
    fun escapeFtsToken(
        token: String,
        prefix: Boolean = false,
    ): String {
        val clean = token.replace("\"", "").replace("\u0000", "").trim()
        if (clean.isEmpty()) return "\"\""
        return if (prefix) "\"$clean\"*" else "\"$clean\""
    }

    /**
     * Weighted edit distance favoring common OCR confusions (0/o, 1/l/i, 5/s, rn/m).
     * Never use this on numeric tokens.
     */
    fun ocrEditDistance(
        aRaw: String,
        bRaw: String,
    ): Double {
        val a = aRaw.lowercase(Locale.US)
        val b = bRaw.lowercase(Locale.US)
        if (a == b) return 0.0
        val m = a.length
        val n = b.length
        if (abs(m - n) > 3) return 99.0

        val dp = Array(m + 1) { DoubleArray(n + 1) }
        for (i in 0..m) dp[i][0] = i.toDouble()
        for (j in 0..n) dp[0][j] = j.toDouble()

        for (i in 1..m) {
            for (j in 1..n) {
                val subCost =
                    when {
                        a[i - 1] == b[j - 1] -> 0.0
                        isOcrConfusion(a[i - 1], b[j - 1]) -> 0.5
                        else -> 1.0
                    }
                var best =
                    minOf(
                        dp[i - 1][j] + 1.0,
                        dp[i][j - 1] + 1.0,
                        dp[i - 1][j - 1] + subCost,
                    )
                // Adjacent transposition (e.g. "linclon" <-> "lincoln").
                if (i >= 2 && j >= 2 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = min(best, dp[i - 2][j - 2] + 0.75)
                }
                // "rn" <-> "m" OCR ligature confusion.
                if (i >= 2 && a[i - 2] == 'r' && a[i - 1] == 'n' && b[j - 1] == 'm') {
                    best = min(best, dp[i - 2][j - 1] + 0.5)
                }
                if (j >= 2 && b[j - 2] == 'r' && b[j - 1] == 'n' && a[i - 1] == 'm') {
                    best = min(best, dp[i - 1][j - 2] + 0.5)
                }
                dp[i][j] = best
            }
        }
        return dp[m][n]
    }

    fun isAcceptableTypo(
        queryTerm: String,
        vocabTerm: String,
    ): Boolean {
        if (queryTerm.length < 4 || vocabTerm.length < 3) return false
        if (queryTerm.any { it.isDigit() } || vocabTerm.any { it.isDigit() }) return false
        val maxDist = if (queryTerm.length <= 7) 1.0 else 2.0
        return ocrEditDistance(queryTerm, vocabTerm) <= maxDist
    }

    private fun isOcrConfusion(
        a: Char,
        b: Char,
    ): Boolean {
        val pair = setOf(a, b)
        return pair == setOf('0', 'o') ||
            pair == setOf('1', 'l') ||
            pair == setOf('1', 'i') ||
            pair == setOf('l', 'i') ||
            pair == setOf('5', 's')
    }

    /** Builds a clean 2-line contextual snippet around the first matching term. */
    fun buildContextualSnippet(
        pageText: String,
        terms: List<String>,
        maxLen: Int = 135,
    ): Pair<String, List<IntRange>> {
        val clean = pageText.replace(whitespaceRegex, " ").trim()
        if (clean.isEmpty()) return "" to emptyList()
        if (terms.isEmpty()) {
            return clean.take(maxLen) to emptyList()
        }

        val lower = clean.lowercase(Locale.US)
        val firstHitIndex =
            terms
                .mapNotNull { term ->
                    val idx = findMatchStart(lower, term.lowercase(Locale.US))
                    if (idx >= 0) idx else null
                }.minOrNull() ?: 0

        val leadContext = (maxLen / 3).coerceAtMost(42)
        val start = (firstHitIndex - leadContext).coerceAtLeast(0)
        val end = (start + maxLen).coerceAtMost(clean.length)
        val prefix = if (start > 0) "..." else ""
        val suffix = if (end < clean.length) "..." else ""
        val window = prefix + clean.substring(start, end).trim() + suffix
        return window to findHighlightRanges(window, terms)
    }

    private fun findNumericMatchRanges(
        lowerText: String,
        digits: String,
    ): List<IntRange> {
        val out = mutableListOf<IntRange>()
        val firstChar = digits[0]
        var start = lowerText.indexOf(firstChar, 0)
        while (start >= 0) {
            val prevIsDigit = start > 0 && lowerText[start - 1].isDigit()
            if (!prevIsDigit) {
                var ti = start
                var di = 0
                while (ti < lowerText.length && di < digits.length) {
                    val c = lowerText[ti]
                    if (c == digits[di]) {
                        ti++
                        di++
                    } else if (c == ',' && di > 0) {
                        ti++
                    } else {
                        break
                    }
                }
                val nextIsDigit = ti < lowerText.length && lowerText[ti].isDigit()
                if (di == digits.length && !nextIsDigit) {
                    out.add(start until ti)
                    start = lowerText.indexOf(firstChar, ti)
                    continue
                }
            }
            start = lowerText.indexOf(firstChar, start + 1)
        }
        return out
    }

    private fun findMatchStart(
        lowerText: String,
        lowerTerm: String,
    ): Int {
        val direct = lowerText.indexOf(lowerTerm)
        if (direct >= 0) return direct
        if (lowerTerm.length >= 4 && lowerTerm.all { it.isDigit() }) {
            return findNumericMatchRanges(lowerText, lowerTerm).firstOrNull()?.first ?: -1
        }
        return -1
    }

    /** Finds non-overlapping character ranges matching [terms] inside [text]. */
    fun findHighlightRanges(
        text: String,
        terms: List<String>,
    ): List<IntRange> {
        if (text.isEmpty() || terms.isEmpty()) return emptyList()
        val lower = text.lowercase(Locale.US)
        val raw = mutableListOf<IntRange>()

        for (term in terms.distinct().filter { it.length >= 2 }) {
            val t = term.lowercase(Locale.US)
            if (t.all { it.isDigit() } && t.length >= 4) {
                raw.addAll(findNumericMatchRanges(lower, t))
            } else {
                var idx = 0
                while (idx < lower.length) {
                    val found = lower.indexOf(t, idx)
                    if (found < 0) break
                    raw.add(found until (found + t.length))
                    idx = found + t.length
                }
            }
        }

        if (raw.isEmpty()) return emptyList()
        val sorted = raw.sortedWith(compareBy<IntRange> { it.first }.thenByDescending { it.last })
        val merged = mutableListOf<IntRange>()
        for (r in sorted) {
            val prev = merged.lastOrNull()
            if (prev == null || r.first > prev.last + 1) {
                merged.add(r)
            } else if (r.last > prev.last) {
                merged[merged.lastIndex] = prev.first..r.last
            }
        }
        return merged
    }

    fun formatAmountLabel(amt: ExtractedAmount): String {
        val whole = amt.minor / 100L
        val cents = amt.minor % 100L
        val grouped = "%,d".format(Locale.US, whole)
        val symbol =
            when (amt.currency) {
                "NGN" -> "₦"
                "USD" -> "$"
                "GBP" -> "£"
                "EUR" -> "€"
                else -> ""
            }
        return if (cents == 0L) "$symbol$grouped" else "$symbol$grouped.%02d".format(Locale.US, cents)
    }
}
