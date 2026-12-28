import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// AGP 9 has built-in Kotlin support, so the kotlin-android plugin must NOT be applied here — it is
// incompatible with the new DSL. The Compose compiler plugin is still applied separately.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "app.foscal"
    compileSdk = 37
    // Pinned because AGP's default build-tools version trails compileSdk: left unset it tries to
    // install build-tools 36.0.0, which fails on any machine whose SDK is read-only or offline.
    // 37.0.0 is what the README already lists as a requirement.
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "app.foscal"
        minSdk = 26
        targetSdk = 36
        versionCode = 19
        versionName = "0.17.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    val keystoreProps = Properties()
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { stream ->
        keystoreProps.load(stream)
    }

    fun cfg(envKey: String, propKey: String): String? {
        val fromEnv = System.getenv(envKey)
        if (!fromEnv.isNullOrBlank()) return fromEnv
        val fromProps = keystoreProps.getProperty(propKey)
        if (!fromProps.isNullOrBlank()) return fromProps
        return null
    }

    val releaseStoreFile = cfg("FOSCAL_STORE_FILE", "storeFile")

    signingConfigs {
        create("release") {
            if (releaseStoreFile != null) {
                storeFile = file(releaseStoreFile).also {
                    require(it.exists()) { "Release keystore not found: $it" }
                }
                storePassword = cfg("FOSCAL_STORE_PASSWORD", "storePassword")
                keyAlias = cfg("FOSCAL_KEY_ALIAS", "keyAlias")
                keyPassword = cfg("FOSCAL_KEY_PASSWORD", "keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // The debug key is for trying a release build without the keystore. release.yml checks
            // the certificate before it publishes.
            signingConfig = signingConfigs.getByName(if (releaseStoreFile != null) "release" else "debug")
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

    // Lists the app's languages in a generated locale config, which is what puts Foscal under
    // Settings → System → Languages → App languages on Android 13 and later. The languages are
    // whatever `values-*` folders exist; res/resources.properties names the default one.
    androidResources {
        generateLocaleConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        // Compresses the map library inside the APK, about 9 MB instead of 20. People download the
        // APK from GitHub, where no store repacks it for them.
        jniLibs.useLegacyPackaging = true
    }

    kotlin {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }
}

// The map library for Intel processors only helps emulators. The variants that run on one keep it.
androidComponents.onVariants(androidComponents.selector().withName("release")) { variant ->
    variant.packaging.jniLibs.excludes.addAll("lib/x86/**", "lib/x86_64/**")
}

dependencies {
    // Feeds :app the profile recorded by the macrobenchmark journey.
    baselineProfile(project(":benchmark"))

    implementation(project(":core:core-model"))
    implementation(project(":core:core-ui"))
    implementation(project(":core:core-data"))

    implementation(libs.androidx.core.ktx)
    // Installs the baseline profile on Android 8 to 11, where the platform will not do it itself.
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Durable reminder scheduling: WorkManager survives process death and reboots, which the
    // previous in-process observer did not. hilt-work supplies the @HiltWorker factory.
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Draws the opt-in map from OpenStreetMap data (BSD-2). The OpenGL build, which also runs on
    // phones without Vulkan.
    implementation(libs.maplibre.android)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
