package jp.ac.memorymart2.data

import android.util.Log
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import jp.ac.memorymart2.BuildConfig
import jp.ac.memorymart2.R

data class MartMessage(val id: Int, val debug: String? = null)

// RestException.message includes request metadata. Keep only database diagnostics.
internal fun safeDatabaseMessage(value: String): String {
    val masked = value.replace(Regex("""("[^"]*"|'[^']*')"""), "…")
    return when {
        masked.matches(Regex("""[A-Z][A-Z_]{2,48}""")) -> masked
        masked.matches(Regex("""[A-Za-z ,().…_-]{1,220}""")) &&
            listOf("permission denied for ", "duplicate key value violates ",
                "new row violates ", "null value in column ", "insert or update on table ",
                "update or delete on table ", "column ", "relation ", "function ",
                "Could not find ", "JSON object requested", "canceling statement due to ",
                "infinite recursion detected ").any(masked::startsWith) -> masked
        else -> "[redacted]"
    }
}

fun failureMessage(error: Throwable): MartMessage {
    val id = failure(error)
    if (!BuildConfig.DEBUG || id != R.string.server) return MartMessage(id)
    val rest = generateSequence(error) { it.cause }.take(6).filterIsInstance<RestException>().firstOrNull()
    val pg = rest as? PostgrestRestException
    val code = pg?.code?.takeIf { it.matches(Regex("""[A-Z0-9]{5}|PGRST[A-Z0-9]{3}""")) }
    val detail = "${(rest ?: error).javaClass.simpleName} HTTP=${rest?.statusCode ?: "-"} " +
        "code=${code ?: "-"} message=${pg?.error?.let(::safeDatabaseMessage) ?: "-"}"
    Log.e("MemoryMart", detail)
    return MartMessage(id, detail)
}
