package app.melora.inhand

data class LyricWord(val positionMs: Long, val start: Int, val end: Int)

data class LyricLine(val positionMs: Long?, val text: String, val words: List<LyricWord> = emptyList())

private val lineTimestamp = Regex("\\[(\\d+):(\\d{2})(?:[.:](\\d{1,3}))?]")
private val wordTimestamp = Regex("<(\\d+):(\\d{2})(?:[.:](\\d{1,3}))?>")

internal fun parseTimedLyrics(source: String): List<LyricLine> = source.lineSequence().flatMap { raw ->
    var endOfTimestamps = 0
    val timestamps = lineTimestamp.findAll(raw).takeWhile { match ->
        raw.substring(endOfTimestamps, match.range.first).isBlank().also { leading ->
            if (leading) endOfTimestamps = match.range.last + 1
        }
    }.toList()
    val first = timestamps.firstOrNull() ?: return@flatMap emptySequence()
    val sourceText = raw.substring(endOfTimestamps).trim()
    val markers = wordTimestamp.findAll(sourceText).toList()
    val text = StringBuilder()
    val words = mutableListOf<LyricWord>()
    var sourceOffset = 0
    var wordStart: Long? = null
    for (marker in markers) {
        val start = text.length
        val segment = sourceText.substring(sourceOffset, marker.range.first)
        text.append(segment)
        wordStart?.let { if (segment.isNotBlank()) words.add(LyricWord(it, start, text.length)) }
        wordStart = marker.timeMs()
        sourceOffset = marker.range.last + 1
    }
    val tail = sourceText.substring(sourceOffset)
    val start = text.length
    text.append(tail)
    wordStart?.let { if (tail.isNotBlank()) words.add(LyricWord(it, start, text.length)) }
    val firstTime = first.timeMs()
    val timings = words.takeIf { times -> times.zipWithNext().all { (a, b) -> a.positionMs <= b.positionMs } }.orEmpty()
    if (text.isBlank()) return@flatMap emptySequence()
    timestamps.asSequence().map { timestamp ->
        val time = timestamp.timeMs()
        LyricLine(time, text.toString(), timings.map { it.copy(positionMs = maxOf(time, it.positionMs + time - firstTime)) })
    }
}.sortedBy { it.positionMs }.toList()

private fun MatchResult.timeMs(): Long {
    val minutes = groupValues[1].toLongOrNull()?.coerceAtMost(10_000) ?: 0L
    val seconds = groupValues[2].toLong()
    val fraction = groupValues[3].padEnd(3, '0').toLong()
    return (minutes * 60L + seconds) * 1_000L + fraction
}
