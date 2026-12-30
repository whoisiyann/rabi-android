import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
}

val supabaseConfig = Properties().apply {
    val file = rootProject.layout.projectDirectory.file("supabase.local.properties")
    providers.fileContents(file).asText.orNull?.reader()?.use { load(it) }
}
val supabaseUrl = supabaseConfig.getProperty("SUPABASE_URL", "").trim().trimEnd('/')
val supabaseKey = supabaseConfig.getProperty("SUPABASE_PUBLISHABLE_KEY", "").trim()
require(
    (supabaseUrl.isEmpty() && supabaseKey.isEmpty()) ||
        (supabaseUrl.matches(Regex("https://[a-z0-9]+[.]supabase[.]co")) &&
            supabaseKey.matches(Regex("sb_publishable_[A-Za-z0-9_-]+")))
) { "Set a hosted Supabase URL and publishable key together in supabase.local.properties" }

// Android's JDK image transform needs jlink even when an IDE starts Gradle with a reduced runtime.
val routingUrl = providers.gradleProperty("OSRM_BASE_URL")
    .getOrElse("https://router.project-osrm.org").trimEnd('/')
require(routingUrl.matches(Regex("https://[A-Za-z0-9.-]+(:[0-9]+)?(/[A-Za-z0-9._~-]+)*"))) {
    "Use a public HTTPS address for OSRM_BASE_URL"
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

android {
    namespace = "com.rabicheck.app"
    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.rabicheck.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        buildConfigField("String", "OSRM_BASE_URL", "\"$routingUrl\"")
        versionName = "1.0"
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"$supabaseKey\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.maplibre)
    implementation(libs.okhttp)
    implementation(libs.supabase.postgrest)
    implementation(libs.ktor.client.android)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.coroutines.android)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.navigation.fragment)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
