plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Passed by the workflow: -PgeckoVersion=<latest release from maven.mozilla.org>
val geckoVersion: String = (project.findProperty("geckoVersion") as String?)
    ?: error("Pass -PgeckoVersion=<version>. See README.")

base { archivesName.set("K-web") }

android {
    namespace = "com.kihra.browser"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kweb.browser"
        minSdk = 29
        targetSdk = 34
        versionCode = 23
        versionName = "1.22.0"
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        create("fixed") {
            storeFile = file("kihra.jks")
            storePassword = "kihra123"
            keyAlias = "kihra"
            keyPassword = "kihra123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixed")
        }
        debug { signingConfig = signingConfigs.getByName("fixed") }
    }

    // Default pattern drops dirs starting with "_" (breaks uBlock's _locales). Keep them.
    androidResources {
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.0")
    implementation("org.mozilla.geckoview:geckoview-arm64-v8a:$geckoVersion")
}

// GeckoView 161 and androidx.core 1.19 declare "compileSdk 37 / AGP 9.1" in their AAR metadata.
// Everything we call compiles fine against 36, so skip that metadata check.
tasks.configureEach {
    if (name.startsWith("check") && name.endsWith("AarMetadata")) enabled = false
}
