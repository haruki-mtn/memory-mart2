package jp.ac.memorymart2

import jp.ac.memorymart2.data.*
import java.time.Instant
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    @Test fun writableColumnsMatchGrants() {
        val change = Draft(title = "旅", category = "旅").edit()
        val editable = setOf("title","body","category","memory_year","place","tags")
        assertEquals(editable, Json.encodeToJsonElement(change).jsonObject.keys)
        val new = NewMemory("id","author","旅","","旅",null,null,emptyList(),null,null,null,null)
        assertEquals(editable + setOf("id","author_id","cover_path","cover_thumb_path","audio_path","audio_duration_ms"),
            Json.encodeToJsonElement(new).jsonObject.keys)
        assertEquals(setOf("memory_id","position","path"),
            Json.encodeToJsonElement(NewPhoto("id","path",1)).jsonObject.keys)
    }

    @Test fun embeddedPickupAndProfile() {
        val json = """{"memories":{"id":"m","author_id":"a","profiles":{"nickname":"空"},
            "title":"旅","category":"旅","pickup_count":1,"is_hidden":false,
            "created_at":"2026-01-01T00:00:00+00:00","cover_thumb_path":"a/m/thumb.webp","audio_path":null}}"""
        val memory = Json.decodeFromString<Pickup>(json).memories
        assertEquals("空",memory.profiles.nickname)
        assertEquals("a/m/thumb.webp",memory.cover_thumb_path)
        assertTrue(memory.memory_images.isEmpty())
    }
    @Test fun keyValueSettings() {
        val rows = Json.decodeFromString<List<Setting>>("""[
          {"key":"max_posts_per_user","value":8},
          {"key":"audio_max_seconds","value":30},
          {"key":"max_extra_images","value":0},
          {"key":"report_threshold","value":9}]""")
        assertEquals(Limits(8,30,0),Limits.from(rows))
        assertEquals(Limits(),Limits.from(emptyList()))
        val invalid = listOf(Setting("max_posts_per_user",JsonNull),
            Setting("audio_max_seconds",JsonPrimitive(120)),Setting("max_extra_images",JsonPrimitive(10)))
        assertEquals(Limits(),Limits.from(invalid))
    }

    @Test fun additionalPhotosAreZeroBased() {
        val photos = (0..3).map { NewPhoto.at("a","m",it) }
        assertEquals(listOf(0,1,2,3),photos.map { it.position })
        assertEquals("a/m/img_1.webp",photos.first().path)
        assertEquals("a/m/img_4.webp",photos.last().path)
        assertThrows(IllegalArgumentException::class.java) { NewPhoto.at("a","m",4) }
    }

    @Test fun placeAndYearRoundTrip() {
        val form = Draft(title = "夏", category = "旅", location = "海辺")
        assertTrue(form.copy(year = "1900").valid())
        assertTrue(form.copy(year = "2100").valid())
        assertFalse(form.copy(year = "1899").valid())
        assertFalse(form.copy(year = "2101").valid())
        assertEquals("海辺",form.edit().place)
        assertNull(form.copy(location = "").edit().place)
    }

    @Test fun searchAcrossArrayAndText() {
        val fields = listOf("title","body") + (0..4).map { "tags->>$it" }
        assertEquals(fields.joinToString(",","(",")") { "$it.ilike.\"%海%\"" },searchFilter(" 海 "))
        assertTrue(searchFilter("100%").contains("""ilike."%100\\%%"""))
        assertTrue(searchFilter("*").contains("imatch."))
        assertTrue(searchFilter("a\"b").contains("a\\\"b"))
    }

    @Test fun nicknameBoundaries() {
        assertFalse(validNickname(" 　"))
        assertTrue(validNickname("🐈".repeat(20)))
        assertFalse(validNickname("人".repeat(21)))
    }
    @Test fun titleBoundaries() {
        assertFalse(validTitle("\n"))
        assertTrue(validTitle("あ".repeat(40)))
        assertFalse(validTitle("あ".repeat(41)))
    }
    @Test fun literalPatterns() {
        assertEquals("""a\%\,\(\)\_\\b""",escapeSearch(""" a%,()_\b """))
        assertEquals("旅",escapeSearch(" 旅 "))
    }
    @Test fun relativeTime() {
        val date = "2026-01-01T09:00:00+09:00"
        val start = Instant.parse(date)
        assertEquals(R.string.now to 0L,relative(date,start.minusSeconds(1)))
        assertEquals(R.string.minutes to 1L,relative(date,start.plusSeconds(60)))
        assertEquals(R.string.hours to 1L,relative(date,start.plusSeconds(3600)))
        assertEquals(R.string.days to 2L,relative(date,start.plusSeconds(172800)))
    }
    @Test fun scaleMaintainsAspect() {
        assertEquals(1080 to 810,scaledSize(4000,3000,1080))
        assertEquals(270 to 360,scaledSize(3000,4000,360))
        assertEquals(30 to 40,scaledSize(30,40,360))
        assertEquals(1 to 360,scaledSize(1,10000,360))
    }
    @Test fun databaseErrors() {
        mapOf("POST_LIMIT_REACHED" to R.string.limit,"ALREADY_REPORTED" to R.string.reported,
            "CANNOT_PICK_OWN" to R.string.own_pick, "CANNOT_REPORT_OWN" to R.string.own_report,"MEMORY_NOT_FOUND" to R.string.missing,
            "NOT_AUTHENTICATED" to R.string.expired).forEach { (code,expected) ->
            assertEquals(expected,failure(IllegalStateException("Postgres: $code")))
        }
    }
    @Test fun draftRules() {
        val draft = Draft(title="夏",category="旅",tags="海、空 #空")
        assertEquals(listOf("海","空"),draft.tagList())
        assertTrue(draft.valid())
        assertFalse(draft.copy(year="0000").valid())
        assertFalse(draft.copy(tags="1 2 3 4 5 6").valid())
    }
}
