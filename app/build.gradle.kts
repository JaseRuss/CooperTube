plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// The only place to change for a new version. Its release on GitHub has to be tagged the same, as v0.2.0.
val appVersion = (findProperty("appVersion") as String?) ?: "0.5.0"
val releasesUrl = (findProperty("releasesUrl") as String?)
    ?: "https://api.github.com/repos/JaseRuss/CooperTube/releases?per_page=20"

android {
    namespace = "com.jaseruss.coopertube"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jaseruss.coopertube"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersion.split(".").map(String::toInt)
            .let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }
        versionName = appVersion
        buildConfigField("String", "RELEASES_URL", "\"$releasesUrl\"")
    }

    buildTypes {
        release {
            // Prototype only: signed with this PC's debug key, so updates have to be built here too.
            // Moving to a proper key later means uninstalling the app first.
            signingConfig = signingConfigs.getByName("debug")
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
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Uses the same SQLite as a real device. On Windows, Robolectric defaults to an older imitation.
        unitTests.all { it.systemProperty("robolectric.sqliteMode", "NATIVE") }
    }
}

ksp {
    // Schemas are committed so later database versions can be migrated and tested
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.youtube.player)
    implementation(libs.androidx.webkit)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
