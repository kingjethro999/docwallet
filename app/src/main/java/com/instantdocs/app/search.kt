package com.instantdocs.app

/**
 * On-device natural-language finding over saved documents.
 *
 * People remember documents the way they say them ("my graduation certificate",
 * "the employment contract I scanned", "tuition payment receipt"), not by filename.
 * This engine tokenises the query, expands synonyms, tolerates misspellings,
 * matches against title + category + OCR-extracted content, honours loose
 * date hints ("yesterday", "last month"), and ranks by relevance then recency.
 * Everything runs in memory over a small personal index, so results are instant.
 */
object SearchEngine {
    private val stopWords =
        setOf(
            "my",
            "the",
            "a",
            "an",
            "of",
            "for",
            "to",
            "show",
            "find",
            "please",
            "document",
            "doc",
            "file",
            "that",
            "this",
            "i",
            "me",
            "saved",
            "scanned",
            "uploaded",
        )

    /** Words that mean the same thing to a user, whichever they typed. */
    private val synonyms: Map<String, Set<String>> =
        mapOf(
            "license" to setOf("license", "licence", "driving", "driver", "drivers"),
            "licence" to setOf("license", "licence", "driving", "driver", "drivers"),
            "driver" to setOf("driver", "drivers", "driving", "license", "licence"),
            "drivers" to setOf("driver", "drivers", "driving", "license", "licence"),
            "passport" to setOf("passport", "visa", "identity", "id"),
            "visa" to setOf("visa", "passport", "identity", "permit"),
            "nin" to setOf("nin", "national", "identity", "identification", "id"),
            "id" to setOf("id", "identity", "identification", "national", "passport"),
            "identity" to setOf("identity", "id", "national", "passport", "birth", "nin"),
            "identification" to setOf("identification", "identity", "id", "national"),
            "national" to setOf("national", "identity", "id", "nin"),
            "diploma" to setOf("diploma", "degree", "graduation", "certificate", "education"),
            "degree" to setOf("degree", "diploma", "graduation", "certificate", "education"),
            "graduation" to setOf("graduation", "degree", "diploma", "certificate", "education"),
            "certificate" to setOf("certificate", "diploma", "degree", "graduation", "accomplishment"),
            "transcript" to setOf("transcript", "grades", "education", "university", "college"),
            "course" to setOf("course", "registration", "enrollment", "student", "education"),
            "registration" to setOf("registration", "course", "enrollment", "student"),
            "admission" to setOf("admission", "letter", "student", "school", "education", "university"),
            "education" to setOf("education", "school", "student", "university", "college", "degree"),
            "student" to setOf("student", "school", "admission", "university", "college", "education"),
            "school" to setOf("school", "student", "admission", "university", "college", "education"),
            "employment" to setOf("employment", "work", "job", "offer", "contract", "letter"),
            "contract" to setOf("contract", "agreement", "work", "employment", "deal", "acquisition"),
            "agreement" to setOf("agreement", "contract", "deal", "acquisition", "work"),
            "acquisition" to setOf("acquisition", "contract", "agreement", "deal", "work"),
            "offer" to setOf("offer", "employment", "job", "letter", "work"),
            "work" to setOf("work", "job", "employment", "contract", "agreement", "offer"),
            "job" to setOf("job", "work", "employment", "offer", "contract"),
            "tuition" to setOf("tuition", "fee", "exam", "receipt", "payment", "receipts"),
            "exam" to setOf("exam", "tuition", "fee", "registration", "receipt", "education"),
            "fee" to setOf("fee", "tuition", "payment", "receipt", "receipts", "invoice"),
            "receipt" to setOf("receipt", "receipts", "payment", "paid", "invoice", "proof"),
            "receipts" to setOf("receipt", "receipts", "payment", "paid", "invoice", "proof"),
            "payment" to setOf("payment", "receipt", "receipts", "paid", "proof", "tuition", "fee"),
            "paid" to setOf("paid", "payment", "receipt", "receipts"),
            "invoice" to setOf("invoice", "receipt", "receipts", "payment", "billing"),
        )

    fun tokenize(text: String): List<String> =
        text
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .split(" ")
            .filter { it.isNotBlank() }

    /**
     * Results for [query]. Empty query = "ready fast" order:
     * most recently shown first, then most frequently shown, then newest.
     * Runs synchronously over the in-memory index, with no debounce delay.
     */
    fun search(
        docs: List<DocItem>,
        query: String,
        now: Long = System.currentTimeMillis(),
    ): List<DocItem> {
        val rawTokens = tokenize(query)
        if (rawTokens.isEmpty()) {
            return docs.sortedWith(
                compareByDescending<DocItem> { it.lastShownAt }
                    .thenByDescending { it.showCount }
                    .thenByDescending { it.createdAt },
            )
        }

        val expanded = expand(rawTokens.filterNot { it in stopWords })
        if (expanded.isEmpty()) return docs

        val dateHint = dateHint(rawTokens, now)

        return docs
            .map { doc -> doc to score(doc, expanded, dateHint) }
            .filter { (_, s) -> s > 0 }
            .sortedWith(
                compareByDescending<Pair<DocItem, Int>> { it.second }
                    .thenByDescending { it.first.lastShownAt }
                    .thenByDescending { it.first.createdAt },
            ).map { it.first }
    }

    private fun expand(tokens: List<String>): Set<String> {
        val out = mutableSetOf<String>()
        for (t in tokens) {
            out += t
            synonyms[t]?.let { out += it }
        }
        return out
    }

    /** Returns an inclusive epoch-ms range when the query mentions a loose date, else null. */
    private fun dateHint(
        tokens: List<String>,
        now: Long,
    ): LongRange? {
        val day = 24L * 60 * 60 * 1000
        val text = tokens.joinToString(" ")
        return when {
            "yesterday" in text -> (now - 2 * day)..(now - day + 1)
            "today" in text -> (now - day)..now
            "last week" in text || "this week" in text -> (now - 7 * day)..now
            "last month" in text || "this month" in text -> (now - 30 * day)..now
            "last year" in text -> (now - 365 * day)..now
            else -> null
        }
    }

    private fun score(
        doc: DocItem,
        queryTokens: Set<String>,
        dateHint: LongRange?,
    ): Int {
        var total = 0
        val titleTokens = tokenize(doc.title)
        val categoryTokens = tokenize(doc.category)
        val ocrTokens = tokenize(doc.ocrText).take(400)

        for (q in queryTokens) {
            total += bestMatch(q, titleTokens, exact = 10, prefix = 6, fuzzy = 5)
            total += bestMatch(q, categoryTokens, exact = 8, prefix = 5, fuzzy = 4)
            total += bestMatch(q, ocrTokens, exact = 3, prefix = 2, fuzzy = 2)
            // "scan"/"upload" wording: user said "the one I scanned"
            if (q == doc.source.lowercase()) total += 2
        }

        if (dateHint != null && doc.createdAt in dateHint) total += 15
        return total
    }

    private fun bestMatch(
        query: String,
        tokens: List<String>,
        exact: Int,
        prefix: Int,
        fuzzy: Int,
    ): Int {
        var best = 0
        for (t in tokens) {
            val s = tokenMatchScore(query, t, exact, prefix, fuzzy)
            if (s > best) best = s
            if (best == exact) break
        }
        return best
    }

    private fun tokenMatchScore(
        query: String,
        token: String,
        exact: Int,
        prefix: Int,
        fuzzy: Int,
    ): Int =
        when {
            query == token -> exact
            token.startsWith(query) || query.startsWith(token) -> prefix
            fuzzyMatch(query, token) -> fuzzy
            else -> 0
        }

    private fun fuzzyMatch(
        a: String,
        b: String,
    ): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 2) return false
        val allowed = if (minOf(a.length, b.length) <= 4) 1 else 2
        return levenshtein(a, b) <= allowed
    }

    private fun levenshtein(
        a: String,
        b: String,
    ): Int {
        if (a == b) return 0
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }
}
