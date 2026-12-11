plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// The release keystore lives outside this repository. Its path and passwords come from
// ~/.gradle/gradle.properties or the environment, never from a file in the tree.
fun secret(property: String, env: String): String? =
    providers.gradleProperty(property).orNull ?: providers.environmentVariable(env).orNull

val releaseKeystorePath = secret("crumbsKeystorePath", "CRUMBS_KEYSTORE_PATH")

android {
    namespace = "com.crumbs"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.crumbs"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Without a keystore the release APK is left unsigned, and debug builds are unaffected.
        if (releaseKeystorePath != null) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = secret("crumbsKeystorePwd", "CRUMBS_KEYSTORE_PWD")
                keyAlias = secret("crumbsKeyAlias", "CRUMBS_KEY_ALIAS") ?: "crumbs"
                keyPassword = secret("crumbsKeyPwd", "CRUMBS_KEY_PWD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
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
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.multimult)
    implementation(libs.seeker.connect)
    implementation(libs.seeker.connect.compose)
    testImplementation(libs.junit)
    // Android ships org.json on the phone. Unit tests run on the JVM and need their own copy.
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
