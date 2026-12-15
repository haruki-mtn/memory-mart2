package jp.ac.memorymart2

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import jp.ac.memorymart2.data.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/** Opt-in. Use only against a dedicated exhibition rehearsal project. */
@RunWith(AndroidJUnit4::class)
class SupabaseFlowTest {
    @Test fun fourVisitors() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("martIntegration") == "true")
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
        val clients = List(4) { AppContainer(app,ephemeral = true) }
        val created = mutableListOf<MartRepository>()
        val file = File.createTempFile("mart-test",".png",app.cacheDir)
        runBlocking {
            try {
                clients.forEachIndexed { i,client ->
                    val repo = client.repo
                    val auth = repo.db.auth
                    auth.awaitInitialization()
                    check(auth.currentUserOrNull() == null)
                    auth.signInAnonymously()
                    created.add(repo)
                    repo.name("展示テスト$i",true)
                }
                assertEquals(4,created.map { it.uid }.distinct().size)
                val author = created.first()
                val reader = created[1]
                val bitmap = Bitmap.createBitmap(1440,1080,Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.BLUE)
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                bitmap.recycle()
                val uri = Uri.fromFile(file)
                val token = UUID.randomUUID().toString().take(10)
                val draft = Draft(title = "展示テスト",category = "旅",year = "2001",location = "海辺",tags = "春 夏 秋 冬 $token%,()")
                val id = author.publish(app.contentResolver,draft,uri,List(4) { uri },null) {}
                val row = reader.detail(id)
                assertEquals("展示テスト0",row.profiles.nickname)
                assertEquals(listOf(0,1,2,3),row.memory_images.map { it.position }.sorted())
                assertTrue(row.cover_thumb_path?.endsWith("/thumb.webp") == true)
                assertEquals("海辺",row.place)
                assertEquals("旅",row.category)
                val find = Query(Section.Feed,category = "旅",term = "$token%,()")
                assertEquals(id,reader.page(find,0).rows.single().id)
                author.edit(id,draft.copy(location = "山",body = token))
                assertEquals("山",reader.detail(id).place)
                assertTrue(reader.page(find.copy(category = "日常"),0).rows.isEmpty())
                assertEquals(1,reader.pick(id))
                assertEquals(1,reader.pick(id))
                assertEquals(id,reader.page(Query(Section.Cart),0).rows.single().id)
                reader.putBack(id)
                assertEquals(0,author.detail(id).pickup_count)
                assertEquals(1,reader.pick(id))
                created.drop(1).forEach { user ->
                    user.db.postgrest.rpc("report_memory",buildJsonObject {
                        put("p_memory_id",id)
                        put("p_reason","privacy")
                        put("p_detail","展示前の接続確認")
                    })
                }
                assertTrue(author.detail(id).is_hidden)
                assertTrue(reader.page(Query(Section.Cart),0).rows.isEmpty())
            } finally {
                file.delete()
                val cleaned = created.map { attempt { it.deleteAccount() }.isSuccess }
                clients.forEach { it.close() }
                assertTrue("Test account cleanup failed",cleaned.all { it })
            }
        }
    }
}
