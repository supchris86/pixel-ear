plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.williamsfyi.pixelear"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.williamsfyi.pixelear"
        minSdk = 31
        targetSdk = 37
        versionCode = 4
        versionName = "0.2.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests { isIncludeAndroidResources = true } }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime)
    implementation(libs.lifecycle.compose)
    implementation(libs.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.zxing.core)      // My EQ: QR codes for sharing a custom EQ
    implementation(libs.code.scanner)    // My EQ: scanning one (Google's scanner; no camera permission needed)
    implementation(libs.fragment)        // the scanner brings an old Fragment; the permission request needs 1.3+

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.test.manifest)
}

// Screenshot tests (ScreensTest) only render when asked: ./gradlew :app:testDebugUnitTest -Dpixelear.screens=true
tasks.withType<Test>().configureEach {
    systemProperty("pixelear.screens", System.getProperty("pixelear.screens") ?: "false")
    systemProperty("pixelear.screensDir", layout.buildDirectory.dir("screens").get().asFile.absolutePath)
    maxHeapSize = "2g"
}
