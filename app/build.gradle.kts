plugins { id("com.android.application"); kotlin("android") }

val gdx = "1.12.1"
val natives by configurations.creating

android {
    namespace = "com.remaster.wrestling"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.remaster.wrestling"
        minSdk = 24; targetSdk = 34
        versionCode = 1; versionName = "0.1.0"
    }
    signingConfigs {
        create("release") {
            System.getenv("KEYSTORE_FILE")?.let {
                storeFile = file(it)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (System.getenv("KEYSTORE_FILE") != null) "release" else "debug")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    kotlinOptions { jvmTarget = "1.8" }
    sourceSets["main"].jniLibs.srcDirs("libs")
}

dependencies {
    implementation("com.badlogicgames.gdx:gdx:$gdx")
    implementation("com.badlogicgames.gdx:gdx-backend-android:$gdx")
    for (abi in listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64"))
        natives("com.badlogicgames.gdx:gdx-platform:$gdx:natives-$abi")
}

tasks.register("copyAndroidNatives") {
    doFirst {
        natives.files.forEach { jar ->
            val abi = jar.name.substringAfter("natives-").removeSuffix(".jar")
            val out = file("libs/$abi").also { it.mkdirs() }
            copy { from(zipTree(jar)); into(out); include("*.so") }
        }
    }
}
tasks.whenTaskAdded { if (name.contains("merge") && name.contains("JniLibFolders")) dependsOn("copyAndroidNatives") }
