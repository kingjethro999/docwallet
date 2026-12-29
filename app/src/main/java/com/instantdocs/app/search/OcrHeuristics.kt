package com.instantdocs.app.search

import java.util.Locale

/**
 * Pure Kotlin helpers for orientation box unrotation, OCR readability scoring,
 * and clean language-safe document title suggestion.
 */
object OcrHeuristics {
    private val whitespaceRegex = Regex("\\s+")
    private val edgePunctRegex = Regex("^[^A-Za-z0-9(]+|[^A-Za-z0-9)]+$")
    private val wordRegex = Regex("[A-Za-z]+")
    private val dateOrIdRegex = Regex("^[0-9/\\-:.\\s]+$")
    private val emailOrUrlRegex = Regex("(https?://|www\\.|@)", RegexOption.IGNORE_CASE)
    private val phoneLikeRegex = Regex(".*\\d{7,}.*")
    private val tripleVowelRegex = Regex("[aeiou]{3,}", RegexOption.IGNORE_CASE)
    private val longConsonantRegex = Regex("[^aeiouy]{5,}", RegexOption.IGNORE_CASE)

    private val allowedTripleVowelFragments = setOf("eau", "iou", "que", "oui", "ueu", "aya", "eou", "iao", "uai")

    private val disclaimerPrefixes =
        listOf(
            "you will",
            "please note",
            "this slip",
            "disclaimer",
            "note:",
            "warning:",
            "do not",
            "terms and",
            "for inquiries",
            "copyright",
        )

    private val headingNouns =
        setOf(
            "passport",
            "license",
            "licence",
            "identity",
            "identification",
            "certificate",
            "diploma",
            "degree",
            "transcript",
            "admission",
            "registration",
            "contract",
            "offer",
            "letter",
            "resume",
            "curriculum",
            "receipt",
            "invoice",
            "statement",
            "pitch",
            "deck",
            "agreement",
            "payslip",
            "slip",
            "card",
            "visa",
            "report",
            "proposal",
            "enrollment",
        )

    private val acronyms =
        setOf(
            "ID",
            "IDS",
            "CV",
            "NIN",
            "NINS",
            "PDF",
            "DOC",
            "DOCX",
            "USA",
            "UK",
            "EU",
            "VAT",
            "TIN",
            "BVN",
            "PIN",
            "HR",
            "IT",
            "BSC",
            "MSC",
            "PHD",
            "MBA",
            "GPA",
            "DOB",
            "NGN",
            "USD",
            "GBP",
            "EUR",
        )

    private val minorTitleWords =
        setOf("of", "the", "and", "for", "to", "in", "on", "at", "by", "from", "with", "a", "an", "or")

    private val commonWords =
        setOf(
            "the",
            "of",
            "and",
            "for",
            "to",
            "in",
            "on",
            "with",
            "from",
            "by",
            "is",
            "are",
            "was",
            "were",
            "be",
            "your",
            "you",
            "this",
            "that",
            "these",
            "those",
            "all",
            "not",
            "at",
            "as",
            "or",
            "an",
            "it",
            "its",
            "we",
            "our",
            "has",
            "have",
            "will",
            "can",
            "may",
            "must",
            "who",
            "per",
            "no",
            "national",
            "identity",
            "identification",
            "management",
            "system",
            "number",
            "slip",
            "card",
            "passport",
            "driver",
            "drivers",
            "license",
            "licence",
            "visa",
            "birth",
            "voter",
            "citizenship",
            "certificate",
            "diploma",
            "degree",
            "graduation",
            "university",
            "college",
            "school",
            "academy",
            "academic",
            "transcript",
            "admission",
            "enrollment",
            "enrolment",
            "registration",
            "course",
            "student",
            "exam",
            "examination",
            "result",
            "results",
            "grades",
            "semester",
            "faculty",
            "employment",
            "contract",
            "offer",
            "appointment",
            "letter",
            "agreement",
            "company",
            "signed",
            "employer",
            "employee",
            "position",
            "role",
            "resume",
            "curriculum",
            "vitae",
            "experience",
            "education",
            "skills",
            "profile",
            "references",
            "career",
            "work",
            "summary",
            "objective",
            "receipt",
            "invoice",
            "payment",
            "paid",
            "transaction",
            "successful",
            "fee",
            "fees",
            "tuition",
            "amount",
            "total",
            "balance",
            "subtotal",
            "tax",
            "vat",
            "bank",
            "statement",
            "account",
            "transfer",
            "beneficiary",
            "recipient",
            "sender",
            "narration",
            "remark",
            "reference",
            "session",
            "order",
            "utility",
            "bill",
            "medical",
            "hospital",
            "health",
            "insurance",
            "policy",
            "report",
            "proposal",
            "pitch",
            "deck",
            "presentation",
            "slides",
            "revenue",
            "business",
            "model",
            "market",
            "traction",
            "product",
            "team",
            "plan",
            "roadmap",
            "project",
            "document",
            "official",
            "authority",
            "republic",
            "federal",
            "state",
            "ministry",
            "department",
            "office",
            "agency",
            "board",
            "commission",
            "council",
            "citizen",
            "holder",
            "surname",
            "given",
            "first",
            "last",
            "middle",
            "name",
            "names",
            "address",
            "date",
            "issue",
            "issued",
            "expiry",
            "expires",
            "valid",
            "validity",
            "gender",
            "sex",
            "male",
            "female",
            "nationality",
            "country",
            "place",
            "phone",
            "email",
            "signature",
            "authorized",
            "lease",
            "tenancy",
            "rental",
            "rent",
            "salary",
            "payslip",
            "payroll",
            "notice",
            "confirmation",
            "verification",
            "application",
            "form",
            "record",
            "records",
            "copy",
            "original",
            "details",
            "information",
            "personal",
            "contact",
            "service",
            "services",
            "charge",
            "charges",
            "price",
            "cost",
            "value",
            "currency",
            "credit",
            "debit",
            "cash",
            "check",
            "cheque",
            "approved",
            "status",
            "completed",
            "pending",
            "subject",
            "dear",
            "sincerely",
            "regards",
            "hello",
            "welcome",
            "thank",
            "thanks",
            "please",
            "hereby",
            "certify",
            "awarded",
            "conferred",
            "honors",
            "honours",
            "class",
            "year",
            "month",
            "day",
            "page",
            "pages",
            "title",
            "type",
            "code",
            "id",
            "serial",
            "tracking",
            "nin",
            "nins",
            "bvn",
            "cv",
            "pdf",
            "inc",
            "ltd",
            "llc",
            "corp",
            "org",
            "edu",
        )

    /**
     * Maps a normalized [0..1] bounding box produced by ML Kit on a bitmap rotated
     * by [rotationDegrees] clockwise back into the original 0-degree image coordinates.
     */
    fun unrotateBox(
        box: OcrWordBox,
        rotationDegrees: Int,
    ): OcrWordBox {
        val norm = ((rotationDegrees % 360) + 360) % 360
        val (l, t, r, b) =
            when (norm) {
                90 -> listOf(box.top, 1f - box.right, box.bottom, 1f - box.left)
                180 -> listOf(1f - box.right, 1f - box.bottom, 1f - box.left, 1f - box.top)
                270 -> listOf(1f - box.bottom, box.left, 1f - box.top, box.right)
                else -> listOf(box.left, box.top, box.right, box.bottom)
            }
        val cl = l.coerceIn(0f, 1f)
        val ct = t.coerceIn(0f, 1f)
        val cr = r.coerceIn(0f, 1f)
        val cb = b.coerceIn(0f, 1f)
        return OcrWordBox(
            text = box.text,
            left = minOf(cl, cr),
            top = minOf(ct, cb),
            right = maxOf(cl, cr),
            bottom = maxOf(ct, cb),
        )
    }

    /** Returns true if an alphabetic token looks like a real readable word or short acronym. */
    fun isPlausibleWord(raw: String): Boolean {
        val alpha = raw.trim().filter { it.isLetter() }
        if (alpha.isEmpty()) return false
        val upper = alpha.uppercase(Locale.US)
        val lower = alpha.lowercase(Locale.US)

        if (lower in commonWords || upper in acronyms) return true
        if (alpha.length == 1) return lower == "a" || lower == "i"

        // Allow 2-5 letter ALL-CAPS acronyms (e.g. "NIMC", "NINS", "PDF").
        if (alpha.length in 2..5 && alpha.all { it.isUpperCase() }) return true

        // Reject weird mixed inner casing like "aBcD" or "weOuR" (allow Title Case or camel prefixes).
        val innerUppers = alpha.drop(1).count { it.isUpperCase() }
        if (innerUppers > 0 && !alpha.all { it.isUpperCase() } && innerUppers > 1) return false

        val vowels = lower.count { it in "aeiouy" }
        if (alpha.length >= 4 && vowels == 0) return false

        // Reject vowel salads like "weour" unless they match a known English trigraph.
        val tripleMatch = tripleVowelRegex.find(lower)
        if (tripleMatch != null && allowedTripleVowelFragments.none { tripleMatch.value.contains(it) }) {
            return false
        }

        // Reject implausible consonant clusters like "ncul" or "bcdfg".
        if (longConsonantRegex.containsMatchIn(lower)) return false

        return true
    }

    /** Scores overall text readability across orientations so sideways gibberish loses cleanly. */
    fun readabilityScore(
        text: String,
        confidence: Float,
    ): Float {
        if (text.isBlank()) return 0f
        val words =
            wordRegex
                .findAll(text)
                .map { it.value }
                .filter { it.length >= 2 }
                .toList()
        if (words.isEmpty()) return 0f

        var recognized = 0
        var plausible = 0
        var implausible = 0
        for (w in words) {
            val lower = w.lowercase(Locale.US)
            if (lower in commonWords) {
                recognized++
                plausible++
            } else if (isPlausibleWord(w)) {
                plausible++
            } else {
                implausible++
            }
        }
        val base = (recognized * 3.0f + plausible * 1.0f - implausible * 1.5f).coerceAtLeast(0f)
        return base * confidence.coerceIn(0.2f, 1.0f)
    }

    /** True when the 0-degree OCR pass is clearly upright and readable (no extra passes needed). */
    fun isStrongOrientationRead(
        text: String,
        confidence: Float,
    ): Boolean {
        if (confidence < 0.72f || text.isBlank()) return false
        val words =
            wordRegex
                .findAll(text)
                .map { it.value }
                .filter { it.length >= 2 }
                .toList()
        if (words.size < 4) return false

        var recognized = 0
        var plausible = 0
        var implausible = 0
        for (w in words) {
            val lower = w.lowercase(Locale.US)
            if (lower in commonWords) {
                recognized++
                plausible++
            } else if (isPlausibleWord(w)) {
                plausible++
            } else {
                implausible++
            }
        }
        val ratioRecognized = recognized.toFloat() / words.size
        val ratioImplausible = implausible.toFloat() / words.size
        return plausible >= 4 && (recognized >= 3 || ratioRecognized >= 0.30f) && ratioImplausible <= 0.30f
    }

    /**
     * Picks a clean, human-readable document title from OCR output.
     * Rejects garbled/non-language lines and falls back to a clean category-based label
     * rather than dumping OCR noise into the Title field.
     */
    fun suggestTitle(
        ocr: String,
        fallback: String,
        category: String = "Other",
        confidence: Float = 0.75f,
    ): String {
        val cleanFallback = categoryFallbackTitle(fallback, category)
        if (ocr.isBlank()) return cleanFallback

        val lines =
            ocr
                .lines()
                .map { normalizeCandidateLine(it) }
                .filter { it.isNotBlank() }

        var bestLine: String? = null
        var bestScore = Float.NEGATIVE_INFINITY

        lines.forEachIndexed { index, line ->
            val score = scoreTitleCandidate(line, index, confidence)
            if (score > bestScore) {
                bestScore = score
                bestLine = line
            }
        }

        val winner = bestLine ?: return cleanFallback
        return formatTitleCaseIfAllCaps(winner).take(60).trim().ifBlank { cleanFallback }
    }

    private fun normalizeCandidateLine(raw: String): String =
        raw
            .replace(whitespaceRegex, " ")
            .trim()
            .replace(edgePunctRegex, "")
            .trim()

    private fun scoreTitleCandidate(
        line: String,
        lineIndex: Int,
        confidence: Float,
    ): Float {
        if (line.length !in 4..64) return Float.NEGATIVE_INFINITY
        val lower = line.lowercase(Locale.US)
        if (disclaimerPrefixes.any { lower.startsWith(it) }) return Float.NEGATIVE_INFINITY
        if (dateOrIdRegex.matches(line)) return Float.NEGATIVE_INFINITY
        if (emailOrUrlRegex.containsMatchIn(line)) return Float.NEGATIVE_INFINITY
        if (phoneLikeRegex.matches(line)) return Float.NEGATIVE_INFINITY

        val nonSpace = line.count { !it.isWhitespace() }.coerceAtLeast(1)
        val letterRatio = line.count { it.isLetter() }.toFloat() / nonSpace
        if (letterRatio < 0.60f) return Float.NEGATIVE_INFINITY

        val words = wordRegex.findAll(line).map { it.value }.toList()
        if (words.isEmpty() || words.none { it.length >= 3 }) return Float.NEGATIVE_INFINITY

        val plausibleCount = words.count { isPlausibleWord(it) }
        val recognizedCount = words.count { it.lowercase(Locale.US) in commonWords }

        // Strictly reject gibberish lines such as "Yol be nculied weour aal dentiy".
        if (plausibleCount.toFloat() / words.size < 0.70f) return Float.NEGATIVE_INFINITY
        if (recognizedCount == 0 && (confidence < 0.80f || words.size > 5)) return Float.NEGATIVE_INFINITY
        if (words.size >= 4 && recognizedCount.toFloat() / words.size < 0.35f) return Float.NEGATIVE_INFINITY

        var score = 0f
        score += recognizedCount * 4.0f
        score += (plausibleCount.toFloat() / words.size) * 6.0f

        val headingHits = words.count { it.lowercase(Locale.US) in headingNouns }
        score += headingHits * 10.0f

        if (line.length in 8..48) score += 5.0f
        if (words.size in 2..6) score += 5.0f
        if (lineIndex < 8) score += (8 - lineIndex) * 1.1f

        return score
    }

    private fun formatTitleCaseIfAllCaps(line: String): String {
        val letters = line.filter { it.isLetter() }
        val isAllCaps = letters.length >= 4 && letters.all { it.isUpperCase() }
        if (!isAllCaps) return line

        return line
            .split(" ")
            .mapIndexed { idx, token ->
                val cleanUpper = token.filter { it.isLetterOrDigit() }.uppercase(Locale.US)
                when {
                    cleanUpper in acronyms -> token.uppercase(Locale.US)
                    idx > 0 && cleanUpper.lowercase(Locale.US) in minorTitleWords -> token.lowercase(Locale.US)
                    else ->
                        token.lowercase(Locale.US).replaceFirstChar { ch ->
                            if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                        }
                }
            }.joinToString(" ")
    }

    private fun categoryFallbackTitle(
        fallback: String,
        category: String,
    ): String {
        val trimmed = fallback.trim()
        val isGeneric =
            trimmed.isBlank() ||
                trimmed.equals("Scanned document", ignoreCase = true) ||
                trimmed.equals("Uploaded document", ignoreCase = true) ||
                trimmed.equals("Scanned Document", ignoreCase = true) ||
                trimmed.equals("Uploaded Document", ignoreCase = true)

        if (!isGeneric) return trimmed

        return when (category) {
            "Identity" -> "Identity Document"
            "Education" -> "Education Document"
            "Work" -> "Work Document"
            "Receipts" -> "Payment Receipt"
            else -> if (trimmed.isBlank()) "Scanned Document" else formatTitleCaseIfAllCaps(trimmed)
        }
    }
}
