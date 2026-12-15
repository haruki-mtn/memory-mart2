package jp.ac.memorymart2.data

import android.app.Application
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import coil3.SingletonImageLoader
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.*
import io.github.jan.supabase.postgrest.*
import io.github.jan.supabase.postgrest.query.*
import io.github.jan.supabase.storage.storage
import jp.ac.memorymart2.R
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import java.io.IOException
import kotlinx.serialization.json.*

private val Application.local by preferencesDataStore("visitor")
private val consent = booleanPreferencesKey("consent")
private val visitor = stringPreferencesKey("visitor")
private val hidden = stringSetPreferencesKey("hidden")
private val recent = stringPreferencesKey("recent")
private val draft = stringPreferencesKey("draft")

suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

interface PickupRepository {
    suspend fun pick(id: String): Int
    suspend fun putBack(id: String)
}

class MartRepository(private val app: Application, internal val db: SupabaseClient) : PickupRepository {
    private val cartChanges = MutableStateFlow(0L)
    val cartVersion = cartChanges.asStateFlow()
    private val auth get() = db.auth
    internal val bucket get() = db.storage.from("memories")
    val uid get() = auth.currentUserOrNull()?.id ?: error("NOT_AUTHENTICATED")
    private var settings: Limits? = null
    val limits get() = settings ?: Limits()
    suspend fun agreed() = app.local.data.first()[consent] == true
    suspend fun ownCount() = db.from("memories").select(Columns.raw("id")) {
        filter { eq("author_id",uid) }
    }.decodeList<JsonObject>().size
    suspend fun readDraft() = app.local.data.first()[draft]?.let { Json.decodeFromString<Draft>(it) } ?: Draft()
    suspend fun saveDraft(value: Draft?) {
        app.local.edit { if (value == null) it.remove(draft) else it[draft] = Json.encodeToString(value) }
    }
    suspend fun excluded() = app.local.data.first()[hidden].orEmpty()
    suspend fun picked(id: String) = db.from("pickups").select(Columns.raw("memory_id")) {
        filter { eq("user_id",uid); eq("memory_id",id) }
    }.decodeList<JsonObject>().isNotEmpty()

    override suspend fun pick(id: String): Int {
        val count = db.postgrest.rpc("pick_up_memory",buildJsonObject {
            put("p_memory_id",id.lowercase())
        }).decodeAs<Int>()
        cartChanges.update { it + 1 }
        return count
    }

    override suspend fun putBack(id: String) {
        db.from("pickups").delete { filter { eq("user_id",uid); eq("memory_id",id) } }
        cartChanges.update { it + 1 }
    }

    suspend fun report(id: String, reason: String, more: String): Int {
        val result = attempt {
            db.postgrest.rpc("report_memory",buildJsonObject {
                put("p_memory_id",id)
                put("p_reason",reason)
                put("p_detail",more.trim())
            })
        }
        val error = result.exceptionOrNull()
        if (error != null && failure(error) != R.string.reported) throw error
        app.local.edit { it[hidden] = it[hidden].orEmpty() + id }
        return if (error == null) R.string.received else R.string.reported
    }
    private fun Preferences.searchTerms() = this[recent]?.lines().orEmpty()
        .filter { it.isNotBlank() }.distinct().take(10)

    val history = app.local.data.map { it.searchTerms() }.catch {
        if (it is IOException) emit(emptyList()) else throw it
    }

    // Read and write in one transaction so undo can preserve newer searches.
    suspend fun updateHistory(edit: (List<String>) -> List<String>): List<String> {
        var previous = emptyList<String>()
        app.local.edit { preferences ->
            previous = preferences.searchTerms()
            val next = edit(previous).filter { it.isNotBlank() }.distinct().take(10)
            if (next.isEmpty()) preferences.remove(recent)
            else preferences[recent] = next.joinToString("\n")
        }
        return previous
    }

    suspend fun enter(accept: Boolean): Pair<String,String?>? {
        if (!accept && !agreed()) return null
        auth.awaitInitialization()
        if (auth.currentUserOrNull() != null) {
            attempt { auth.retrieveUserForCurrentSession() }.onFailure {
                if (failure(it) != R.string.expired) throw it
                auth.clearSession()
            }
        }
        if (auth.currentUserOrNull() == null) auth.signInAnonymously()
        val id = uid
        val previous = app.local.data.first()[visitor]
        if (previous != null && previous != id) {
            clearLocal()
            if (!accept) return null
        }
        app.local.edit { it[consent] = true; it[visitor] = id }
        if (settings == null) settings = attempt {
            Limits.from(db.from("app_settings").select(Columns.raw("key,value")).decodeList<Setting>())
        }.getOrDefault(Limits())
        val profile = db.from("profiles").select(Columns.raw("nickname")) {
            filter { eq("id",id) }
        }.decodeSingleOrNull<Profile>()
        return id to profile?.nickname
    }

    suspend fun name(value: String, first: Boolean) {
        require(validNickname(value))
        if (first) db.from("profiles").insert(Registration(uid,value.trim()))
        else db.from("profiles").update(Profile(value.trim())) { filter { eq("id",uid) } }
    }

    private suspend fun clearLocal() = withContext(Dispatchers.IO) {
        val loader = SingletonImageLoader.get(app)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
        app.cacheDir.resolve("voice").listFiles()?.forEach { check(it.delete() || !it.exists()) }
        app.local.edit { it.clear() }
    }

    suspend fun cartCount(): Int {
        val skip = excluded()
        return db.from("pickups").select(Columns.raw("memory_id,memories!inner(is_hidden)")) {
            filter { eq("user_id",uid); eq("memories.is_hidden",false) }
        }.decodeList<JsonObject>().count { it["memory_id"]?.jsonPrimitive?.content !in skip }
    }

    private fun files(row: Memory): List<String> {
        val prefix = "$uid/${row.id}/"
        return (listOfNotNull(row.cover_path,row.cover_thumb_path,row.audio_path) + row.memory_images.map { it.path })
            .onEach { require(it.startsWith(prefix)) }
    }

    suspend fun remove(row: Memory) {
        require(row.author_id == uid)
        val paths = files(row)
        if (paths.isNotEmpty()) bucket.delete(paths)
        deleteRow(row.id)
    }

    suspend fun deleteAccount() {
        val paths = db.from("memories")
            .select(Columns.raw(FULL)) {
                filter { eq("author_id",uid) }
            }.decodeList<Memory>().flatMap(::files)
        if (paths.isNotEmpty()) bucket.delete(paths)
        db.postgrest.rpc("delete_my_account")
    }

    suspend fun leave() {
        auth.awaitInitialization()
        // A deleted user can no longer revoke a session remotely.
        withTimeoutOrNull(5000) { attempt { auth.signOut(SignOutScope.LOCAL) } }
        auth.clearSession()
        clearLocal()
    }
}
