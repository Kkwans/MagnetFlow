import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

fun loadUnifiedSigning(): Map<String, String>? {
    val envPath = System.getenv("MAGNETFLOW_KEYSTORE_PATH")
    val envStorePw = System.getenv("MAGNETFLOW_STORE_PASSWORD")
    val envAlias = System.getenv("MAGNETFLOW_KEY_ALIAS")
    val envKeyPw = System.getenv("MAGNETFLOW_KEY_PASSWORD")
    if (!envPath.isNullOrBlank() && !envStorePw.isNullOrBlank() && !envAlias.isNullOrBlank() && !envKeyPw.isNullOrBlank()) {
        val kf = File(envPath)
        if (kf.isFile) {
            return mapOf(
                "storeFile" to kf.absolutePath,
                "storePassword" to envStorePw,
                "keyAlias" to envAlias,
                "keyPassword" to envKeyPw,
            )
        }
    }

    val candidates = listOfNotNull(
        System.getenv("MAGNETFLOW_SIGNING_FILE")?.takeIf { it.isNotBlank() }?.let(::File),
        rootProject.file("signing.properties"),
        File(System.getProperty("user.home"), ".magnetflow/signing.properties"),
    )
    for (file in candidates) {
        if (!file.isFile) continue
        val props = Properties()
        file.inputStream().use(props::load)
        val storeFile = props.getProperty("storeFile")?.trim()
        val storePw = props.getProperty("storePassword")?.trim()
        val keyAlias = props.getProperty("keyAlias")?.trim()
        val keyPw = props.getProperty("keyPassword")?.trim()
        if (!storeFile.isNullOrBlank() && !storePw.isNullOrBlank() && !keyAlias.isNullOrBlank() && !keyPw.isNullOrBlank()) {
            val resolved = File(storeFile)
            if (resolved.isFile) {
                return mapOf(
                    "storeFile" to resolved.absolutePath,
                    "storePassword" to storePw,
                    "keyAlias" to keyAlias,
                    "keyPassword" to keyPw,
                )
            }
        }
    }
    return null
}

val unifiedSigningProps = loadUnifiedSigning()

android {
    namespace = "com.magnetflow.app"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.magnetflow.app"
        minSdk = 34
        targetSdk = 36
        versionCode = 10008
        versionName = "1.0.0-rc.8"

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        if (unifiedSigningProps != null) {
            create("magnetflow") {
                storeFile = file(unifiedSigningProps.getValue("storeFile"))
                storePassword = unifiedSigningProps.getValue("storePassword")
                keyAlias = unifiedSigningProps.getValue("keyAlias")
                keyPassword = unifiedSigningProps.getValue("keyPassword")
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    val sharedSigning = signingConfigs.findByName("magnetflow") ?: signingConfigs.getByName("debug")

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            signingConfig = sharedSigning
        }
        release {
            signingConfig = sharedSigning
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.all { test ->
            listOf("https.proxyHost", "https.proxyPort", "http.proxyHost", "http.proxyPort", "audit.query").forEach { key ->
                System.getProperty(key)?.let { test.systemProperty(key, it) }
            }
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
            )
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:database"))
    implementation(project(":core:network"))
    implementation(project(":core:search"))
    implementation(project(":core:metadata"))
    implementation(project(":core:torrent"))
    implementation(project(":core:player"))
    implementation(project(":core:updater"))

    implementation(project(":feature:home"))
    implementation(project(":feature:search"))
    implementation(project(":feature:detail"))
    implementation(project(":feature:player"))
    implementation(project(":feature:viewer"))
    implementation(project(":feature:library"))
    implementation(project(":feature:sources"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
