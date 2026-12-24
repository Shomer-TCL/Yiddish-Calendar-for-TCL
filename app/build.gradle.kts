plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.shomer.calendar"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.shomer.calendar"
        minSdk = 21 // LG Exalt LTE (VN220) runs Android 6.0.1 = API 23; 21 leaves margin. java.time via desugaring.
        targetSdk = 30 // Android 11 phone; old-style runtime permissions
        vectorDrawables.useSupportLibrary = true
        versionCode = 5
        versionName = "0.1.4"
    }
    buildTypes {
        release {
            // R8 + resource shrink for the 1 GB phone (zmanim is kept in proguard-rules.pro). Signed afterwards with apksigner.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Signing: add a NEW throwaway key here later (never /workspace/hebcal/keystore).
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time (LocalDate etc.) is only built into Android 8.0+; desugaring adds it for older phones.
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures { buildConfig = true }
    testOptions {
        unitTests.isReturnDefaultValues = true
        // Robolectric screenshot tests (host only, render mockups of the real layouts).
        unitTests.isIncludeAndroidResources = true
        unitTests.all { it.systemProperty("ycal.shots", rootProject.file("screens/fixes").absolutePath) }
        unitTests.all { it.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } }
    }
    // Sideloaded test build for an Android 11 keypad phone, not Google Play.
    lint { disable += "ExpiredTargetSdkVersion" }
}

kotlin { jvmToolchain(17) }

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    implementation(project(":calendarlib"))
    implementation("com.kosherjava:zmanim:3.0.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.core:core-ktx:1.17.0")
}
