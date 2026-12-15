package jp.ac.memorymart2.data

import io.github.jan.supabase.postgrest.*
import io.github.jan.supabase.postgrest.query.*
import io.github.jan.supabase.annotations.SupabaseExperimental
import jp.ac.memorymart2.R

enum class Section { Feed, Cart, Own }
data class Query(val section: Section, val category: String = "", val term: String = "",
                 val popular: Boolean = false)
data class Page(val rows: List<Memory>, val next: Int?)

val categories = linkedMapOf(
    "" to R.string.all, "日常" to R.string.daily, "家族" to R.string.family,
    "旅" to R.string.travel, "味" to R.string.food, "音" to R.string.sound,
    "仕事" to R.string.work, "学び" to R.string.study, "恋" to R.string.love,
    "その他" to R.string.other
)

// Both pickups and reports also join profiles to memories. Pin the author relationship.
private const val CARD = "id,author_id,title,category,profiles!author_id(nickname),created_at,pickup_count,is_hidden,cover_thumb_path,audio_path"
internal const val FULL = "$CARD,body,memory_year,place,tags,cover_path,audio_duration_ms,memory_images(position,path)"
private const val SIZE = 20

@OptIn(SupabaseExperimental::class)
suspend fun MartRepository.page(query: Query, offset: Int): Page {
    val skip = excluded()
    val rows = mutableListOf<Memory>()
    var start = offset
    do {
        val chunk = when {
            query.section == Section.Cart -> db.from("pickups")
                .select(Columns.raw("memories!inner($CARD)")) {
                    filter { eq("user_id",uid); eq("memories.is_hidden",false) }
                    order("created_at",Order.DESCENDING)
                    order("memory_id",Order.DESCENDING)
                    range(start.toLong(),start+SIZE-1L)
                }.decodeList<Pickup>().map { it.memories }
            else -> db.from("memories").select(Columns.raw(CARD)) {
                filter {
                    if (query.section == Section.Own) eq("author_id",uid) else eq("is_hidden",false)
                    if (query.category.isNotEmpty()) eq("category",query.category)
                }
                if (query.term.isNotBlank()) params["or"] = listOf(searchFilter(query.term))
                if (query.popular) order("pickup_count",Order.DESCENDING)
                order("created_at",Order.DESCENDING)
                order("id",Order.DESCENDING)
                range(start.toLong(),start+SIZE-1L)
            }.decodeList<Memory>()
        }
        rows.addAll(chunk.filterNot { it.id in skip })
        start += chunk.size
        if (chunk.size < SIZE) return Page(rows,null)
    } while (rows.isEmpty())
    return Page(rows,start)
}

suspend fun MartRepository.detail(id: String): Memory {
    if (id in excluded()) error("MEMORY_NOT_FOUND")
    return db.from("memories").select(Columns.raw(FULL)) { filter { eq("id",id) } }
        .decodeSingleOrNull<Memory>() ?: error("MEMORY_NOT_FOUND")
}

fun MartRepository.url(path: String) = bucket.publicUrl(path)
