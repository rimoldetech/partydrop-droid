import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}

val appMinSdk = providers.gradleProperty("partydrop.minSdk").get().toInt()
val appVersionName = fullVersionOf(providers.gradleProperty("partydrop.versionName").get())
val cloudflaredVersion = rootProject.file("cloudflared.version").readText().trim()

// The release key reaches the build only through these variables, which the
// Release workflow sets from the release environment's secrets. Without them,
// release builds come out unsigned: never signed with the test key.
val releaseKeystore = providers.environmentVariable("PARTYDROP_KEYSTORE").orNull
val releaseKeystorePassword = providers.environmentVariable("PARTYDROP_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("PARTYDROP_KEY_ALIAS").orNull

// Versions have four parts: X.Y.Z is the app, and the fourth counts releases
// that only bring a newer cloudflared (0 for every release a person makes).
// gradle.properties holds X.Y.Z; a release passes the tag's full version.
// So X.Y.Z and X.Y.Z-rcN become X.Y.Z.0 and X.Y.Z.0-rcN.
fun fullVersionOf(name: String): String =
    Regex("""^(\d+\.\d+\.\d+)(-rc\d+)?$""").matchEntire(name)
        ?.let { "${it.groupValues[1]}.0${it.groupValues[2]}" } ?: name

// 1.2.3.4 -> 102030499, 1.2.3.0-rc5 -> 102030005: an rc always counts as older
// than its final release, and every release as newer than the one before.
// tools/check_release_apk.sh works this out the same way and checks it.
fun versionCodeOf(name: String): Int {
    val m = Regex("""^(\d+)\.(\d+)\.(\d+)\.(\d+)(?:-rc(\d+))?$""").matchEntire(name)
        ?: error("The version must be X.Y.Z.C or X.Y.Z.C-rcN, not $name")
    val (major, minor, patch, cf, rc) = m.destructured.toList().map { it.toIntOrNull() ?: -1 }
    require(major in 0..20 && minor in 0..99 && patch in 0..99 && cf in 0..99) { "$name is out of range for a versionCode" }
    require(rc == -1 || rc in 1..98) { "$name: rc must be 1 to 98" }
    return major * 100_000_000 + minor * 1_000_000 + patch * 10_000 + cf * 100 + (if (rc == -1) 99 else rc)
}

android {
    namespace = "tech.rimolde.partydrop"
    // Current Compose needs the 37.1 platform to compile against. This only
    // decides which APIs the code can see; targetSdk sets phone behavior.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "tech.rimolde.partydrop"
        minSdk = appMinSdk
        targetSdk = 36
        versionName = appVersionName
        versionCode = versionCodeOf(appVersionName)
        buildConfigField("String", "CLOUDFLARED_VERSION", "\"$cloudflaredVersion\"")
    }

    signingConfigs {
        // A throwaway key, committed on purpose: test builds from branches are
        // signed with it, so the release key never has to be readable by them.
        create("test") {
            storeFile = file("test-signing.jks")
            storePassword = "partydrop-test"
            keyAlias = "test"
            keyPassword = "partydrop-test"
        }
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                // A PKCS12 keystore has one password for the store and the key.
                keyPassword = releaseKeystorePassword
            }
        }
    }

    buildTypes {
        // Test builds install as their own app, beside the real one.
        debug {
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
            signingConfig = signingConfigs.getByName("test")
            resValue("string", "app_name", "partydrop test")
        }
        release {
            isMinifyEnabled = false
            resValue("string", "app_name", "partydrop")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    // One APK per CPU, so nobody downloads both. Chaquopy needs
    // ndk.abiFilters to know which Pythons to pack, and AGP won't take that
    // next to ABI splits, so each CPU is a flavor instead.
    flavorDimensions += "abi"
    productFlavors {
        create("arm64") {
            dimension = "abi"
            ndk { abiFilters += "arm64-v8a" }
        }
        create("x86_64") {
            dimension = "abi"
            ndk { abiFilters += "x86_64" }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    packaging {
        jniLibs {
            // cloudflared is a program shipped as libcloudflared.so: it must be
            // unpacked on install to be runnable, and left unstripped.
            useLegacyPackaging = true
            keepDebugSymbols += "**/libcloudflared.so"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

chaquopy {
    defaultConfig {
        version = "3.13"
        pip {
            // copyparty itself is downloaded at runtime; these are the optional
            // libraries it uses for thumbnails and audio tags.
            install("pillow")
            install("mutagen")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-core:1.7.8")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("com.google.zxing:core:3.5.4")
    testImplementation("junit:junit:4.13.2")
}
