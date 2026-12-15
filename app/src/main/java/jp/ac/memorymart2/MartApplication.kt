package jp.ac.memorymart2

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.request.crossfade
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import jp.ac.memorymart2.data.MartRepository
import kotlin.time.Duration.Companion.seconds
import okio.Path.Companion.toOkioPath

class MartApplication : Application(), SingletonImageLoader.Factory {
    val container by lazy { AppContainer(this) }

    override fun newImageLoader(context: Context) = ImageLoader.Builder(context)
        .crossfade(180)
        .diskCache {
            DiskCache.Builder().directory(context.cacheDir.resolve("covers").toOkioPath())
                .maxSizeBytes(100L * 1024 * 1024).build()
        }.build()
}

class AppContainer(app: Application, ephemeral: Boolean = false) {
    private val client = createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY) {
        defaultLogLevel = LogLevel.NONE
        requestTimeout = 30.seconds
        install(Auth) {
            if (ephemeral) {
                autoLoadFromStorage = false
                autoSaveToStorage = false
            }
        }
        install(Postgrest)
        install(Storage)
    }
    val repo = MartRepository(app, client)
    suspend fun close() = client.close()
}
