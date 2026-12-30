import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.samisalah.zawiya"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.samisalah.zawiya"
        minSdk = 33
        targetSdk = 35
        versionCode = 11
        versionName = "0.6.0"
    }
    // Releases are signed with one fixed key, so a new version installs over the old one and nobody else's can. The key isn't in the
    // repository. Without it the APK comes out unsigned, and you can sign it with your own.
    val key = rootProject.file("signing/zawiya.jks"); val words = rootProject.file("signing/key.properties")
    signingConfigs {
        if (key.exists() && words.exists()) create("zawiya") {
            val w = Properties().apply { words.inputStream().use(::load) }
            storeFile = key; storePassword = w.getProperty("storePassword"); keyAlias = "zawiya"; keyPassword = w.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("zawiya")
        }
    }
    sourceSets["main"].kotlin.srcDir("src/main/kotlin")
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    // keeps the download small
    packaging { dex { useLegacyPackaging = true } }
    // a failed test says why in the log
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            // each test file in its own process, three at a time, where there's memory for it
            if (System.getenv("CI") != null) it.maxParallelForks = 3
        }
    }
    lint { abortOnError = false; checkReleaseBuilds = false; disable += setOf("OldTargetApi", "GradleDependency", "HardcodedText", "SetTextI18n") }
}

dependencies {
    // Tests only. The app itself has no outside libraries.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
}
