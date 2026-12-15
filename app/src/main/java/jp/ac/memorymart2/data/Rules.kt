package jp.ac.memorymart2.data

import jp.ac.memorymart2.R
import java.io.IOException
import java.time.*
import kotlin.math.roundToInt

fun String.characters() = codePointCount(0, length)
fun validNickname(name: String) = name.trim().characters() in 1..20
fun validTitle(title: String) = title.trim().characters() in 1..40

fun failure(error: Throwable): Int {
    val message = generateSequence(error) { it.cause }.take(6)
        .joinToString { it.javaClass.simpleName + " " + it.message }
    return when {
        "POST_LIMIT_REACHED" in message -> R.string.limit
        "ALREADY_REPORTED" in message -> R.string.reported
        "CANNOT_REPORT_OWN" in message -> R.string.own_report
        "CANNOT_PICK_OWN" in message -> R.string.own_pick
        "FILE_TOO_LARGE" in message -> R.string.too_large
        "MEMORY_NOT_FOUND" in message -> R.string.missing
        "anonymous_provider_disabled" in message || "Anonymous sign-ins are disabled" in message -> R.string.auth_disabled
        "over_request_rate_limit" in message || "Too Many Requests" in message -> R.string.auth_limit
        "PGRST20" in message || "schema cache" in message || "42501" in message -> R.string.db_config
        "Bucket not found" in message -> R.string.bucket_config
        listOf("NOT_AUTHENTICATED","user_not_found","session_not_found","JWT expired",
            "bad_jwt","refresh_token_not_found","User from sub claim in JWT does not exist")
            .any { it in message } -> R.string.expired
        "timeout" in message.lowercase() || "timed out" in message.lowercase() -> R.string.network
        "MEDIA_ERROR" in message -> R.string.media_error
        generateSequence(error) { it.cause }.take(6).any { it is IOException } || "HttpRequestException" in message -> R.string.network
        else -> R.string.server
    }
}

fun escapeSearch(text: String) = buildString {
    for (c in text.trim()) {
        if (c in "\\%_,()") append('\\')
        append(c)
    }
}

// Always quote the PostgREST value, independently of PostgreSQL's LIKE escapes.
// The schema limits tags to five elements. ->> addresses the zero-based JSON representation.
internal fun searchFilter(term: String): String {
    val fields = listOf("title","body") + (0..4).map { "tags->>$it" }
    // PostgREST aliases * to % in LIKE. PostgreSQL's ***= prefix treats a regex as literal text.
    val literal = '*' in term
    val op = if (literal) "imatch" else "ilike"
    val pattern = if (literal) "***=" + term.trim() else "%" + escapeSearch(term) + "%"
    val quoted = pattern.replace("\\","\\\\").replace("\"","\\\"")
    return fields.joinToString(",", "(", ")") { "$it.$op.\"$quoted\"" }
}

fun relative(date: String, now: Instant = Instant.now()): Pair<Int, Long> {
    val seconds = Duration.between(OffsetDateTime.parse(date).toInstant(),now).seconds
    return when {
        seconds < 60 -> R.string.now to 0L
        seconds < 3600 -> R.string.minutes to seconds/60
        seconds < 86400 -> R.string.hours to seconds/3600
        else -> R.string.days to seconds/86400
    }
}

fun scaledSize(width: Int, height: Int, edge: Int): Pair<Int,Int> {
    require(width > 0 && height > 0 && edge > 0)
    val factor = minOf(1.0,edge.toDouble()/maxOf(width,height))
    return (width*factor).roundToInt().coerceAtLeast(1) to (height*factor).roundToInt().coerceAtLeast(1)
}
