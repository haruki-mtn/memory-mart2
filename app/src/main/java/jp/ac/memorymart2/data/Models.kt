package jp.ac.memorymart2.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

@Serializable internal data class Setting(val key: String, val value: JsonElement)

data class Limits(val max_posts_per_user: Int = 5, val audio_max_seconds: Int = 60,
                  val max_extra_images: Int = 4) {
    companion object {
        internal fun from(rows: List<Setting>): Limits {
            val values = rows.associate { it.key to (it.value as? JsonPrimitive)?.intOrNull }
            val defaults = Limits()
            return Limits(
                values["max_posts_per_user"]?.takeIf { it >= 0 } ?: defaults.max_posts_per_user,
                // Leave the schema's 1-second tolerance for recorder timing.
                values["audio_max_seconds"]?.takeIf { it > 0 }?.coerceAtMost(60) ?: defaults.audio_max_seconds,
                values["max_extra_images"]?.takeIf { it >= 0 }?.coerceAtMost(4) ?: defaults.max_extra_images
            )
        }
    }
}
@Serializable data class Profile(val nickname: String)
@Serializable internal data class Registration(val id: String, val nickname: String)

@Serializable data class Photo(val path: String, val position: Int)
@Serializable data class Memory(
    val id: String, val author_id: String, val title: String, val category: String,
    val profiles: Profile, val created_at: String, val pickup_count: Int,
    val is_hidden: Boolean, val cover_thumb_path: String? = null, val audio_path: String? = null,
    val body: String = "", val memory_year: Int? = null, val place: String? = null,
    val tags: List<String> = emptyList(), val cover_path: String? = null,
    val audio_duration_ms: Int? = null, val memory_images: List<Photo> = emptyList()
)
@Serializable internal data class Pickup(val memories: Memory)
@Serializable data class Draft(
    val title: String = "", val body: String = "", val category: String = "",
    val year: String = "", val location: String = "", val tags: String = ""
) {
    fun tagList() = tags.split(',', '、','，',' ','#','　').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    fun valid() = validTitle(title) && body.characters() <= 1000 && category.isNotBlank() && category.characters() <= 12 &&
        tags.characters() <= 200 &&
        (year.isBlank() || year.toIntOrNull()?.let { it in 1900..2100 } == true) &&
        location.characters() <= 40 && tagList().size <= 5
    fun edit() = Changes(title.trim(),body.trim(),category,year.toIntOrNull(),location.trim().ifEmpty { null },tagList())
}
fun Memory.toDraft() = Draft(title,body,category,memory_year?.toString().orEmpty(),place.orEmpty(),tags.joinToString(" "))

@Serializable data class Changes(val title: String, val body: String, val category: String,
    val memory_year: Int?, val place: String?, val tags: List<String>)
@Serializable internal data class NewMemory(
    val id: String, val author_id: String, val title: String, val body: String, val category: String,
    val memory_year: Int?, val place: String?, val tags: List<String>,
    val cover_path: String?, val cover_thumb_path: String?, val audio_path: String?, val audio_duration_ms: Int?
)
@Serializable internal data class NewPhoto(val memory_id: String, val path: String, val position: Int) {
    companion object {
        fun at(author: String, memory: String, index: Int): NewPhoto {
            require(index in 0..3)
            return NewPhoto(memory,"$author/$memory/img_${index+1}.webp",index)
        }
    }
}
