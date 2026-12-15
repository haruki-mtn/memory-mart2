import java.util.Properties
import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val local = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun required(name: String) = local.getProperty(name)?.trim()?.takeIf(String::isNotEmpty)
    ?: error("local.properties に $name を設定してください")
val endpoint = required("supabase.url").trimEnd('/').removeSuffix("/rest/v1")
val publicKey = required("supabase.key")
require(endpoint.matches(Regex("https://[a-zA-Z0-9.-]+(:[0-9]+)?"))) { "supabase.url には HTTPS のプロジェクト URL を指定してください" }
val anon = runCatching {
    val claims = String(Base64.getUrlDecoder().decode(publicKey.split('.')[1]))
    Regex(""""role"\s*:\s*"anon"""").containsMatchIn(claims)
}.getOrDefault(false)
require(publicKey.matches(Regex("sb_publishable_[A-Za-z0-9_-]+")) ||
    (anon && publicKey.matches(Regex("eyJ[\\w.-]+")))) { "supabase.key には publishable または anon キーのみ使用できます" }
val idle = local.getProperty("kiosk.idle.minutes", "0").trim().toIntOrNull()
require(idle != null && idle >= 0) { "kiosk.idle.minutes は0以上の整数です" }

android {
    namespace = "jp.ac.memorymart2"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        buildConfigField("String", "SUPABASE_URL", "\"$endpoint\"")
        buildConfigField("String", "SUPABASE_KEY", "\"$publicKey\"")
        buildConfigField("int", "KIOSK_IDLE_MINUTES", idle.toString())
        applicationId = "jp.ac.memorymart2"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.db)
    implementation(libs.supabase.storage)
    implementation(libs.ktor)
    implementation(libs.coil.compose)
    implementation(libs.coil.network)
    implementation(libs.navigation)
    implementation(libs.media3)
    implementation(libs.exif)
    implementation(libs.datastore)
    implementation(libs.lifecycle.compose)
    implementation(libs.viewmodel)
    implementation("dev.chrisbanes.haze:haze:2.2.0")
    implementation("dev.chrisbanes.haze:haze-blur:2.2.0")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-core")
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
