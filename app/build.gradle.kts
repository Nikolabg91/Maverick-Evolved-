plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.paparazzi)
}

android {
    namespace = "com.maverick.launcher"
    compileSdk = 35

    defaultConfig {
        // Svoj paket: radi uporedo sa starim Maverick Launcher-om (namespace ostaje isti).
        applicationId = "com.maverick.evolved"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.0.0-alpha3"
        // -PtestInstall: APK koji se ne prijavljuje kao launcher, za probu pored starog Mavericka
        // (njegov servis za Home dugme bi svaki drugi launcher odmah sklonio sa ekrana).
        manifestPlaceholders["homeCategory"] =
            if (project.hasProperty("testInstall")) "android.intent.category.DEFAULT" else "android.intent.category.HOME"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // TODO: dodati pravi signingConfig za release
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
    }
    testOptions {
        unitTests.all { it.maxHeapSize = "1536m" }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(project.layout.projectDirectory.file("compose_stability.conf"))
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.coil.compose)
    implementation(libs.dadb)
    implementation(libs.zxing.core)
    implementation(libs.androidx.tv.material)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    // pravi org.json u JVM testovima (android.jar ima samo prazne metode)
    testImplementation(libs.org.json)
}
