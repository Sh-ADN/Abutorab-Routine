package com.abutorab.routine.data

const val MIN_VALID_DAY = 2
const val MAX_VALID_DAY = 6
private const val DEFAULT_DAYS_RANGE = "2-6"
private const val MAX_DAY_RANGE_SPAN = 10

val VALID_CLASSES: List<String> = listOf(
    "VI-A", "VI-B", "VII-A", "VII-B",
    "VIII-A", "VIII-B", "IX-A", "IX-B",
    "X-A", "X-B", "VI", "VII", "VIII", "IX", "X"
)

private val CLASS_TOKEN_REGEX = Regex("""^(VI|VII|VIII|IX|X|XI|XII)(-[A-Z])?$""")
private val CELL_SPLIT_REGEX = Regex("""(?<=\)),\s*|,\s*[\r\n]+|[\r\n]+| / """)

data class ParseProblem(
    val teacher: String,
    val period: Int,
    val originalText: String,
    val reason: String
)

data class ParseResult(
    val entries: List<RoutineEntry>,
    val problems: List<ParseProblem>
)

data class DayParseResult(
    val days: List<Int>,
    val problems: List<String>
)

fun parseDayRangesWithProblems(rangeStr: String): DayParseResult {
    val cleanStr = rangeStr.replace("(", "").replace(")", "").replace(" ", "")
    if (cleanStr.isEmpty()) {
        return DayParseResult(emptyList(), listOf("Empty day range"))
    }

    val days = mutableListOf<Int>()
    val problems = mutableListOf<String>()
    val parts = cleanStr.split(",")

    for (part in parts) {
        if (part.isEmpty()) {
            problems.add("Empty segment in day range '$rangeStr'")
        } else if (part.contains("-")) {
            val bounds = part.split("-")
            if (bounds.size != 2) {
                problems.add("Invalid day range '$part'")
            } else {
                val start = bounds[0].toIntOrNull()
                val end = bounds[1].toIntOrNull()
                if (start == null || end == null) {
                    problems.add("Non-numeric day range '$part'")
                } else if (start > end) {
                    problems.add("Reversed day range '$part'")
                } else if (end - start > MAX_DAY_RANGE_SPAN) {
                    problems.add("Day range '$part' is outside valid days $MIN_VALID_DAY..$MAX_VALID_DAY")
                } else {
                    if (start < MIN_VALID_DAY || end > MAX_VALID_DAY) {
                        problems.add("Day range '$part' is outside valid days $MIN_VALID_DAY..$MAX_VALID_DAY")
                    }
                    val validStart = maxOf(start, MIN_VALID_DAY)
                    val validEnd = minOf(end, MAX_VALID_DAY)
                    for (i in validStart..validEnd) {
                        days.add(i)
                    }
                }
            }
        } else {
            val day = part.toIntOrNull()
            if (day == null) {
                problems.add("Invalid day '$part'")
            } else if (day !in MIN_VALID_DAY..MAX_VALID_DAY) {
                problems.add("Day '$part' is outside valid days $MIN_VALID_DAY..$MAX_VALID_DAY")
            } else {
                days.add(day)
            }
        }
    }

    return DayParseResult(days.distinct().sorted(), problems)
}

fun parseDayRanges(rangeStr: String): List<Int> {
    return parseDayRangesWithProblems(rangeStr).days
}

private data class ExtractedClass(
    val className: String,
    val subjectPart: String,
    val fromRegexOnly: Boolean
)

private fun extractClassName(str: String): ExtractedClass? {
    for (c in VALID_CLASSES) {
        if (str == c || (str.endsWith(c) && str.length > c.length && str[str.length - c.length - 1].isWhitespace())) {
            val subjectPart = str.substring(0, str.length - c.length).trim()
            return ExtractedClass(c, subjectPart, fromRegexOnly = false)
        }
    }

    val lastWsIdx = str.indexOfLast { it.isWhitespace() }
    val trailingToken = if (lastWsIdx == -1) str else str.substring(lastWsIdx + 1)
    if (CLASS_TOKEN_REGEX.matches(trailingToken)) {
        val subjectPart = str.substring(0, str.length - trailingToken.length).trim()
        return ExtractedClass(trailingToken, subjectPart, fromRegexOnly = true)
    }

    return null
}

private fun subjectHasJoinedLessonChars(subject: String): Boolean =
    subject.any { it == ',' || it == '(' || it == ')' || it == '[' || it == ']' || it == '/' }

fun parseCell(cell: String, period: Int, teacher: String): ParseResult {
    val trimmedCell = cell.trim()
    if (trimmedCell.isEmpty() || trimmedCell == "-") {
        return ParseResult(emptyList(), emptyList())
    }

    val results = mutableListOf<RoutineEntry>()
    val problems = mutableListOf<ParseProblem>()
    val parts = trimmedCell.split(CELL_SPLIT_REGEX).dropLastWhile { it.isBlank() }
    var lastSubject = ""

    for (rawPart in parts) {
        val originalPiece = rawPart.trim()
        if (originalPiece.isEmpty() || originalPiece == "-") {
            problems.add(ParseProblem(teacher, period, originalPiece, "Empty or placeholder segment"))
        } else {
            var str = originalPiece
            var daysRange = DEFAULT_DAYS_RANGE
            var bracketProblem: String? = null

            if (str.endsWith(")")) {
                val startIdx = str.lastIndexOf("(")
                if (startIdx != -1) {
                    daysRange = str.substring(startIdx + 1, str.length - 1)
                    str = str.substring(0, startIdx).trim()
                } else {
                    bracketProblem = "Unmatched closing bracket in '$originalPiece'"
                }
            }

            if (bracketProblem != null) {
                problems.add(ParseProblem(teacher, period, originalPiece, bracketProblem))
            } else {
                val extracted = extractClassName(str)
                if (extracted == null) {
                    problems.add(ParseProblem(teacher, period, originalPiece, "Unrecognized class in '$originalPiece'"))
                } else {
                    val (className, remainingSubject, fromRegexOnly) = extracted
                    if (subjectHasJoinedLessonChars(remainingSubject)) {
                        problems.add(
                            ParseProblem(
                                teacher,
                                period,
                                originalPiece,
                                "Subject looks like two lessons joined"
                            )
                        )
                    } else {
                        val subject = if (remainingSubject.isNotEmpty()) {
                            lastSubject = remainingSubject
                            remainingSubject
                        } else {
                            lastSubject
                        }

                        if (subject.isEmpty()) {
                            problems.add(ParseProblem(teacher, period, originalPiece, "Missing subject"))
                        } else {
                            if (fromRegexOnly) {
                                problems.add(
                                    ParseProblem(
                                        teacher,
                                        period,
                                        originalPiece,
                                        "New class $className recognised"
                                    )
                                )
                            }
                            val dayResult = parseDayRangesWithProblems(daysRange)
                            for (reason in dayResult.problems) {
                                problems.add(ParseProblem(teacher, period, originalPiece, reason))
                            }
                            for (day in dayResult.days) {
                                results.add(RoutineEntry(day, className, period, subject, teacher))
                            }
                        }
                    }
                }
            }
        }
    }

    return ParseResult(results, problems)
}
