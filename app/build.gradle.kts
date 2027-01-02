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
        versionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 23
        versionName = (project.findProperty("versionName") as String?)?.takeIf { it.isNotBlank() } ?: "1.12.0"
        // AGP 8.7.3 uses resourceConfigurations (replaced by androidResources.localeFilters in AGP 8.8+)
        resourceConfigurations += listOf("en")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val releaseStoreFilePath = System.getenv("RELEASE_STORE_FILE")?.takeIf { it.isNotBlank() }
    val releaseStorePassword = System.getenv("RELEASE_STORE_PASSWORD")?.takeIf { it.isNotBlank() }
    val releaseKeyAlias = System.getenv("RELEASE_KEY_ALIAS")?.takeIf { it.isNotBlank() }
    val releaseKeyPassword = System.getenv("RELEASE_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
    val signingVars = mapOf(
        "RELEASE_STORE_FILE" to releaseStoreFilePath,
        "RELEASE_STORE_PASSWORD" to releaseStorePassword,
        "RELEASE_KEY_ALIAS" to releaseKeyAlias,
        "RELEASE_KEY_PASSWORD" to releaseKeyPassword
    )
    val missingSigningVars = signingVars.filterValues { it == null }.keys
    val hasPartialSigning = missingSigningVars.isNotEmpty() && missingSigningVars.size < signingVars.size
    if (hasPartialSigning) {
        throw GradleException(
            "Partial release signing configuration detected. Missing environment variable(s): ${missingSigningVars.joinToString(", ")}"
        )
    }

    val requireReleaseSigning = (project.findProperty("requireReleaseSigning") as? String)
        ?.equals("true", ignoreCase = true) == true
    val hasReleaseSigning = missingSigningVars.isEmpty()
    if (requireReleaseSigning && !hasReleaseSigning) {
        throw GradleException(
            "Release signing is required (-PrequireReleaseSigning=true), but missing: ${missingSigningVars.joinToString(", ")}"
        )
    }

    val releaseStoreFile = releaseStoreFilePath?.let { file(it) }
    if (releaseStoreFile != null && (!releaseStoreFile.isFile || releaseStoreFile.length() <= 0L)) {
        throw GradleException("RELEASE_STORE_FILE must point to an existing, non-empty keystore file.")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            // Explicitly keep no applicationIdSuffix so debug/release share com.manav.dailydiary
            applicationIdSuffix = null
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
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
