plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.cosmic.dailydiary"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.manav.dailydiary"
        minSdk = 26
        targetSdk = 35
        versionCode = (project.findProperty("versionCode") as? String)?.toIntOrNull() ?: 6
        versionName = (project.findProperty("versionName") as? String)?.takeIf { it.isNotBlank() } ?: "1.2.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val releaseStoreFilePath = System.getenv("RELEASE_STORE_FILE")?.takeIf { it.isNotBlank() }
    val releaseStoreFile = releaseStoreFilePath?.let { file(it) }
    if (releaseStoreFile != null && !releaseStoreFile.exists()) {
        throw GradleException("RELEASE_STORE_FILE is set to '$releaseStoreFilePath', but the keystore file does not exist.")
    }
    val hasReleaseSigning = releaseStoreFile != null

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = System.getenv("RELEASE_STORE_PASSWORD")
                    ?: throw GradleException("RELEASE_STORE_PASSWORD must be set when RELEASE_STORE_FILE is provided.")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                    ?: throw GradleException("RELEASE_KEY_ALIAS must be set when RELEASE_STORE_FILE is provided.")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
                    ?: throw GradleException("RELEASE_KEY_PASSWORD must be set when RELEASE_STORE_FILE is provided.")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            // Explicitly keep no applicationIdSuffix so debug/release share com.manav.dailydiary
            applicationIdSuffix = null
        }
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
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

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.org.json)
    testImplementation(libs.mockito.core)

    debugImplementation(libs.androidx.ui.tooling)
}
