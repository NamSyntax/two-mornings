plugins {
    alias(libs.plugins.ksp)
    alias(libs.plugins.serialization)
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    sourceSets["main"].kotlin.directories.add("../shared/src/main/kotlin")
    namespace = "dev.namsyntax.twomornings"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "dev.namsyntax.twomornings"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.0"
        for (key in listOf("TM_API_URL", "TM_FIREBASE_APP_ID", "TM_FIREBASE_API_KEY", "TM_FIREBASE_PROJECT_ID")) {
            val value = providers.gradleProperty(key).orElse(providers.environmentVariable(key)).getOrElse("")
            require(value.matches(Regex("[A-Za-z0-9._:/-]*"))) { "Invalid characters in $key" }
            buildConfigField("String", key, "\"$value\"")
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.cloud.auth)
    implementation(libs.coroutines.tasks)
    implementation(libs.json)
    constraints { implementation("androidx.compose.material:material-ripple:1.13.1") }
    implementation(libs.activity.compose)
    implementation(libs.coil.compose)
    implementation(libs.core.splashscreen)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.compose.preview)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.viewmodel)
    debugImplementation(libs.compose.tooling)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.runner)
    androidTestImplementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.test.manifest)
}

ksp { arg("room.schemaLocation", file("schemas").absolutePath) }
