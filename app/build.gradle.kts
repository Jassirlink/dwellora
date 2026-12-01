import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.kotlin.serialization)
}

// Keep owner credentials outside source control. An unconfigured release stays unsigned.
val releaseSigningNames=listOf("DWELLORA_KEYSTORE_FILE","DWELLORA_KEYSTORE_PASSWORD","DWELLORA_KEY_ALIAS","DWELLORA_KEY_PASSWORD")
val releaseSigningValues=releaseSigningNames.associateWith{providers.environmentVariable(it).orNull}
val hasReleaseSigning=releaseSigningValues.values.all{!it.isNullOrBlank()}
require(hasReleaseSigning || releaseSigningValues.values.all{it.isNullOrBlank()}) {
    "Release signing needs all four DWELLORA_KEYSTORE_FILE / DWELLORA_KEYSTORE_PASSWORD / DWELLORA_KEY_ALIAS / DWELLORA_KEY_PASSWORD variables, or none for unsigned builds."
}

android {
    namespace = "com.dwellora.app"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = "com.dwellora.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 4
        versionName = "0.4.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    if(hasReleaseSigning)signingConfigs.create("ownerRelease") {
        storeFile=file(checkNotNull(releaseSigningValues["DWELLORA_KEYSTORE_FILE"]))
        storePassword=releaseSigningValues["DWELLORA_KEYSTORE_PASSWORD"]
        keyAlias=releaseSigningValues["DWELLORA_KEY_ALIAS"]
        keyPassword=releaseSigningValues["DWELLORA_KEY_PASSWORD"]
    }
    buildTypes {
        release {
            if(hasReleaseSigning)signingConfig=signingConfigs.getByName("ownerRelease")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
// AGP supplies built-in Kotlin; the root Compose plugin aligns KGP to 2.4.21.
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_21) } }
room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.compose.motion.icons)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    // Keep Filament transitively pinned to SceneView's matching material binaries.
    implementation(libs.sceneview)
    implementation(libs.sceneview.ar)
    implementation(libs.kotlinx.serialization.json)
    coreLibraryDesugaring(libs.android.desugar)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// Explicit, emulator-only alternative to AGP 9.5.2's broken --serial filtering.
// Uses real ADB installation and AndroidJUnitRunner; it never runs during ordinary assembly.
tasks.register<Exec>("verifyEmulator") {
    dependsOn("testDebugUnitTest", "lintDebug", "packageDebug", "assembleDebugAndroidTest")
    workingDir(rootProject.projectDir)
    commandLine("python3", "tools/run_emulator_tests.py", "--serial",
        providers.gradleProperty("dwellora.emulatorSerial").getOrElse("emulator-5554"))
}
