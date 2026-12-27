import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.rpbritton.touchlock"
    compileSdk = 36

    val keystoreFile = rootProject.file("keystore.properties")
    val keystoreProps = Properties().apply {
        if (keystoreFile.isFile) keystoreFile.inputStream().use { load(it) }
    }
    fun signingValue(key: String, env: String): String? =
        keystoreProps.getProperty(key)?.takeIf { it.isNotBlank() }
            ?: System.getenv(env)?.takeIf { it.isNotBlank() }

    signingConfigs {
        if (signingValue("storeFile", "TOUCHLOCK_STORE_FILE") != null) {
            create("release") {
                storeFile = rootProject.file(signingValue("storeFile", "TOUCHLOCK_STORE_FILE")!!)
                storePassword = signingValue("storePassword", "TOUCHLOCK_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "TOUCHLOCK_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "TOUCHLOCK_KEY_PASSWORD")
            }
        }
    }

    defaultConfig {
        applicationId = "com.rpbritton.touchlock"
        minSdk = 26
        targetSdk = 36
        versionCode = System.getenv("TOUCHLOCK_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("TOUCHLOCK_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
