import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

/**
 * Firebase config isn't in the repo. Each build type reads its own project:
 *   app/src/debug/google-services.json    the dev project
 *   app/src/release/google-services.json  the prod project
 * A build type without a config runs without Firebase Analytics and Crashlytics, so anyone can
 * build a debug app. Release builds refuse to build without one, so a release never ships
 * without crash reports.
 */
fun hasFirebaseConfig(buildType: String) =
    file("src/$buildType/google-services.json").exists() || file("google-services.json").exists()

val firebaseDebug = hasFirebaseConfig("debug")
val firebaseRelease = hasFirebaseConfig("release")
if (firebaseDebug || firebaseRelease) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
    apply(plugin = libs.plugins.firebase.crashlytics.get().pluginId)
}
tasks.configureEach {
    when {
        // The plugin fails a build type that has no config; skip it there instead.
        name == "processDebugGoogleServices" && !firebaseDebug -> enabled = false
        name == "processReleaseGoogleServices" && !firebaseRelease -> enabled = false
        name == "preReleaseBuild" && !firebaseRelease -> doFirst {
            throw GradleException(
                "app/src/release/google-services.json is missing. Release builds need the prod " +
                    "Firebase config: download it from the Firebase console (Project settings › " +
                    "Your apps) or provide it from a CI secret.",
            )
        }
    }
}

/**
 * Mixpanel project tokens. Never commit them: set them in local.properties, as Gradle
 * properties, or as CI environment variables. A blank token turns Mixpanel off.
 * Debug builds use a separate project so test events never reach production data.
 */
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

fun secret(name: String): String =
    providers.gradleProperty(name).orNull
        ?: providers.environmentVariable(name).orNull
        ?: localProperties.getProperty(name)
        ?: ""

/**
 * New-status notifications (spec 2.7) are an experiment for the internal test track.
 * On in debug builds; release builds turn it on with -PfeatureStatusWatcher=true.
 */
val statusWatcherInRelease = providers.gradleProperty("featureStatusWatcher").orNull.toBoolean()

android {
    namespace = "com.breens.whatsappstatussaver"
    // 37.1: Compose 1.13 (BOM 2026.12) needs the API 37 minor release. targetSdk stays 35.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.breens.whatsappstatussaver"
        minSdk = 24
        targetSdk = 35
        versionCode = 4
        versionName = "1.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // Per-app language (spec 2.1 R8): AGP writes locales_config.xml from the values-* folders.
    androidResources {
        generateLocaleConfig = true
    }

    buildTypes {
        debug {
            // Installs next to the Play Store app, as "Status Saver Dev" (src/debug/res).
            applicationIdSuffix = ".debug"
            buildConfigField("String", "MIXPANEL_TOKEN", "\"${secret("MIXPANEL_TOKEN_DEBUG")}\"")
            buildConfigField("boolean", "FEATURE_STATUS_WATCHER", "true")
        }
        release {
            buildConfigField("String", "MIXPANEL_TOKEN", "\"${secret("MIXPANEL_TOKEN")}\"")
            buildConfigField("boolean", "FEATURE_STATUS_WATCHER", "$statusWatcherInRelease")
            isMinifyEnabled = true
            isShrinkResources = true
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    // Compose
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    // Design system (2.0 UI)
    implementation(libs.jenga)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Background status checks (spec 2.7)
    implementation(libs.androidx.work.runtime)

    // Images & video
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.mixpanel)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}
