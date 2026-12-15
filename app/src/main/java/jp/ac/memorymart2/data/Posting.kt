package jp.ac.memorymart2.data

import android.content.ContentResolver
import android.net.Uri
import io.github.jan.supabase.postgrest.*
import io.ktor.http.ContentType
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class Voice(val file: File,val ms: Int)

suspend fun MartRepository.edit(id: String, draft: Draft) {
    require(draft.valid())
    db.from("memories").update(draft.edit()) { filter { eq("id",id); eq("author_id",uid) } }
}

suspend fun MartRepository.publish(resolver: ContentResolver, draft: Draft, cover: Uri?,
                                   extras: List<Uri>, voice: Voice?, progress: (Float) -> Unit): String {
    require(draft.valid() && extras.size <= limits.max_extra_images)
    require(voice == null || voice.ms in 1000..limits.audio_max_seconds * 1000)
    val id = UUID.randomUUID().toString()
    val author = uid
    val root = "$author/$id/"
    val images = extras.indices.map { NewPhoto.at(author,id,it) }
    val data = draft.edit()
    val memory = NewMemory(id,author,data.title,data.body,data.category,data.memory_year,data.place,
        data.tags,cover?.let { root+"cover.webp" },cover?.let { root+"thumb.webp" },
        voice?.let { root+"audio.m4a" },voice?.ms)
    val paths = listOfNotNull(memory.cover_path,memory.cover_thumb_path,memory.audio_path) + images.map { it.path }
    val slots = Semaphore(3)
    val completed = AtomicInteger()
    suspend fun upload(path: String, bytes: ByteArray, type: String = "image/webp") {
        if (bytes.size > 2 * 1024 * 1024) error("FILE_TOO_LARGE")
        slots.withPermit {
            bucket.upload(path,bytes) { contentType = ContentType.parse(type); upsert = false }
            progress(completed.incrementAndGet() / (paths.size + 2f))
        }
    }
    var inserting = false
    try {
        coroutineScope {
            if (voice != null) launch {
                val bytes = withContext(Dispatchers.IO) { voice.file.readBytes() }
                upload(requireNotNull(memory.audio_path),bytes,"audio/mp4")
            }
            if (cover != null) {
                val encoded = encodeImage(resolver,cover,true)
                launch { upload(requireNotNull(memory.cover_path),encoded.full) }
                launch { upload(requireNotNull(memory.cover_thumb_path),requireNotNull(encoded.thumb)) }
            }
            extras.forEachIndexed { i,uri ->
                val encoded = encodeImage(resolver,uri,false)
                launch { upload(images[i].path,encoded.full) }
            }
        }
        inserting = true
        db.from("memories").insert(memory)
        progress((paths.size+1)/(paths.size+2f))
        if (images.isNotEmpty()) db.from("memory_images").insert(images)
        progress(1f)
        return id
    } catch (e: Exception) {
        withContext(NonCancellable) {
            if (inserting) attempt { deleteRow(id) }
            if (paths.isNotEmpty()) attempt { bucket.delete(paths) }
        }
        throw e
    }
}

internal suspend fun MartRepository.deleteRow(id: String) {
    db.from("memories").delete { filter { eq("id",id); eq("author_id",uid) } }
}
