plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// One version for desktop and TV: VERSION = "x.y.z" in DexMate.py
val dexmateVersion: String = Regex("""^VERSION = "(\d+\.\d+\.\d+)"""", RegexOption.MULTILINE)
    .find(rootDir.resolve("../DexMate.py").readText())
    ?.groupValues?.get(1)
    ?: error("VERSION not found in DexMate.py")
val dexmateVersionCode: Int = dexmateVersion.split(".").map(String::toInt)
    .let { (major, minor, patch) -> major * 10000 + minor * 100 + patch }

android {
    namespace = "io.github.mihaianon00.dexmate"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.mihaianon00.dexmate"
        minSdk = 26
        targetSdk = 35
        versionCode = dexmateVersionCode
        versionName = dexmateVersion
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
