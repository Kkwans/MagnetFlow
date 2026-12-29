plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.magnetflow.core.torrent"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:model"))
    api(project(":core:database"))
    implementation(libs.jlibtorrent.android)
    implementation(libs.ktor.server.cio)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}
